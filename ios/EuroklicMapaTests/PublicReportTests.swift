import XCTest
@testable import EuroklicMapa

final class PublicReportTests: XCTestCase {
    /// Only what the server shows publicly has a public text; unknown reasons stay hidden.
    func testPublicTextMatchesPublicReasons() {
        for reason in ReportReason.allCases {
            XCTAssertEqual(ReportReason.publicText(reason.rawValue) != nil, reason.isPublic, reason.rawValue)
        }
        XCTAssertNil(ReportReason.publicText(nil))
        XCTAssertNil(ReportReason.publicText("something_new"))
    }
}
