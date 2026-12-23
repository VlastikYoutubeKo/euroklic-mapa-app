import Foundation
import MapKit

/// Mapy.com raster tile config. The key is injected at BUILD TIME via
/// `Secrets.xcconfig` → build setting `MAPY_APIKEY` → Info.plist `MapyApiKey`
/// (see project.yml). Never committed to VCS — copy
/// `Secrets.xcconfig.example` to `Secrets.xcconfig` before building.
enum MapyTiles {
    static let apiKey = (Bundle.main.object(forInfoDictionaryKey: "MapyApiKey") as? String) ?? ""

    /// Empty when the key is missing — callers skip the tile overlay and the
    /// app falls back to Apple's basemap instead of spamming 401s.
    static var urlTemplate: String {
        guard !apiKey.isEmpty, apiKey != "REPLACE_WITH_YOUR_MAPY_KEY" else { return "" }
        return "https://api.mapy.com/v1/maptiles/basic/256/{z}/{x}/{y}?apikey=\(apiKey)"
    }

    /// Deletes the tiles that versions up to 1.7.5 / 2.0.0-beta.2 kept on the phone (the terms forbid storing them).
    static func deleteStored(
        in base: URL = FileManager.default.urls(for: .applicationSupportDirectory, in: .userDomainMask)[0],
        urlCache: URLCache = .shared,
    ) {
        let dir = base.appendingPathComponent("tiles", isDirectory: true)
        guard FileManager.default.fileExists(atPath: dir.path) else { return }
        // Those versions also loaded tiles through the shared session, which has its own disk cache.
        urlCache.removeAllCachedResponses()
        try? FileManager.default.removeItem(at: dir)
    }
}

/// Mapy.com tiles straight from the network. The terms (4.6.2) forbid storing or caching tiles, so this uses
/// a session without any cache; `MKTileOverlay`'s own loading would go through the shared one.
final class MapyTileOverlay: MKTileOverlay {
    static let session: URLSession = {
        let config = URLSessionConfiguration.ephemeral
        config.urlCache = nil
        config.requestCachePolicy = .reloadIgnoringLocalCacheData
        return URLSession(configuration: config)
    }()

    override func loadTile(at path: MKTileOverlayPath, result: @escaping (Data?, Error?) -> Void) {
        Self.session.dataTask(with: url(forTilePath: path)) { data, response, error in
            if let data, (response as? HTTPURLResponse)?.statusCode == 200 {
                result(data, nil)
            } else {
                result(nil, error ?? URLError(.badServerResponse))
            }
        }.resume()
    }
}
