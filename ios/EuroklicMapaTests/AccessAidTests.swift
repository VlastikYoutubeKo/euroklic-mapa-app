import XCTest
@testable import EuroklicMapa

final class AccessAidTests: XCTestCase {
    private func item(_ id: Int, amenity: String?) -> PlaceItem {
        PlaceItem(id: id, isPickup: false, name: "x\(id)", subtitle: nil, latitude: 50, longitude: 14, source: "osm",
                  likes: 0, dislikes: 0, lastVerified: nil, webUrl: nil, openingHours: nil, access: nil, wheelchair: nil,
                  accessibilityNote: nil, country: nil, floorPlanUrl: nil, photoUrl: nil, precision: nil, phone: nil,
                  description: nil, note: nil, amenity: amenity)
    }

    func testAidDetection() {
        XCTAssertTrue(item(1, amenity: "lift").isAid)
        XCTAssertTrue(item(2, amenity: "wheelchair_platform").isAid)
        XCTAssertFalse(item(3, amenity: "toilets").isAid)
        XCTAssertFalse(item(4, amenity: nil).isAid)
    }

    func testAidsStayOutOfToiletFilter() {
        let wc = [item(1, amenity: nil), item(2, amenity: "lift")]
        func ids(_ c: PlacesStore.Category) -> [Int] {
            PlacesStore.flatten(wc: wc, pickups: [], category: c, userLocation: nil).map(\.id).sorted()
        }
        XCTAssertEqual(ids(.toilet), [1])
        XCTAssertEqual(ids(.aid), [2])
        XCTAssertEqual(ids(.all), [1, 2])
    }
}
