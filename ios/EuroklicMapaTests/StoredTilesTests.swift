import XCTest
@testable import EuroklicMapa

final class StoredTilesTests: XCTestCase {
    func testDeletesOnlyTheTiles() throws {
        let fm = FileManager.default
        let base = fm.temporaryDirectory.appendingPathComponent(UUID().uuidString, isDirectory: true)
        defer { try? fm.removeItem(at: base) }
        let tiles = base.appendingPathComponent("tiles/10/5", isDirectory: true)
        try fm.createDirectory(at: tiles, withIntermediateDirectories: true)
        try Data([1]).write(to: tiles.appendingPathComponent("3.png"))
        let other = base.appendingPathComponent("other.json")
        try Data([2]).write(to: other)

        let cache = URLCache(memoryCapacity: 0, diskCapacity: 0)
        MapyTiles.deleteStored(in: base, urlCache: cache)
        MapyTiles.deleteStored(in: base, urlCache: cache)

        XCTAssertFalse(fm.fileExists(atPath: base.appendingPathComponent("tiles").path))
        XCTAssertTrue(fm.fileExists(atPath: other.path))
    }

    func testTileSessionHasNoCache() {
        XCTAssertNil(MapyTileOverlay.session.configuration.urlCache)
    }
}
