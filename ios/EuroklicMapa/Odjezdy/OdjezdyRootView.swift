import SwiftUI

/// Vstupní bod části "Doprava" (veřejná doprava): mapa, vyhledávání a oblíbené zastávky na dosah.
///
/// Nepotřebuje žádné závislosti ani environment z hlavní appky; barvy sleduje podle systému
/// (světlý/tmavý) a zvolené palety (`@AppStorage("od_palette")`). Vlastní spodní lištu nemá —
/// tu dává hlavní appka (Toalety · Doprava · Nastavení).
struct OdjezdyRootView: View {
    enum Panel: Identifiable {
        case search, favorites
        var id: Int { self == .search ? 0 : 1 }
    }

    @Environment(\.colorScheme) private var scheme
    @Environment(\.scenePhase) private var scenePhase
    @AppStorage(ODTheme.paletteKey) private var paletteId: String = ODPalette.defaultId

    @State private var panel: Panel?
    @StateObject private var map = ODMapViewModel()
    @StateObject private var favorites = ODFavoritesStore()
    @StateObject private var location = ODLocationProvider()

    var body: some View {
        let colors = ODColors.make(paletteId: paletteId, isDark: scheme == .dark)
        ODMapTab(
            vm: map,
            location: location,
            onOpenSearch: { panel = .search },
            onOpenFavorites: { panel = .favorites }
        )
        .sheet(item: $panel) { which in
            Group {
                switch which {
                case .search:
                    ODSearchTab(
                        location: location,
                        onShowVehicle: { vehicle in
                            map.focus(vehicle: vehicle)
                            panel = nil
                        },
                        onShowStopOnMap: { stop in
                            map.center(on: stop.coordinate, meters: 900)
                            panel = nil
                        }
                    )
                case .favorites:
                    ODFavoritesTab(onShowStopOnMap: { stop in
                        map.center(on: stop.coordinate, meters: 900)
                        panel = nil
                    })
                }
            }
            .environment(\.odColors, colors)
            .environmentObject(favorites)
            .presentationDragIndicator(.visible)
        }
        .tint(colors.accent)
        .background(colors.bg.ignoresSafeArea())
        .environment(\.odColors, colors)
        .environmentObject(favorites)
        .onAppear { map.setSceneActive(scenePhase == .active) }
        .onChange(of: scenePhase) { _, phase in
            map.setSceneActive(phase == .active)
        }
    }
}
