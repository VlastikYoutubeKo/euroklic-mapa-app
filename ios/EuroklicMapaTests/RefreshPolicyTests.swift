import XCTest
@testable import EuroklicMapa

final class RefreshPolicyTests: XCTestCase {
    func testStoredPlacesAreRefreshedOnceTheyAreOld() {
        let now = Date()
        XCTAssertTrue(PlacesStore.needsRefresh(isEmpty: true, lastSync: now, now: now))
        XCTAssertTrue(PlacesStore.needsRefresh(isEmpty: false, lastSync: nil, now: now))
        XCTAssertTrue(PlacesStore.needsRefresh(isEmpty: false, lastSync: now.addingTimeInterval(-7200), now: now))
        XCTAssertFalse(PlacesStore.needsRefresh(isEmpty: false, lastSync: now.addingTimeInterval(-600), now: now))
    }
}
