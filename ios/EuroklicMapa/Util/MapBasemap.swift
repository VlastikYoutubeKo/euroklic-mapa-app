import MapKit
import SwiftUI
import UIKit

/// Which basemap the user prefers. Persisted under `map_provider`
/// (`@AppStorage` in SwiftUI, `UserDefaults` in the UIKit map wrappers).
enum MapProvider: String, CaseIterable, Identifiable {
    case mapy
    case apple

    static let storageKey = "map_provider"
    var id: String { rawValue }

    var label: String {
        switch self {
        case .mapy: return "Mapy.com"
        case .apple: return "Apple Maps"
        }
    }

    /// Current choice for UIKit wrappers that are rebuilt per screen.
    static var stored: MapProvider {
        MapProvider(rawValue: UserDefaults.standard.string(forKey: storageKey) ?? "") ?? .mapy
    }
}

extension MKMapView {
    /// Switches the basemap: Mapy.com raster tiles (needs the build-time key)
    /// or Apple's own. Safe to call repeatedly. The screen has to show `MapyAttribution` over the map.
    func applyBasemap(_ provider: MapProvider) {
        overlays.compactMap { $0 as? MKTileOverlay }.forEach { removeOverlay($0) }

        guard provider == .mapy, !MapyTiles.urlTemplate.isEmpty else { return }
        let tiles = CachedTileOverlay(urlTemplate: MapyTiles.urlTemplate)
        tiles.tileSize = CGSize(width: 256, height: 256)
        tiles.canReplaceMapContent = true // raster tiles replace Apple's basemap
        addOverlay(tiles, level: .aboveLabels)
    }
}

/// Logo and copyright that the Mapy.com terms require on every map with their tiles: logo at least 30 px tall
/// linked to mapy.com, text linked to the copyright page. Shows nothing over Apple Maps.
/// Keep it where no panel or sheet covers it.
struct MapyAttribution: View {
    @AppStorage(MapProvider.storageKey) private var provider: MapProvider = .mapy

    var body: some View {
        if provider == .mapy, !MapyTiles.urlTemplate.isEmpty {
            HStack(spacing: 4) {
                Link(destination: URL(string: "https://mapy.com/")!) {
                    Image("MapyLogo").resizable().frame(width: 100, height: 30).frame(minHeight: 44)
                }
                .accessibilityLabel("Mapy.com")
                Link(destination: URL(string: "https://api.mapy.com/copyright")!) {
                    Text("© Seznam.cz a.s. a další")
                        .font(.caption2)
                        .foregroundStyle(Color.primary)
                        .padding(.horizontal, 6)
                        .padding(.vertical, 2)
                        .background(RoundedRectangle(cornerRadius: 4).fill(Color(.systemBackground).opacity(0.85)))
                        .frame(minHeight: 44)
                }
            }
            .dynamicTypeSize(...DynamicTypeSize.xxxLarge)
            .padding(.horizontal, 8)
        }
    }
}
