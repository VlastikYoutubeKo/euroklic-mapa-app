import CoreLocation
import XCTest
@testable import EuroklicMapa

/// Zastávky na přímce po poledníku, asi 556 m od sebe. `m` = metry od nástupní zastávky.
final class RideTrackerTests: XCTestCase {
    private let departure = Date(timeIntervalSince1970: 1_000_000)
    private var arrival: Date { departure.addingTimeInterval(600) }
    private let metresPerDegree = 111_195.0
    private let gap = 556.0

    private func tracker(_ count: Int = 4) -> RideTracker {
        let stops = (0..<count).map { i in
            RideTracker.Stop(name: "S\(i)", latitude: 50 + Double(i) * gap / metresPerDegree, longitude: 14)
        }
        return RideTracker(stops: stops, departure: departure, arrival: arrival)
    }

    private func fix(_ m: Double, accuracy: Double = 10) -> CLLocation {
        CLLocation(
            coordinate: CLLocationCoordinate2D(latitude: 50 + m / metresPerDegree, longitude: 14),
            altitude: 0, horizontalAccuracy: accuracy, verticalAccuracy: -1, timestamp: departure
        )
    }

    func testNormalRideWarnsOnlyAfterLeavingPreviousStopAndOnce() {
        var t = tracker()
        XCTAssertEqual(t.update(fix(0), now: departure), [])
        XCTAssertEqual(t.update(fix(260), now: departure.addingTimeInterval(60)), [.boarded])
        XCTAssertEqual(t.update(fix(gap), now: departure.addingTimeInterval(120)), [])
        // 70 m PŘED předposlední zastávkou a přímo na ní se ještě mlčí.
        XCTAssertEqual(t.update(fix(2 * gap - 70), now: departure.addingTimeInterval(200)), [])
        XCTAssertEqual(t.update(fix(2 * gap), now: departure.addingTimeInterval(210)), [])
        XCTAssertEqual(t.update(fix(2 * gap + 100), now: departure.addingTimeInterval(230)),
                       [.prepareToExit(afterPreviousStop: true)])
        XCTAssertEqual(t.update(fix(2 * gap + 200), now: departure.addingTimeInterval(240)), [])
        XCTAssertEqual(t.update(fix(3 * gap - 20), now: departure.addingTimeInterval(300)), [.arrived])
        XCTAssertEqual(t.phase, .arrived)
    }

    func testWalkingBeforeDepartureDoesNotBoard() {
        var t = tracker()
        _ = t.update(fix(0), now: departure.addingTimeInterval(-600))
        XCTAssertEqual(t.update(fix(260), now: departure.addingTimeInterval(-500)), [])
        XCTAssertEqual(t.phase, .waiting)
    }

    func testInaccurateFixIsIgnored() {
        var t = tracker()
        _ = t.board()
        XCTAssertEqual(t.update(fix(2 * gap + 100, accuracy: 900), now: arrival), [])
        XCTAssertFalse(t.prepared)
    }

    func testGapInGpsStillWarnsNearExit() {
        var t = tracker()
        _ = t.board()
        _ = t.update(fix(gap), now: departure.addingTimeInterval(120))
        XCTAssertEqual(t.update(fix(3 * gap - 300), now: departure.addingTimeInterval(300)),
                       [.prepareToExit(afterPreviousStop: false)])
    }

    func testTwoStopsWarnRightAfterBoarding() {
        var t = tracker(2)
        XCTAssertEqual(t.board(), [.boarded, .prepareToExit(afterPreviousStop: true)])
    }

    func testMissingCoordinatesCannotBeTracked() {
        var t = RideTracker(
            stops: [.init(name: "A", latitude: nil, longitude: nil), .init(name: "B", latitude: nil, longitude: nil)],
            departure: departure, arrival: arrival
        )
        XCTAssertFalse(t.canTrack)
        XCTAssertEqual(t.update(fix(0), now: departure), [])
    }

    @MainActor
    func testTrackerWithoutStopListStaysQuiet() throws {
        let json = """
        {"journeys":[{"departure":"23:56","arrival":"24:03","legs":[{"kind":"ride","line":"1","mode":"bus",
        "from":{"name":"A","lat":50,"lng":14},"to":{"name":"C","lat":50.01,"lng":14},
        "departure":"23:56","arrival":"24:03","stopCount":2,
        "stops":[{"name":"A","lat":50,"lng":14,"time":"23:56"},{"name":"B","lat":50.005,"lng":14,"time":"24:00"},
        {"name":"C","lat":50.01,"lng":14,"time":"24:03"}]}]}]}
        """
        let journey = try XCTUnwrap(JourneyResult.decode(Data(json.utf8)).journeys.first)
        guard case .ride(let ride) = journey.legs[0] else { return XCTFail("no ride") }
        XCTAssertEqual(ride.stops[1].time, "24:00")
        let day = Date(timeIntervalSince1970: 0)
        let made = RideGuideStore.makeTracker(for: ride, day: day)
        XCTAssertEqual(made.stops.count, 3)
        XCTAssertEqual(made.arrival, day.addingTimeInterval(TimeInterval((24 * 60 + 3) * 60)))
    }
}

/// Zpoždění změřené podle polohy a vzdálenost do výstupu.
final class RideMetricsTests: XCTestCase {
    private let departure = Date(timeIntervalSince1970: 1_000_000)
    private var arrival: Date { departure.addingTimeInterval(600) }
    private let metresPerDegree = 111_195.0
    private let gap = 556.0

    private func tracker(apiDelay: TimeInterval? = nil) -> RideTracker {
        let stops = (0..<4).map { i in
            RideTracker.Stop(
                name: "S\(i)", latitude: 50 + Double(i) * gap / metresPerDegree, longitude: 14,
                scheduled: departure.addingTimeInterval(Double(i) * 200)
            )
        }
        return RideTracker(stops: stops, departure: departure, arrival: arrival, apiDelay: apiDelay)
    }

    private func fix(_ m: Double) -> CLLocation {
        CLLocation(
            coordinate: CLLocationCoordinate2D(latitude: 50 + m / metresPerDegree, longitude: 14),
            altitude: 0, horizontalAccuracy: 10, verticalAccuracy: -1, timestamp: departure
        )
    }

    func testObservedDelayComesFromStopTimes() {
        var t = tracker()
        _ = t.update(fix(0), now: departure)
        _ = t.update(fix(260), now: departure.addingTimeInterval(60))
        XCTAssertNil(t.delay)
        _ = t.update(fix(gap), now: departure.addingTimeInterval(380))
        XCTAssertEqual(try XCTUnwrap(t.observedDelay), 180, accuracy: 1)
        XCTAssertEqual(t.delaySource, .position)
        XCTAssertEqual(t.expectedArrival, arrival.addingTimeInterval(180))
    }

    func testServerDelayIsUsedUntilPositionOverridesIt() {
        var t = tracker(apiDelay: 120)
        XCTAssertEqual(t.delay, 120)
        XCTAssertEqual(t.delaySource, .server)
        XCTAssertEqual(t.expectedArrival, arrival)
        _ = t.update(fix(0), now: departure)
        _ = t.update(fix(260), now: departure.addingTimeInterval(60))
        _ = t.update(fix(gap), now: departure.addingTimeInterval(230))
        XCTAssertEqual(t.delaySource, .position)
        XCTAssertEqual(t.expectedArrival, arrival.addingTimeInterval(30 - 120))
    }

    func testDistanceToExitFollowsTheStops() throws {
        var t = tracker()
        XCTAssertNil(t.distanceToExit)
        _ = t.update(fix(0), now: departure)
        _ = t.update(fix(260), now: departure.addingTimeInterval(60))
        XCTAssertEqual(try XCTUnwrap(t.distanceToExit), (gap - 260) + 2 * gap, accuracy: 15)
        XCTAssertEqual(t.secondsToExit(now: departure.addingTimeInterval(500)), 100, accuracy: 0.5)
    }
}
