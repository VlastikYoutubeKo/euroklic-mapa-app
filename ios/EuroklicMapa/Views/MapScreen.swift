import CoreLocation
import SwiftUI

/// Map tab: floating search replaced by the category chips + the ONE primary
/// action (Nejbližší WC), selected-place card pinned to the bottom — the same
/// persistent-sheet feel as the Android `BottomSheetScaffold`.
struct MapScreen: View {
    @EnvironmentObject private var route: RouteStore
    @Environment(\.dynamicTypeSize) private var dynamicTypeSize
    @Environment(\.scenePhase) private var scenePhase
    @EnvironmentObject private var places: PlacesStore
    @EnvironmentObject private var location: LocationService
    @EnvironmentObject private var favorites: FavoritesStore

    @State private var category: PlacesStore.Category = .all
    @State private var selected: PlaceItem?
    @State private var refreshing = false
    @State private var showAddPlace = false
    @State private var showList = false
    @State private var nearestMessage: String?
    @State private var searchText = ""
    @State private var searchResults: [GeoResult] = []
    @State private var searching = false
    @State private var recenterTarget: CLLocationCoordinate2D?
    /// The searched address the nearby panel and the list measure from; nil = from the user.
    @State private var searchOrigin: GeoResult?
    /// "Adresu jsme nenašli", "Zjišťuji vaši polohu"… under the search bar.
    @State private var notice: String?
    @FocusState private var searchFocused: Bool
    @AppStorage(MapProvider.storageKey) private var mapProvider: MapProvider = .mapy
    @ObservedObject private var network = NetworkMonitor.shared

    var body: some View {
        NavigationStack {
            ZStack {
                MapView(
                    items: places.flattened(category: category, userLocation: location.lastLocation),
                    selectedKey: selected?.favoriteKey,
                    userLocation: location.lastLocation,
                    provider: mapProvider,
                    recenterTarget: recenterTarget,
                    route: route.polyline,
                    onSelect: { selected = $0 },
                )
                .ignoresSafeArea()

                VStack {
                    topControls
                        .dynamicTypeSize(...DynamicTypeSize.xxxLarge)
                    Spacer()
                    if selected == nil {
                        VStack(alignment: .trailing, spacing: 12) {
                            if places.wc.isEmpty && places.loadFailed && !places.isRefreshing { emptyPlacesCard }
                            mapActions
                            if let loc = measureFrom, !places.wc.isEmpty {
                                NearbyPanel(
                                    items: Array(places.flattened(category: category, userLocation: loc).prefix(dynamicTypeSize.isAccessibilitySize ? 1 : 3)),
                                    userLocation: loc,
                                    originName: searchOrigin?.shortName,
                                    backTitle: location.lastLocation == nil ? L("Zrušit hledání") : L("Zpět k mé poloze"),
                                    onBack: { clearSearch(recenter: true) },
                                    onSelect: { selected = $0 },
                                )
                            }
                        }
                        .padding(.horizontal)
                        .padding(.bottom, 8)
                    }
                }
            }
            .toolbar(.hidden, for: .navigationBar)
            .sheet(item: $selected) { place in
                DetailView(place: place, asSheet: true)
                    .id(place.favoriteKey)
                    .presentationDetents([.fraction(MapView.routeSheetFraction), .large])
                    .presentationBackgroundInteraction(.enabled(upThrough: .fraction(MapView.routeSheetFraction)))
                    .presentationDragIndicator(.visible)
                    .presentationCornerRadius(28)
            }
            .sheet(isPresented: $showAddPlace) {
                AddPlaceView()
            }
            .sheet(isPresented: $showList) {
                PlacesListView(origin: searchOrigin)
                    .presentationDragIndicator(.visible)
            }
            .alert(nearestTitle, isPresented: .init(
                get: { nearestMessage != nil },
                set: { if !$0 { nearestMessage = nil } },
            )) {
                Button("OK", role: .cancel) {}
            } message: {
                Text(nearestMessage ?? "")
            }
            .task { await refreshIfNeeded() }
            .onChange(of: network.isOnline) { online in
                if online { Task { await refreshIfNeeded() } }
            }
            .onChange(of: scenePhase) { phase in
                if phase == .active { Task { await refreshIfNeeded() } }
            }
        }
    }

    private var measureFrom: CLLocation? {
        searchOrigin.map { CLLocation(latitude: $0.coordinate.latitude, longitude: $0.coordinate.longitude) } ?? location.lastLocation
    }

    private var nearestTitle: String {
        switch category {
        case .pickup: return L("Nejbližší výdejní místo")
        case .aid: return L("Nejbližší plošina nebo výtah")
        case .all, .toilet: return L("Nejbližší WC")
        }
    }

    private func show(_ text: String) {
        notice = text
        AccessibilityNotification.Announcement(text).post()
    }

    private func clearSearch(recenter: Bool) {
        searchText = ""
        searchResults = []
        notice = nil
        guard searchOrigin != nil else { return }
        searchOrigin = nil
        if recenter, let loc = location.lastLocation { recenterTarget = loc.coordinate }
    }

    private var addButton: some View {
        Button { showAddPlace = true } label: { MapRoundButtonLabel { Image(systemName: "plus") } }
            .accessibilityLabel(L("Přidat místo"))
    }

    /// Same place and look as the location button on the Odjezdy map.
    private var locationButton: some View {
        Button {
            if let loc = location.lastLocation {
                clearSearch(recenter: false)
                recenterTarget = nil
                DispatchQueue.main.async { recenterTarget = loc.coordinate }
            } else if location.authorizationDenied {
                nearestMessage = L("Poloha není známá. Povolte polohu v Nastavení a zkuste to znovu.")
            } else {
                location.requestAndRefresh()
            }
        } label: {
            MapRoundButtonLabel { Image(systemName: "location.fill") }
        }
        .buttonStyle(.plain)
        .accessibilityLabel("Moje poloha")
        .accessibilityHint("Vycentruje mapu na vás")
    }

    /// With a known location the "Nejbližší místa" panel already answers the question (its first row
    /// is the nearest place), so the big button only shows while the location is still unknown.
    @ViewBuilder
    private var mapActions: some View {
                        if location.lastLocation == nil {
                            Button(action: findNearest) {
                                Label(nearestTitle, systemImage: "location.fill")
                                    .font(.headline)
                                    .foregroundStyle(.white)
                                    .lineLimit(2)
                                    .multilineTextAlignment(.center)
                                    .padding(.horizontal, 20)
                                    .padding(.vertical, 8)
                                    .frame(minHeight: 52)
                                    .background(Capsule().fill(Theme.brand))
                                    .shadow(radius: 4, y: 2)
                            }
                        }
    }

    /// Address search (Nominatim, CZ/SK) above the category chips; picking a hit flies the map there.
    private var topControls: some View {
        VStack(spacing: 8) {
            HStack(spacing: 8) {
                Spacer(minLength: 0)
                Button { showList = true } label: {
                    Label("Seznam", systemImage: "list.bullet")
                        .font(.body.weight(.semibold))
                        .foregroundStyle(Theme.tint)
                        .padding(.horizontal, 14)
                        .frame(minHeight: 44)
                        .background(Capsule().fill(.regularMaterial))
                        .overlay(Capsule().stroke(Color(.separator), lineWidth: 0.5))
                        .contentShape(Capsule())
                }
                .buttonStyle(.plain)
                .accessibilityLabel("Seznam míst")
                locationButton
                addButton
            }
            .padding(.horizontal)
            VStack(spacing: 0) {
                HStack(spacing: 8) {
                    Image(systemName: "magnifyingglass").foregroundStyle(.secondary)
                    TextField("Hledat adresu", text: $searchText)
                        .focused($searchFocused)
                        .submitLabel(.search)
                        .textInputAutocapitalization(.never)
                        .autocorrectionDisabled()
                        .onSubmit { runSearch() }
                    if searching { ProgressView() }
                    if !searchText.isEmpty {
                        Button {
                            clearSearch(recenter: true)
                        } label: {
                            Image(systemName: "xmark.circle.fill").foregroundStyle(.secondary)
                        }
                        .accessibilityLabel("Smazat hledání")
                    }
                }
                .padding(.horizontal, 14)
                .frame(minHeight: 44)

                ForEach(searchResults) { hit in
                    Divider()
                    Button {
                        recenterTarget = hit.coordinate
                        searchOrigin = hit
                        searchText = hit.shortName
                        searchResults = []
                        searchFocused = false
                    } label: {
                        Text(hit.name)
                            .font(.subheadline)
                            .lineLimit(2)
                            .multilineTextAlignment(.leading)
                            .frame(maxWidth: .infinity, alignment: .leading)
                            .padding(.horizontal, 14)
                            .frame(minHeight: 44)
                    }
                    .buttonStyle(.plain)
                }
            }
            .mapSearchBarBackground()
            .padding(.horizontal)

            if let notice {
                Text(notice)
                    .font(.footnote.weight(.medium))
                    .multilineTextAlignment(.center)
                    .padding(.horizontal, 12)
                    .padding(.vertical, 7)
                    .background(RoundedRectangle(cornerRadius: 16).fill(.regularMaterial))
                    .padding(.horizontal)
            }
            categoryChips
            // At the top: the panel and the place card cover the bottom of the map.
            MapyAttribution().frame(maxWidth: .infinity, alignment: .leading)
            if !network.isOnline {
                Label(places.wc.isEmpty
                    ? L("Jste offline. Místa se stáhnou, až budete online.")
                    : L("Jste offline · místa jsou ze stažených dat, mapa se nenačte"), systemImage: "wifi.slash")
                    .font(.footnote.weight(.medium))
                    .padding(.horizontal, 12)
                    .padding(.vertical, 7)
                    .background(Capsule().fill(.regularMaterial))
            }
        }
    }

    private func runSearch() {
        let q = searchText.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !q.isEmpty, !searching else { return }
        searching = true
        notice = nil
        Task {
            defer { searching = false }
            do {
                searchResults = try await Geocoder.search(q)
                if searchResults.isEmpty { show(L("Adresu jsme nenašli. Zkuste přidat město.")) }
            } catch {
                searchResults = []
                show(L("Nepodařilo se připojit. Zkuste to znovu."))
            }
            Analytics.track(.search)
        }
    }

    private var categoryChips: some View {
        HStack(spacing: 6) {
            ScrollView(.horizontal, showsIndicators: false) {
                HStack(spacing: 6) {
                    ForEach(PlacesStore.Category.allCases) { c in
                        MapChip(title: c.label, isOn: category == c) { category = c }
                    }
                }
            }
            if refreshing || places.isRefreshing { ProgressView().padding(8).background(Circle().fill(.thinMaterial)) }
        }
        .padding(.horizontal)
    }

    private func findNearest() {
        guard !refreshing else { return }
        location.requestAndRefresh()
        let originBefore = searchOrigin?.name
        Task {
            if location.authorizationDenied {
                nearestMessage = L("Poloha není známá. Povolte polohu v Nastavení a zkuste to znovu.")
                return
            }
            refreshing = true
            defer { refreshing = false }
            // The first fix (and the system permission question before it) can take a while: say so and wait.
            if location.lastLocation == nil {
                show(L("Zjišťuji vaši polohu…"))
                for _ in 0..<30 where location.lastLocation == nil && !location.authorizationDenied {
                    try? await Task.sleep(for: .seconds(0.5))
                }
                notice = nil
            }
            guard let loc = location.lastLocation else {
                nearestMessage = L("Polohu se nepodařilo zjistit. Zkuste to znovu, nebo vyhledejte adresu.")
                return
            }
            // An address picked while we waited for the position is the newer wish.
            guard searchOrigin?.name == originBefore else { return }
            clearSearch(recenter: false)
            // Stored places answer at once; only an empty phone has to wait for the download.
            if places.nearest(to: loc, category: category) == nil {
                await places.refreshAll(near: location.nearParameter)
            }
            guard let nearest = places.nearest(to: loc, category: category) else {
                nearestMessage = L("Zatím nejsou stažená žádná místa.")
                return
            }
            selected = nearest
        }
    }

    /// The stored places stay on screen meanwhile. Never asks for location by itself: that comes with "Nejbližší WC".
    private func refreshIfNeeded() async {
        let authorized = location.lastLocation == nil && location.refreshIfAuthorized()
        guard places.needsRefresh, !places.isRefreshing else { return }
        // With a position the download is much smaller, so give the first fix a moment.
        if authorized {
            for _ in 0..<6 where location.lastLocation == nil { try? await Task.sleep(for: .seconds(0.5)) }
        }
        await places.refreshAll(near: location.nearParameter)
    }

    /// First start without internet: say what happened and offer the way out right on the map.
    private var emptyPlacesCard: some View {
        VStack(spacing: 10) {
            Text("Místa se nepodařilo stáhnout.")
                .font(.headline)
                .multilineTextAlignment(.center)
            Button {
                Task { await places.refreshAll(near: location.nearParameter) }
            } label: {
                Text("Zkusit znovu").font(.headline).frame(maxWidth: .infinity, minHeight: 44)
            }
            .buttonStyle(.borderedProminent)
            .buttonBorderShape(.roundedRectangle(radius: 16))
            .tint(Theme.brand)
        }
        .padding(16)
        .frame(maxWidth: .infinity)
        .background(RoundedRectangle(cornerRadius: 20).fill(.regularMaterial))
    }
}

/// Bottom card over the map for the selected marker — Android's `SelectedPlaceCard`.
struct SelectedPlaceCard: View {
    @EnvironmentObject private var favorites: FavoritesStore
    let place: PlaceItem
    let userLocation: CLLocation?
    let onClose: () -> Void

    var body: some View {
        VStack(alignment: .leading, spacing: 10) {
            HStack(alignment: .top) {
                Text(place.name)
                    .font(.title3.bold())
                    .frame(maxWidth: .infinity, alignment: .leading)
                Button(action: onClose) {
                    Image(systemName: "xmark.circle.fill").foregroundStyle(.secondary)
                }
                .accessibilityLabel("Zavřít")
            }

            HStack(spacing: 8) {
                Text(place.sourceLabel)
                    .font(.caption)
                    .padding(.horizontal, 8)
                    .padding(.vertical, 4)
                    .background(Capsule().fill(.quaternary.opacity(0.6)))
                if let badge = place.badgeLabel {
                    Text(badge)
                        .font(.caption)
                        .padding(.horizontal, 8)
                        .padding(.vertical, 4)
                        .background(Capsule().fill(place.badgeColor.opacity(0.15)))
                        .foregroundStyle(place.badgeColor)
                }
            }

            if let userLocation {
                let d = distanceTo(userLocation)
                Text("\(formatDistance(d)) · \(formatWalkingTime(d)) pěšky (vzdušnou čarou)")
                    .font(.subheadline)
                    .foregroundStyle(.secondary)
            }

            NavigationLink {
                DetailView(place: place)
            } label: {
                Text("Zobrazit podrobnosti")
                    .frame(maxWidth: .infinity)
            }
            .buttonStyle(.borderless)
            .font(.subheadline.weight(.semibold))

            Button {
                openNavigation()
            } label: {
                Label("Navigovat", systemImage: "arrow.triangle.turn.up.right.diamond.fill")
                    .font(.headline)
                    .frame(maxWidth: .infinity)
                    .padding(.vertical, 12)
                    .background(RoundedRectangle(cornerRadius: 999).fill(Theme.brand))
                    .foregroundStyle(.white)
            }
        }
        .padding(16)
        .background(RoundedRectangle(cornerRadius: 20).fill(.regularMaterial))
        .shadow(radius: 8, y: 3)
    }

    private func distanceTo(_ loc: CLLocation) -> CLLocationDistance {
        loc.distance(from: CLLocation(latitude: place.latitude, longitude: place.longitude))
    }

    private func openNavigation() {
        Analytics.track(.navigate)
        let c = place.coordinate
        let directions = URL(string: "https://www.google.com/maps/dir/?api=1&destination=\(c.latitude),\(c.longitude)")
        let geo = URL(string: "geo:\(c.latitude),\(c.longitude)")
        // Maps/Mapy/Waze handle the directions URL; bare geo is the fallback.
        if let directions, UIApplication.shared.canOpenURL(directions) {
            UIApplication.shared.open(directions)
        } else if let geo {
            UIApplication.shared.open(geo)
        }
    }
}

/// Compact "nearby" strip — the Android sheet's peek state, without the full list.
struct NearbyPanel: View {
    @Environment(\.dynamicTypeSize) private var dynamicTypeSize
    let items: [PlaceItem]
    let userLocation: CLLocation
    /// Set after an address search: distances are then from the address, not from the user.
    var originName: String?
    var backTitle = ""
    var onBack: () -> Void = {}
    let onSelect: (PlaceItem) -> Void

    var body: some View {
        VStack(alignment: .leading, spacing: 0) {
            if let originName {
                VStack(alignment: .leading, spacing: 0) {
                    Text(L("V okolí adresy: \(originName)"))
                        .font(.subheadline.weight(.semibold))
                        .accessibilityAddTraits(.isHeader)
                    Button(backTitle, action: onBack)
                        .font(.subheadline)
                        .foregroundStyle(Theme.tint)
                        .frame(minHeight: 44)
                }
                .padding(.horizontal, 14)
                .padding(.top, 12)
            } else {
                Text("Nejbližší místa")
                    .font(.footnote.weight(.semibold))
                    .foregroundStyle(.secondary)
                    .padding(.horizontal, 14)
                    .padding(.top, 12)
                    .padding(.bottom, 4)
            }
            ForEach(items) { item in
                Button { onSelect(item) } label: {
                    Group {
                        if dynamicTypeSize.isAccessibilitySize {
                            VStack(alignment: .leading, spacing: 2) {
                                HStack(alignment: .top, spacing: 10) {
                                    Image(systemName: item.isPickup ? "shippingbox.fill" : (item.isAid ? (item.amenity == "lift" ? "arrow.up.arrow.down" : "figure.roll") : "figure.stand"))
                                        .foregroundStyle(item.isAid ? Theme.aid : Theme.tint)
                                        .frame(width: 24)
                                    Text(item.name).multilineTextAlignment(.leading)
                                }
                                Text(distanceText(item))
                                    .font(.subheadline.monospacedDigit())
                                    .foregroundStyle(.secondary)
                                    .padding(.leading, 34)
                            }
                            .frame(maxWidth: .infinity, alignment: .leading)
                            .padding(.vertical, 8)
                        } else {
                            HStack(spacing: 10) {
                                Image(systemName: item.isPickup ? "shippingbox.fill" : (item.isAid ? (item.amenity == "lift" ? "arrow.up.arrow.down" : "figure.roll") : "figure.stand"))
                                    .foregroundStyle(item.isAid ? Theme.aid : Theme.tint)
                                    .frame(width: 24)
                                Text(item.name).lineLimit(2).multilineTextAlignment(.leading)
                                Spacer(minLength: 8)
                                Text(distanceText(item))
                                    .font(.subheadline.monospacedDigit())
                                    .foregroundStyle(.secondary)
                            }
                        }
                    }
                    .padding(.horizontal, 14)
                    .frame(minHeight: 52)
                    .contentShape(Rectangle())
                }
                .buttonStyle(.plain)
                .accessibilityLabel("\(item.name), \(distanceText(item))")
            }
        }
        .padding(.bottom, 6)
        .frame(maxWidth: .infinity)
        .background(RoundedRectangle(cornerRadius: 20).fill(.regularMaterial))
        .shadow(radius: 6, y: 2)
    }

    private func distanceText(_ item: PlaceItem) -> String {
        let d = formatDistance(distance(item))
        return originName == nil ? d : L("\(d) od adresy")
    }

    private func distance(_ item: PlaceItem) -> CLLocationDistance {
        userLocation.distance(from: CLLocation(latitude: item.latitude, longitude: item.longitude))
    }
}
