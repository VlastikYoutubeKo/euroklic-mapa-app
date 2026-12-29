import CoreLocation
import SwiftUI

/// Seznam tab — merged, distance-sorted (alphabetical without a location fix).
struct PlacesListView: View {
    @EnvironmentObject private var places: PlacesStore
    @EnvironmentObject private var location: LocationService

    /// An address searched on the map: the list is then sorted from it, the same as the map's panel.
    var origin: GeoResult?

    @State private var category: PlacesStore.Category = .all

    private var measureFrom: CLLocation? {
        origin.map { CLLocation(latitude: $0.coordinate.latitude, longitude: $0.coordinate.longitude) } ?? location.lastLocation
    }

    var body: some View {
        NavigationStack {
            List {
                if let error = places.lastError {
                    Section {
                        Text(error)
                            .font(.footnote)
                            .foregroundStyle(.secondary)
                    }
                }
                if let origin {
                    Section { Text(L("V okolí adresy: \(origin.shortName)")).font(.headline) }
                }
                Section {
                    ForEach(places.flattened(category: category, userLocation: measureFrom)) { place in
                        NavigationLink(value: place) {
                            PlaceRow(place: place, userLocation: measureFrom, fromAddress: origin != nil)
                        }
                    }
                } header: {
                    HStack {
                        Text(placesHeader)
                        Spacer()
                        Picker("Filtr", selection: $category) {
                            ForEach(PlacesStore.Category.allCases) { c in
                                Text(c.label).tag(c)
                            }
                        }
                        .pickerStyle(.menu)
                    }
                } footer: {
                    if let synced = places.lastSync {
                        Text("Aktualizováno \(synced.formatted(date: .abbreviated, time: .shortened))")
                    }
                }
            }
            .navigationTitle("Seznam")
            .navigationDestination(for: PlaceItem.self) { place in
                DetailView(place: place)
            }
            .task {
                if places.needsRefresh {
                    location.refreshIfAuthorized()
                    await places.refreshAll(near: location.nearParameter)
                }
            }
            .refreshable {
                await places.refreshAll(near: location.nearParameter)
            }
        }
    }

    private var placesHeader: String {
        let count = places.flattened(category: category, userLocation: measureFrom).count
        return placesCount(count) + (measureFrom != nil ? L(", nejbližší první") : "")
    }
}

struct PlaceRow: View {
    let place: PlaceItem
    let userLocation: CLLocation?
    var fromAddress = false

    var body: some View {
        HStack(spacing: 12) {
            Circle()
                .fill(place.isPickup ? Theme.pickup : (place.isAid ? Theme.aid : (place.isOfficialSource ? Theme.official : Theme.community)))
                .frame(width: 12, height: 12)
                .opacity(place.status == .reported ? 0.45 : 1)

            VStack(alignment: .leading, spacing: 3) {
                Text(place.name).font(.body.weight(.medium))
                HStack(spacing: 6) {
                    Text(place.sourceLabel)
                    if let badge = place.badgeLabel {
                        Text("·")
                        Text(badge)
                            .foregroundStyle(place.badgeColor)
                    }
                }
                .font(.caption)
                .foregroundStyle(.secondary)
            }

            Spacer()

            if let userLocation {
                let d = userLocation.distance(from: CLLocation(latitude: place.latitude, longitude: place.longitude))
                VStack(alignment: .trailing, spacing: 2) {
                    Text(formatDistance(d))
                        .font(.callout.bold())
                        .foregroundStyle(Theme.tint)
                    if fromAddress { Text("od adresy").font(.caption).foregroundStyle(.secondary) }
                }
            }
        }
        // 44pt minimum touch targets, WCAG.
        .padding(.vertical, 4)
    }
}
