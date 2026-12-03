import CoreLocation
import Foundation

/// Sleduje jeden úsek jízdy podle polohy telefonu. Čistá logika bez GPS a bez času „teď“ zvenku,
/// aby šla testovat (stejná pravidla má Android v `RideTracker.kt`).
///
/// Zásady: radši mlčet než hlásit nesmysl. Nepřesnou polohu ignoruje, zastávky počítá jen v pořadí jízdy
/// a upozornění na výstup pošle jen jednou.
struct RideTracker {
    struct Stop: Equatable {
        let name: String
        let latitude: Double?
        let longitude: Double?
        /// Plánovaný čas na zastávce podle jízdního řádu (bez zpoždění), pokud ho server poslal.
        var scheduled: Date? = nil

        var location: CLLocation? {
            guard let latitude, let longitude else { return nil }
            return CLLocation(latitude: latitude, longitude: longitude)
        }
    }

    enum Phase: Equatable {
        case waiting
        case riding
        case arrived
    }

    enum Event: Equatable {
        case boarded
        /// Příští zastávka je výstupní (`afterPreviousStop`), nebo se k ní jen blížíme.
        case prepareToExit(afterPreviousStop: Bool)
        case arrived
    }

    /// Fix s horší přesností se nepoužije.
    static let maxAccuracy = 150.0
    static let stopRadius = 80.0
    static let leftStopDistance = 60.0
    static let nearExitDistance = 400.0
    static let arrivedRadius = 70.0
    /// Kolik zastávek dopředu smíme „přeskočit“, když GPS chvíli nebyla (chrání okružní linky).
    static let lookAhead = 3

    let stops: [Stop]
    /// Plánovaný odjezd a příjezd; slouží jen jako pojistka proti falešnému nástupu a výstupu.
    let departure: Date
    let arrival: Date

    private(set) var phase: Phase = .waiting
    /// Index poslední potvrzené zastávky, `-1` = zatím žádná.
    private(set) var reached = -1
    private(set) var prepared = false
    /// Zpoždění, které server uvedl při hledání spojení (jen PID, jinak `nil`).
    let apiDelay: TimeInterval?
    /// Zpoždění změřené podle polohy: kdy jsme byli na zastávce proti jízdnímu řádu. Funguje u každého dopravce.
    private(set) var observedDelay: TimeInterval?
    private(set) var lastLocation: CLLocation?

    init(stops: [Stop], departure: Date, arrival: Date, apiDelay: TimeInterval? = nil) {
        self.stops = stops
        self.departure = departure
        self.arrival = arrival
        self.apiDelay = apiDelay
    }

    enum DelaySource: Equatable {
        case position
        case server
    }

    /// Nejlepší známé zpoždění: změřené podle polohy má přednost před údajem ze serveru.
    var delay: TimeInterval? { observedDelay ?? apiDelay }
    var delaySource: DelaySource? { observedDelay != nil ? .position : (apiDelay != nil ? .server : nil) }

    /// Očekávaný příjezd na výstupní zastávku (`arrival` už obsahuje zpoždění ze serveru).
    var expectedArrival: Date {
        arrival.addingTimeInterval((observedDelay ?? apiDelay ?? 0) - (apiDelay ?? 0))
    }

    func secondsToExit(now: Date) -> TimeInterval { max(expectedArrival.timeIntervalSince(now), 0) }

    /// Vzdálenost do výstupu: od polohy k další zastávce a pak po zastávkách (vzdušnou čarou mezi nimi, proto zhruba).
    var distanceToExit: Double? {
        guard canTrack, phase != .waiting else { return nil }
        let base = max(reached, 0)
        var previous: CLLocation? = lastLocation ?? stops[base].location
        var total = 0.0
        for index in min(base + 1, stops.count - 1)..<stops.count {
            guard let location = stops[index].location else { continue }
            if let previous { total += previous.distance(from: location) }
            previous = location
        }
        return total
    }

    private mutating func noteReached(_ index: Int, now: Date) {
        reached = index
        if index >= 1, let scheduled = stops[index].scheduled {
            observedDelay = now.timeIntervalSince(scheduled)
        }
    }

    /// Umí se tenhle úsek hlídat podle polohy? (aspoň nástup a výstup se souřadnicemi)
    var canTrack: Bool {
        stops.count >= 2 && stops.last?.location != nil
    }

    var nextStopName: String? {
        let i = max(reached, 0) + 1
        return i < stops.count ? stops[i].name : nil
    }

    var stopsLeft: Int { max(stops.count - 1 - max(reached, 0), 0) }

    /// Ruční „Jsem ve vozidle“.
    mutating func board() -> [Event] {
        guard phase == .waiting else { return [] }
        phase = .riding
        if reached < 0 { reached = 0 }
        return [.boarded] + prepareIfNeeded(at: nil, now: departure)
    }

    mutating func update(_ location: CLLocation, now: Date) -> [Event] {
        guard phase != .arrived, canTrack,
              location.horizontalAccuracy >= 0, location.horizontalAccuracy <= Self.maxAccuracy else { return [] }
        lastLocation = location
        let radius = max(Self.stopRadius, location.horizontalAccuracy)
        var events: [Event] = []

        if phase == .waiting {
            if let first = stops.first?.location, location.distance(from: first) <= radius {
                reached = 0
            }
            guard reached == 0, hasDeparted(location, now: now) else { return [] }
            phase = .riding
            events.append(.boarded)
        }

        // Jen dopředu a jen o pár zastávek.
        let upper = min(stops.count - 1, max(reached, 0) + Self.lookAhead)
        if upper > max(reached, 0) {
            for i in stride(from: upper, through: max(reached, 0) + 1, by: -1) {
                if let stop = stops[i].location, location.distance(from: stop) <= radius {
                    noteReached(i, now: now)
                    break
                }
            }
        }

        events += prepareIfNeeded(at: location, now: now)

        if prepared, let exit = stops.last?.location, location.distance(from: exit) <= Self.arrivedRadius,
           reached >= stops.count - 2 || now >= arrival.addingTimeInterval(-180) {
            noteReached(stops.count - 1, now: now)
            phase = .arrived
            events.append(.arrived)
        }
        return events
    }

    /// Odjeli jsme z nástupní zastávky? Teprve kolem času odjezdu a směrem k další zastávce.
    private func hasDeparted(_ location: CLLocation, now: Date) -> Bool {
        guard now >= departure.addingTimeInterval(-120), stops.count > 1,
              let first = stops[0].location, let second = stops[1].location else { return false }
        return location.distance(from: first) > 200
            && location.distance(from: second) < first.distance(from: second) - 100
    }

    private mutating func prepareIfNeeded(at location: CLLocation?, now: Date) -> [Event] {
        guard phase == .riding, !prepared else { return [] }
        let previous = stops.count - 2
        // Jen dvě zastávky: příští je rovnou výstupní.
        if stops.count == 2 {
            prepared = true
            return [.prepareToExit(afterPreviousStop: true)]
        }
        guard let location else { return [] }
        if reached == stops.count - 1 {
            prepared = true
            return [.prepareToExit(afterPreviousStop: false)]
        }
        // „Odjeli jsme“ = dál od zastávky a zároveň blíž k výstupní, ne teprve přijíždíme (v zatáčce stačí 250 m).
        if reached >= previous, let stop = stops[previous].location, let exit = stops.last?.location,
           location.distance(from: stop) > Self.leftStopDistance,
           location.distance(from: exit) < stop.distance(from: exit) - 40 || location.distance(from: stop) > 250 {
            prepared = true
            return [.prepareToExit(afterPreviousStop: true)]
        }
        // Pojistka, když GPS předchozí zastávku minula.
        if let exit = stops.last?.location, location.distance(from: exit) <= Self.nearExitDistance,
           reached < previous,
           reached >= stops.count - 3 || now >= arrival.addingTimeInterval(-180) {
            prepared = true
            return [.prepareToExit(afterPreviousStop: false)]
        }
        return []
    }
}
