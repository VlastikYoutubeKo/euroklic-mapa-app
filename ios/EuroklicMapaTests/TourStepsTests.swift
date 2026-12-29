import XCTest
@testable import EuroklicMapa

final class TourStepsTests: XCTestCase {
    func testTourShowsOnlyTheChosenParts() {
        XCTAssertFalse(TourStep.steps(for: .toilets).contains(.transport))
        XCTAssertEqual(TourStep.steps(for: .transport), [.transport])
        XCTAssertEqual(TourStep.steps(for: .both), TourStep.allCases)
    }
}
