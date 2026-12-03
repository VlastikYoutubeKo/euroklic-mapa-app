import ActivityKit
import CoreLocation
import Foundation
import UIKit
import UserNotifications

/// Průvodce během jízdy: sleduje polohu telefonu jen po spuštění a jen do ukončení, i na pozadí
/// (stačí oprávnění „Při používání aplikace“, iOS přitom ukazuje indikátor polohy), a upozorní před výstupem.
/// Poloha se z telefonu nikam neposílá.
@MainActor
final class RideGuideStore: NSObject, ObservableObject {
    @Published private(set) var journey: Journey?
    @Published private(set) var placeName = ""
    /// Souřadnice cíle (pro trasu pěšky na mapě); `nil`, když ji spouštějící obrazovka nezná.
    @Published private(set) var destination: CLLocationCoordinate2D?
    /// Index úseku jízdy v `rides`; `rides.count` = zbývá dojít pěšky k cíli.
    @Published private(set) var rideIndex = 0
    @Published private(set) var tracker: RideTracker?
    /// Kdy přišla poslední použitelná poloha.
    @Published private(set) var lastFix: Date?
    @Published private(set) var notificationsDenied = false
    @Published private(set) var locationDenied = false
    @Published private(set) var reducedAccuracy = false
    /// Banner v kořeni appky otevírá průvodce přes tuhle hodnotu.
    @Published var presentFromBanner = false
    /// Kolik obrazovek průvodce je právě vidět (banner se pak neukazuje).
    @Published var screenVisible = 0

    private(set) var rides: [JourneyRide] = []
    private var startDay = Date()
    private var manager: CLLocationManager?
    private var stopTimer: Task<Void, Never>?
    private let center = UNUserNotificationCenter.current()
    let speaker = RideSpeaker()
    var activity: Activity<RideActivityAttributes>?
    /// Pojistka: po třech hodinách se sledování samo vypne.
    private static let maxDuration: UInt64 = 3 * 60 * 60

    var isActive: Bool { journey != nil }
    var currentRide: JourneyRide? { rideIndex < rides.count ? rides[rideIndex] : nil }

    func start(journey: Journey, placeName: String, destination: CLLocationCoordinate2D? = nil, now: Date = Date()) {
        stop()
        let rides = journey.legs.compactMap { leg -> JourneyRide? in
            if case .ride(let ride) = leg { return ride }
            return nil
        }
        guard !rides.isEmpty else { return }
        self.journey = journey
        self.placeName = placeName
        self.destination = destination
        self.rides = rides
        startDay = Calendar.current.startOfDay(for: now)
        rideIndex = 0

        center.delegate = self
        center.requestAuthorization(options: [.alert, .sound]) { [weak self] granted, _ in
            Task { @MainActor in
                guard let self, self.isActive else { return }
                self.notificationsDenied = !granted
                if granted { self.scheduleTimetableReminder() }
            }
        }

        let manager = CLLocationManager()
        manager.delegate = self
        manager.desiredAccuracy = kCLLocationAccuracyNearestTenMeters
        // Bez filtru vzdálenosti: i když stojíte na zastávce, ať víme, že poloha chodí.
        manager.distanceFilter = kCLDistanceFilterNone
        manager.activityType = .otherNavigation
        manager.pausesLocationUpdatesAutomatically = false
        manager.allowsBackgroundLocationUpdates = true
        manager.showsBackgroundLocationIndicator = true
        self.manager = manager
        if manager.authorizationStatus == .notDetermined { manager.requestWhenInUseAuthorization() }
        manager.startUpdatingLocation()

        prepareTracker()
        startActivity()
        stopTimer = Task { [weak self] in
            try? await Task.sleep(nanoseconds: Self.maxDuration * 1_000_000_000)
            if !Task.isCancelled { self?.stop() }
        }
    }

    func stop() {
        manager?.stopUpdatingLocation()
        manager?.allowsBackgroundLocationUpdates = false
        manager?.delegate = nil
        manager = nil
        stopTimer?.cancel()
        stopTimer = nil
        cancelReminder()
        speaker.stop()
        endActivity()
        journey = nil
        destination = nil
        rides = []
        tracker = nil
        rideIndex = 0
        lastFix = nil
        notificationsDenied = false
        locationDenied = false
        reducedAccuracy = false
        presentFromBanner = false
    }

    /// Ručně: „Jsem ve vozidle“.
    func confirmBoarded() {
        guard var tracker else { return }
        let events = tracker.board()
        self.tracker = tracker
        handle(events)
        updateActivity()
    }

    /// Ručně: „Vystoupil(a) jsem“ – další úsek (funguje i bez GPS).
    func confirmExited() {
        guard rideIndex < rides.count else { return }
        cancelReminder()
        rideIndex += 1
        prepareTracker()
        updateActivity()
    }

    /// Čas „HH:MM“ (i ≥ 24 h) jako datum vzhledem ke dni spuštění.
    static func date(of text: String, day: Date) -> Date? {
        JourneyClock.minutes(text).map { day.addingTimeInterval(TimeInterval($0 * 60)) }
    }

    static func makeTracker(for ride: JourneyRide, day: Date) -> RideTracker {
        var stops = ride.stops.map {
            RideTracker.Stop(name: $0.name, latitude: $0.lat, longitude: $0.lng, scheduled: $0.time.flatMap { date(of: $0, day: day) })
        }
        if stops.count < 2 {
            stops = [(ride.from, ride.departure), (ride.to, ride.arrival)].map {
                RideTracker.Stop(name: $0.0.name, latitude: $0.0.lat, longitude: $0.0.lng, scheduled: date(of: $0.1, day: day))
            }
        }
        let delay = ride.delaySeconds ?? 0
        let departure = (date(of: ride.departure, day: day) ?? day).addingTimeInterval(delay)
        let arrival = (date(of: ride.arrival, day: day) ?? departure).addingTimeInterval(delay)
        return RideTracker(stops: stops, departure: departure, arrival: arrival, apiDelay: ride.delaySeconds)
    }

    private func prepareTracker() {
        guard let ride = currentRide else {
            tracker = nil
            // Zbývá chůze k cíli: sledování polohy už netřeba.
            manager?.stopUpdatingLocation()
            manager?.allowsBackgroundLocationUpdates = false
            return
        }
        var tracker = Self.makeTracker(for: ride, day: startDay)
        // Bez seznamu zastávek neumíme poznat „předchozí zastávku“, dvouprvková náhrada by hlásila hned po nástupu.
        if ride.stops.count < 2, (ride.stopCount ?? 0) > 1 {
            tracker = RideTracker(stops: [], departure: tracker.departure, arrival: tracker.arrival, apiDelay: tracker.apiDelay)
        }
        self.tracker = tracker
        scheduleTimetableReminder()
    }

    /// Pod zemí (metro) a u úseků bez souřadnic GPS nepomůže: připomínka podle jízdního řádu.
    private func scheduleTimetableReminder() {
        guard let ride = currentRide, let tracker, !notificationsDenied,
              ride.mode == "metro" || !tracker.canTrack else { return }
        var when = tracker.arrival.addingTimeInterval(-120)
        if ride.stops.count >= 2, let previous = ride.stops[ride.stops.count - 2].time,
           let date = Self.date(of: previous, day: startDay) {
            when = date.addingTimeInterval(ride.delaySeconds ?? 0)
        }
        let interval = when.timeIntervalSinceNow
        guard interval > 1 else { return }
        let content = UNMutableNotificationContent()
        content.title = L("Podle jízdního řádu se blíží výstup")
        content.body = L("Vystupujete na zastávce \(ride.to.name). Je to jen odhad, sledujte hlášení ve vozidle.")
        content.sound = .default
        let trigger = UNTimeIntervalNotificationTrigger(timeInterval: interval, repeats: false)
        center.add(UNNotificationRequest(identifier: "ride-timetable", content: content, trigger: trigger))
    }

    private func cancelReminder() {
        center.removePendingNotificationRequests(withIdentifiers: ["ride-timetable"])
    }

    private func handle(_ events: [RideTracker.Event]) {
        guard let ride = currentRide else { return }
        for event in events {
            switch event {
            case .boarded:
                break
            case .prepareToExit(let afterPrevious):
                cancelReminder()
                let title = afterPrevious
                    ? L("Příští zastávka je vaše: \(ride.to.name)")
                    : L("Blížíte se k zastávce \(ride.to.name)")
                notify(title: title, body: Self.exitAdvice(for: ride))
            case .arrived:
                notify(title: L("Jste na zastávce \(ride.to.name)"), body: L("Vystupte tady."))
            }
        }
    }

    /// „Do výstupu zhruba 1,2 km · zastávek: 7 · ~11 min“ (jen za jízdy a když je poloha známá).
    static func exitSummary(_ tracker: RideTracker, now: Date = Date()) -> String? {
        guard tracker.phase == .riding, let meters = tracker.distanceToExit else { return nil }
        return L("Do výstupu zhruba \(formatDistance(meters)) · zastávek: \(String(tracker.stopsLeft)) · \(tracker.secondsToExit(now: now).routeDuration)")
    }

    /// Zpoždění v běžné řeči; `nil` = zatím nic nevíme.
    static func delayText(_ tracker: RideTracker) -> String? {
        guard let delay = tracker.delay else { return nil }
        let minutes = Int((abs(delay) / 60).rounded())
        let text: String
        if delay >= 60 {
            text = L("Zpoždění +\(String(minutes)) min")
        } else if delay <= -120 {
            text = L("O \(String(minutes)) min před jízdním řádem")
        } else {
            text = L("Jede podle jízdního řádu")
        }
        switch tracker.delaySource {
        case .position: return text + " " + L("(podle polohy)")
        case .server: return text + " " + L("(údaj ze serveru při hledání spojení)")
        case nil: return text
        }
    }

    static func exitAdvice(for ride: JourneyRide) -> String {
        ride.mayNeedStopButton
            ? L("Připravte se na výstup. Je-li zastávka na znamení, stiskněte tlačítko STOP.")
            : L("Připravte se na výstup.")
    }

    private func notify(title: String, body: String) {
        let content = UNMutableNotificationContent()
        content.title = title
        content.body = body
        // Když mluví hlas, oznámení mlčí (jinak by se zvuky překrývaly).
        content.sound = RideSpeaker.isEnabled ? nil : .default
        content.interruptionLevel = .active
        center.add(UNNotificationRequest(identifier: UUID().uuidString, content: content, trigger: nil))
        speaker.speak("\(title). \(body)")
        if UIApplication.shared.applicationState == .active {
            UINotificationFeedbackGenerator().notificationOccurred(.warning)
            UIAccessibility.post(notification: .announcement, argument: "\(title). \(body)")
        }
    }

    private func receive(_ location: CLLocation) {
        guard isActive, location.horizontalAccuracy >= 0,
              location.horizontalAccuracy <= RideTracker.maxAccuracy,
              abs(location.timestamp.timeIntervalSinceNow) < 30 else { return }
        lastFix = Date()
        guard var tracker else { return }
        let events = tracker.update(location, now: Date())
        self.tracker = tracker
        handle(events)
        updateActivity()
        // Po příjezdu na výstupní zastávku s přestupem jdeme na další úsek, až se od ní vzdálíme.
        if tracker.phase == .arrived, rideIndex + 1 < rides.count,
           let exit = tracker.stops.last?.location, location.distance(from: exit) > 60 {
            confirmExited()
        }
    }
}

extension RideGuideStore: CLLocationManagerDelegate {
    nonisolated func locationManager(_ manager: CLLocationManager, didUpdateLocations locations: [CLLocation]) {
        Task { @MainActor in
            guard let last = locations.last else { return }
            receive(last)
        }
    }

    nonisolated func locationManagerDidChangeAuthorization(_ manager: CLLocationManager) {
        let status = manager.authorizationStatus
        let reduced = manager.accuracyAuthorization == .reducedAccuracy
        Task { @MainActor in
            locationDenied = status == .denied || status == .restricted
            reducedAccuracy = reduced
        }
    }

    nonisolated func locationManager(_ manager: CLLocationManager, didFailWithError error: Error) {}
}

extension RideGuideStore: UNUserNotificationCenterDelegate {
    /// Upozornění ukážeme i s otevřenou appkou.
    nonisolated func userNotificationCenter(
        _ center: UNUserNotificationCenter, willPresent notification: UNNotification
    ) async -> UNNotificationPresentationOptions {
        [.banner, .sound, .list]
    }
}

// MARK: - Živá aktivita (zamčená obrazovka, Dynamic Island)

extension RideGuideStore {
    func activityState() -> RideActivityAttributes.ContentState {
        guard let ride = currentRide else {
            return .init(title: L("Dojděte pěšky k cíli"), detail: placeName, lineLabel: "", mode: nil, urgent: false)
        }
        let phase = tracker?.phase ?? .waiting
        switch phase {
        case .waiting:
            return .init(
                title: L("Nastupte na zastávce \(ride.from.name)"),
                detail: L("Linka \(ride.lineLabel) směr \(ride.headsign), odjezd \(JourneyClock.display(ride.departure))."),
                lineLabel: ride.lineLabel, mode: ride.mode, urgent: false
            )
        case .riding:
            if tracker?.prepared == true {
                return .init(
                    title: L("Blíží se váš výstup: \(ride.to.name)"),
                    detail: Self.exitAdvice(for: ride),
                    lineLabel: ride.lineLabel, mode: ride.mode, urgent: true
                )
            }
            let detail: String
            if let tracker, tracker.canTrack, let next = tracker.nextStopName {
                var parts = [L("Další zastávka: \(next) · zbývá \(String(tracker.stopsLeft))")]
                if let meters = tracker.distanceToExit { parts.append(L("do výstupu \(formatDistance(meters))")) }
                if let delay = tracker.delay, delay >= 60 { parts.append(L("zpoždění +\(String(Int((delay / 60).rounded()))) min")) }
                detail = parts.joined(separator: " · ")
            } else {
                detail = L("Vystoupíte na zastávce \(ride.to.name).")
            }
            return .init(title: L("Jedete linkou \(ride.lineLabel)"), detail: detail, lineLabel: ride.lineLabel, mode: ride.mode, urgent: false)
        case .arrived:
            return .init(
                title: L("Jste na zastávce \(ride.to.name)"), detail: L("Vystupte tady."),
                lineLabel: ride.lineLabel, mode: ride.mode, urgent: true
            )
        }
    }

    func startActivity() {
        guard ActivityAuthorizationInfo().areActivitiesEnabled, activity == nil else { return }
        activity = try? Activity.request(
            attributes: RideActivityAttributes(destination: placeName),
            content: ActivityContent(state: activityState(), staleDate: nil),
            pushType: nil
        )
    }

    func updateActivity() {
        guard let activity else { return }
        let state = activityState()
        Task { await activity.update(ActivityContent(state: state, staleDate: nil)) }
    }

    func endActivity() {
        let current = activity
        activity = nil
        Task { await current?.end(nil, dismissalPolicy: .immediate) }
    }
}
