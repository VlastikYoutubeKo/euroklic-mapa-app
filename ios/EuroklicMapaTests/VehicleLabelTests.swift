import XCTest
@testable import EuroklicMapa

final class VehicleLabelTests: XCTestCase {
    private func v(_ id: String, _ provider: String, type: String = "train", line: String = "U1",
                   lat: Double = 50.64, lng: Double = 13.78, tripId: String? = nil,
                   evc: String? = nil, spz: String? = nil, destination: String = "Děčín",
                   trainNumber: Any? = nil) throws -> ODVehicle {
        var attrs: [String: Any] = [:]
        if let tripId { attrs["tripId"] = tripId }
        if let evc { attrs["evc"] = evc }
        if let spz { attrs["spz"] = spz }
        if let trainNumber { attrs["trainNumber"] = trainNumber }
        let obj: [String: Any] = [
            "id": id, "provider": provider, "type": type, "line": line, "destination": destination,
            "location": ["lat": lat, "lng": lng], "attributes": attrs,
        ]
        return try JSONDecoder().decode(ODVehicle.self, from: JSONSerialization.data(withJSONObject: obj))
    }

    func testTrainNumbers() throws {
        XCTAssertEqual(try v("CZPTT-train:6557", "CZPTT", line: "6557").trainNumber, "6557")
        XCTAssertEqual(try v("DUK-20015", "DUK", tripId: "U1/6557").trainNumber, "6557")
        XCTAssertEqual(try v("PID-1120_689_251214", "PID", line: "R20").trainNumber, "689")
        XCTAssertEqual(try v("IDOL-1106-R1330", "IDOL", line: "R14").trainNumber, "1330")
        XCTAssertEqual(try v("IDSOK-K-3606", "IDSOK", line: "").trainNumber, "3606")
        XCTAssertNil(try v("DUK-20015", "DUK").trainNumber)
        XCTAssertNil(try v("DUK-807", "DUK", type: "bus", tripId: "485/140").trainNumber)
    }

    func testTrainNumberFromServerField() throws {
        // The line is the regional one, the id is the vehicle: only the field knows the number.
        let odis = try v("ODIS-1", "ODIS", line: "S3", trainNumber: "3302")
        XCTAssertEqual(odis.trainNumber, "3302")
        XCTAssertEqual(odis.displayLine, "S3")
        // A train name in the plate field is not a plate.
        XCTAssertNil(try v("ZLIN-1", "ZLIN", line: "S6", spz: "Os 4131").plate)
        XCTAssertEqual(try v("ODIS-1", "ODIS", line: "S3", trainNumber: 3302).trainNumber, "3302")
        // A blank field falls back to the id.
        XCTAssertEqual(try v("CZPTT-train:6557", "CZPTT", trainNumber: "").trainNumber, "6557")
        XCTAssertNil(try v("BUS-1", "ODIS", type: "bus", trainNumber: "3302").trainNumber)
    }

    func testTrainNameBecomesNumber() throws {
        XCTAssertEqual(try v("CZPTT-train:143", "CZPTT", line: "VLASTIMIL").displayLine, "143")
        XCTAssertEqual(try v("CZPTT-train:6557", "CZPTT", line: "U1").displayLine, "U1")
        let idsok = try v("IDSOK-K-3606", "IDSOK", line: "")
        XCTAssertTrue(idsok.isInService)
        XCTAssertEqual(idsok.badgeText, "3606")
    }

    func testGrappDuplicateHiddenOnlyNearby() throws {
        let duk = try v("DUK-20015", "DUK", tripId: "U1/6557")
        let near = try v("CZPTT-train:6557", "CZPTT", line: "6557", lat: 50.66, lng: 13.80)
        let far = try v("CZPTT-train:6557", "CZPTT", line: "6557", lat: 49.5, lng: 15.0)
        let other = try v("CZPTT-train:1308", "CZPTT", line: "1308")
        XCTAssertEqual(ODVehicleMerge.dropGrappDuplicates([duk, near, other]).map(\.id), [duk.id, other.id])
        XCTAssertEqual(ODVehicleMerge.dropGrappDuplicates([duk, far]).count, 2)
    }

    func testFleetNumberIsNotTheLine() throws {
        let bus = try v("DUK-807", "DUK", type: "bus", line: "485", tripId: "485/140", evc: "807", spz: "2UC 7340")
        XCTAssertEqual(bus.badgeText, "485")
        XCTAssertEqual(bus.fleetNo, "807")
        XCTAssertEqual(bus.plate, "2UC 7340")
        let pid = try v("PID-9", "PID", type: "tram", line: "22", spz: "9412")
        XCTAssertEqual(pid.fleetNo, "9412")
        XCTAssertNil(pid.plate)
        let depot = try v("DPMD-234", "DPMD", type: "bus", line: "N/A", evc: "234")
        XCTAssertFalse(depot.isInService)
        XCTAssertEqual(depot.badgeText, "234")
    }
}
