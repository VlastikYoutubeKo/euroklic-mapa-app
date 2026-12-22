import CoreLocation
import SwiftUI

/// Průvodce během jízdy. Nejdřív vysvětlí, co se bude dít s polohou, a teprve po „Spustit“ ji začne sledovat.
struct RideGuideView: View {
    @EnvironmentObject private var guide: RideGuideStore
    @Environment(\.dismiss) private var dismiss

    /// Spojení, které se má spustit; běžící průvodce má přednost jen tehdy, když jde o totéž spojení.
    let journey: Journey
    let placeName: String
    var destination: CLLocationCoordinate2D? = nil

    @State private var voice = RideSpeaker.isEnabled
    @State private var follow = false
    @State private var fullMap = false

    private var isRunningThis: Bool { guide.journey == journey }

    private var voiceSwitch: some View {
        Toggle(L("Hlasová upozornění"), isOn: $voice)
            .onChange(of: voice) { _, value in RideSpeaker.isEnabled = value }
            .frame(minHeight: 44)
    }

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 16) {
                Text(L("Cíl: \(placeName)"))
                    .font(.subheadline)
                    .foregroundStyle(.secondary)
                if isRunningThis {
                    running
                } else {
                    intro
                }
            }
            .padding(16)
        }
        .background(Color(.systemGroupedBackground))
        .navigationTitle(L("Průvodce"))
        .navigationBarTitleDisplayMode(.inline)
        .onAppear { guide.screenVisible += 1 }
        .onDisappear { guide.screenVisible -= 1 }
    }

    // MARK: Před spuštěním

    private var intro: some View {
        VStack(alignment: .leading, spacing: 14) {
            card {
                Text(L("Průvodce během jízdy sleduje polohu telefonu a upozorní vás, než budete vystupovat."))
                    .font(.body)
                point("location.fill", L("Polohu sleduje jen po spuštění a do ukončení, i se zhasnutou obrazovkou. Z telefonu ji nikam neposílá."))
                point("bell.fill", L("Na výstup upozorní oznámením. Povolte je, až se aplikace zeptá."))
                point("speaker.wave.2.fill", L("Upozornění řekne nahlas jako navigace, ztlumí hudbu a ozve se i se zhasnutou obrazovkou. Hlas jde vypnout."))
                voiceSwitch
                point("exclamationmark.triangle.fill", L("Je to jen pomůcka. Poloha bývá nepřesná a pod zemí nefunguje, upozornění může přijít pozdě nebo vůbec. Sledujte i hlášení ve vozidle."))
            }
            if guide.isActive {
                Text(L("Spuštěním se ukončí průvodce, který teď běží."))
                    .font(.footnote)
                    .foregroundStyle(.secondary)
            }
            Button {
                guide.start(journey: journey, placeName: placeName, destination: destination)
            } label: {
                Label(L("Spustit průvodce"), systemImage: "play.fill")
                    .font(.headline)
                    .frame(maxWidth: .infinity, minHeight: 52)
            }
            .buttonStyle(.borderedProminent)
            .tint(Theme.brand)
        }
    }

    private func point(_ symbol: String, _ text: String) -> some View {
        HStack(alignment: .firstTextBaseline, spacing: 10) {
            Image(systemName: symbol).foregroundStyle(.secondary).frame(width: 22).accessibilityHidden(true)
            Text(text).font(.callout)
        }
    }

    // MARK: Běží

    private var running: some View {
        VStack(alignment: .leading, spacing: 14) {
            warnings
            if let ride = guide.currentRide {
                rideCard(ride)
                mapCard
                stopTimeline(ride)
                rideButtons
            } else {
                card {
                    Text(L("Dojděte pěšky k cíli")).font(.title2.weight(.semibold))
                    if let journey = guide.journey, journey.walkFromEnd.meters > 0 {
                        Text("\(formatDistance(journey.walkFromEnd.meters)) · \(journey.walkFromEnd.seconds.routeDuration)")
                            .font(.callout)
                    }
                    Text(L("Sledování polohy je už vypnuté.")).font(.footnote).foregroundStyle(.secondary)
                }
                mapCard
            }
            voiceSwitch
            Button(role: .destructive) {
                guide.stop()
                dismiss()
            } label: {
                Text(L("Ukončit průvodce")).frame(maxWidth: .infinity, minHeight: 48)
            }
            .buttonStyle(.bordered)
        }
    }

    @ViewBuilder
    private var warnings: some View {
        if guide.locationDenied {
            warning(L("Aplikace nemá přístup k poloze, takže na výstup neupozorní. Povolte polohu v Nastavení."))
        } else if guide.reducedAccuracy {
            warning(L("Je zapnutá jen přibližná poloha. Pro upozornění na výstup povolte v Nastavení přesnou polohu."))
        }
        if guide.journey?.incomplete == true {
            warning(L("Jízdní řády pro tento den jsou neúplné. Spojení může být zastaralé, sledujte hlášení ve vozidle."))
        }
        if guide.notificationsDenied {
            warning(L("Oznámení jsou vypnutá. Upozornění uvidíte, jen když budete mít průvodce otevřeného."))
        }
        if guide.currentRide != nil, !guide.locationDenied {
            TimelineView(.periodic(from: .now, by: 5)) { context in
                if guide.lastFix.map({ context.date.timeIntervalSince($0) > 60 }) ?? true {
                    warning(L("Čekám na polohu. Řiďte se hlášením ve vozidle."))
                }
            }
        }
    }

    private func warning(_ text: String) -> some View {
        Label(text, systemImage: "exclamationmark.triangle.fill")
            .font(.callout)
            .frame(maxWidth: .infinity, alignment: .leading)
            .padding(14)
            .background(RoundedRectangle(cornerRadius: 16).fill(Color(.secondarySystemGroupedBackground)))
    }

    @ViewBuilder
    private func rideCard(_ ride: JourneyRide) -> some View {
        let tracker = guide.tracker
        let phase = tracker?.phase ?? .waiting
        card {
            Text(headline(ride, tracker: tracker))
                .font(.title2.weight(.semibold))
                .accessibilityAddTraits(.updatesFrequently)
            switch phase {
            case .waiting:
                if let approach = approachText(for: ride) {
                    Text(approach).font(.body.weight(.semibold))
                }
                Text(L("Linka \(ride.lineLabel) směr \(ride.headsign), odjezd \(JourneyClock.display(ride.departure))."))
                    .font(.body)
                Text(L("Vystoupíte na zastávce \(ride.to.name)."))
                    .font(.callout)
                    .foregroundStyle(.secondary)
            case .riding:
                if tracker?.prepared == true {
                    Text(RideGuideStore.exitAdvice(for: ride)).font(.body.weight(.semibold))
                } else {
                    Text(L("Vystoupíte na zastávce \(ride.to.name), příjezd \(JourneyClock.display(ride.arrival))."))
                        .font(.body)
                    if let tracker, tracker.canTrack, let next = tracker.nextStopName {
                        Text(L("Další zastávka: \(next). Zbývá zastávek: \(String(tracker.stopsLeft))."))
                            .font(.callout)
                            .foregroundStyle(.secondary)
                    }
                    if let tracker {
                        TimelineView(.periodic(from: .now, by: 15)) { context in
                            if let summary = RideGuideStore.exitSummary(tracker, now: context.date) {
                                Text(summary).font(.body.weight(.semibold))
                            }
                        }
                    }
                    if let previous = ride.stopBeforeExit, ride.mayNeedStopButton {
                        Text(L("Po odjezdu ze zastávky \(previous) stiskněte tlačítko STOP, pokud je vaše zastávka na znamení."))
                            .font(.callout)
                    }
                }
            case .arrived:
                Text(L("Vystupte tady.")).font(.body.weight(.semibold))
            }
            if phase == .riding, let tracker {
                Text(RideGuideStore.delayText(tracker) ?? L("Zpoždění zatím neznáme."))
                    .font(.callout)
                    .foregroundStyle(.secondary)
            }
            if tracker?.canTrack != true {
                Text(L("U tohoto úseku nejde jízdu sledovat podle polohy. Řiďte se časy a hlášením ve vozidle."))
                    .font(.footnote)
                    .foregroundStyle(.secondary)
            } else if ride.mode == "metro" {
                Text(L("V metru poloha obvykle nefunguje. Připomínka přijde podle jízdního řádu a je jen odhad."))
                    .font(.footnote)
                    .foregroundStyle(.secondary)
            }
        }
    }

    private var rideButtons: some View {
        Group {
            if (guide.tracker?.phase ?? .waiting) == .waiting {
                Button {
                    guide.confirmBoarded()
                } label: {
                    Text(L("Jsem ve vozidle")).font(.headline).frame(maxWidth: .infinity, minHeight: 52)
                }
                .buttonStyle(.borderedProminent)
                .tint(Theme.brand)
            } else {
                Button {
                    guide.confirmExited()
                } label: {
                    Text(L("Jsem venku, další krok")).font(.headline).frame(maxWidth: .infinity, minHeight: 52)
                }
                .buttonStyle(.borderedProminent)
                .tint(Theme.brand)
            }
        }
    }

    private var mapCard: some View {
        ZStack(alignment: .topTrailing) {
            RideRouteMap(journey: journey, rideIndex: guide.rideIndex, destination: guide.destination, follow: follow, interactive: false)
                .frame(height: 300)
                .clipShape(RoundedRectangle(cornerRadius: 16))
                .allowsHitTesting(false)
                .overlay(alignment: .bottomLeading) { MapyAttribution() }
            VStack(spacing: 8) {
                mapButton(follow ? "location.fill" : "location", label: follow ? L("Ukázat celou trasu") : L("Sledovat mou polohu")) {
                    follow.toggle()
                }
                mapButton("arrow.up.left.and.arrow.down.right", label: L("Zvětšit mapu")) { fullMap = true }
            }
            .padding(8)
        }
        .fullScreenCover(isPresented: $fullMap) {
            RideFullMap(journey: journey, rideIndex: guide.rideIndex, destination: guide.destination)
        }
    }

    private func mapButton(_ symbol: String, label: String, action: @escaping () -> Void) -> some View {
        Button(action: action) {
            Image(systemName: symbol)
                .font(.title3)
                .frame(width: 48, height: 48)
                .background(.regularMaterial, in: Circle())
        }
        .accessibilityLabel(label)
    }

    /// Zastávky úseku s časy podle jízdního řádu; projeté jsou šedé, příští zvýrazněná, výstupní červená.
    @ViewBuilder
    private func stopTimeline(_ ride: JourneyRide) -> some View {
        if ride.stops.count >= 2 {
            let tracker = guide.tracker
            let reached = (tracker?.phase ?? .waiting) == .waiting ? -1 : (tracker?.reached ?? -1)
            let delayMinutes = Int(((tracker?.delay ?? 0) / 60).rounded())
            card {
                Text(L("Zastávky na trase")).font(.headline)
                ForEach(Array(ride.stops.enumerated()), id: \.offset) { index, stop in
                    let isExit = index == ride.stops.count - 1
                    let passed = index <= reached && !isExit
                    let isNext = index == reached + 1
                    HStack(spacing: 10) {
                        Image(systemName: isExit ? "flag.fill" : (passed ? "checkmark.circle.fill" : (isNext ? "arrow.right.circle.fill" : "circle")))
                            .foregroundStyle(isExit ? Color.red : (isNext ? Theme.brand : Color.secondary))
                            .frame(width: 22)
                            .accessibilityHidden(true)
                        Text(stop.name)
                            .font(isNext || isExit ? .callout.weight(.semibold) : .callout)
                            .foregroundStyle(passed ? .secondary : .primary)
                        Spacer(minLength: 8)
                        if let time = stop.time {
                            Text(stopTime(time, delayMinutes: passed ? 0 : delayMinutes))
                                .font(.callout.monospacedDigit())
                                .foregroundStyle(.secondary)
                        }
                    }
                    .frame(minHeight: 32)
                    .accessibilityElement(children: .combine)
                }
            }
        }
    }

    private func stopTime(_ time: String, delayMinutes: Int) -> String {
        let planned = JourneyClock.display(time)
        guard delayMinutes >= 1, let minutes = JourneyClock.minutes(time) else { return planned }
        return "\(planned) → \(JourneyClock.format(minutes + delayMinutes))"
    }

    /// Cesta pěšky před nástupem: k první zastávce, nebo přestup mezi zastávkami.
    private func approachText(for ride: JourneyRide) -> String? {
        guard let journey = guide.journey else { return nil }
        if guide.rideIndex == 0 {
            let walk = journey.walkToStart
            guard walk.seconds > 0 else { return nil }
            return L("Nejdřív dojděte pěšky na zastávku \(ride.from.name) (\(formatDistance(walk.meters)) · \(walk.seconds.routeDuration)).")
        }
        guard let walk = journey.transferWalk(beforeRide: guide.rideIndex) else { return nil }
        return L("Přejděte pěšky na zastávku \(ride.from.name) (\(walk.seconds.routeDuration)).")
    }

    private func headline(_ ride: JourneyRide, tracker: RideTracker?) -> String {
        switch tracker?.phase ?? .waiting {
        case .waiting: return L("Nastupte na zastávce \(ride.from.name)")
        case .riding:
            return tracker?.prepared == true
                ? L("Blíží se váš výstup: \(ride.to.name)")
                : L("Jedete linkou \(ride.lineLabel)")
        case .arrived: return L("Jste na zastávce \(ride.to.name)")
        }
    }

    private func card<Content: View>(@ViewBuilder content: () -> Content) -> some View {
        VStack(alignment: .leading, spacing: 10) { content() }
            .frame(maxWidth: .infinity, alignment: .leading)
            .padding(16)
            .background(RoundedRectangle(cornerRadius: 16).fill(Color(.secondarySystemGroupedBackground)))
    }
}

/// Mapa na celou obrazovku: dá se posouvat a přibližovat, ve výchozím stavu jede s polohou.
private struct RideFullMap: View {
    let journey: Journey
    let rideIndex: Int
    let destination: CLLocationCoordinate2D?
    @Environment(\.dismiss) private var dismiss
    @State private var follow = true

    var body: some View {
        NavigationStack {
            RideRouteMap(journey: journey, rideIndex: rideIndex, destination: destination, follow: follow)
                .ignoresSafeArea(edges: .bottom)
                .overlay(alignment: .bottomLeading) { MapyAttribution() }
                .navigationTitle(L("Mapa"))
                .navigationBarTitleDisplayMode(.inline)
                .toolbar {
                    ToolbarItem(placement: .cancellationAction) { Button(L("Zavřít")) { dismiss() } }
                    ToolbarItem(placement: .primaryAction) {
                        Button {
                            follow.toggle()
                        } label: {
                            Image(systemName: follow ? "location.fill" : "location")
                        }
                        .accessibilityLabel(follow ? L("Ukázat celou trasu") : L("Sledovat mou polohu"))
                    }
                }
        }
    }
}

/// Pruh nahoře, když průvodce běží a jeho obrazovka není vidět.
struct RideGuideBanner: View {
    @EnvironmentObject private var guide: RideGuideStore

    var body: some View {
        if guide.isActive, guide.screenVisible <= 0 {
            Button {
                guide.presentFromBanner = true
            } label: {
                Label(L("Průvodce běží, klepnutím ho otevřete"), systemImage: "location.fill")
                    .font(.subheadline.weight(.semibold))
                    .frame(maxWidth: .infinity, minHeight: 44)
                    .padding(.horizontal, 12)
                    .foregroundStyle(.white)
                    .background(Theme.brand)
            }
            .buttonStyle(.plain)
        }
    }
}

/// Průvodce otevřený z pruhu nahoře.
struct RideGuideCover: View {
    @EnvironmentObject private var guide: RideGuideStore

    var body: some View {
        NavigationStack {
            if let journey = guide.journey {
                RideGuideView(journey: journey, placeName: guide.placeName)
                    .toolbar {
                        ToolbarItem(placement: .cancellationAction) {
                            Button(L("Zavřít")) { guide.presentFromBanner = false }
                        }
                    }
            }
        }
    }
}
