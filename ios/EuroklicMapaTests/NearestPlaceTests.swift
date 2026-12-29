import CoreLocation
import XCTest
@testable import EuroklicMapa

final class NearestPlaceTests: XCTestCase {
    private let here = CLLocation(latitude: 50, longitude: 14)

    private func item(_ id: Int, lat: Double, isPickup: Bool = false, amenity: String? = nil) -> PlaceItem {
        PlaceItem(id: id, isPickup: isPickup, name: "x\(id)", subtitle: nil, latitude: lat, longitude: 14, source: "osm",
                  likes: 0, dislikes: 0, lastVerified: nil, webUrl: nil, openingHours: nil, access: nil, wheelchair: nil,
                  accessibilityNote: nil, country: nil, floorPlanUrl: nil, photoUrl: nil, precision: nil, phone: nil,
                  description: nil, note: nil, amenity: amenity)
    }

    func testNearestToiletSkipsPickupPointsAndPlatforms() {
        let wc = [item(4, lat: 50.1), item(2, lat: 50.002, amenity: "lift"), item(3, lat: 50.003)]
        let pickups = [item(1, lat: 50.001, isPickup: true)]
        func nearest(_ c: PlacesStore.Category) -> Int? {
            PlacesStore.nearest(wc: wc, pickups: pickups, to: here, category: c)?.id
        }
        XCTAssertEqual(nearest(.all), 3)
        XCTAssertEqual(nearest(.toilet), 3)
        XCTAssertEqual(nearest(.pickup), 1)
        XCTAssertEqual(nearest(.aid), 2)
        XCTAssertNil(PlacesStore.nearest(wc: [], pickups: pickups, to: here, category: .all))
    }

    func testSourceOnlyNoteIsHidden() {
        XCTAssertTrue(DetailView.isSourceOnly("Zdroj: cd.cz"))
        XCTAssertFalse(DetailView.isSourceOnly("Klíč si vyzvednete v pokladně."))
        XCTAssertFalse(DetailView.isSourceOnly("Zdroj: cd.cz\nWC je do konce roku mimo provoz"))
    }

    func testAddressIsShortened() {
        let hit = GeoResult(id: 1, name: "Praha hlavní nádraží, Wilsonova, Vinohrady, Praha", coordinate: .init(latitude: 50, longitude: 14))
        XCTAssertEqual(hit.shortName, "Praha hlavní nádraží, Wilsonova")
    }
}
