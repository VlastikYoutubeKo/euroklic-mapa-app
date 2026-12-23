import SwiftUI

@main
struct EuroklicMapaApp: App {
    @StateObject private var places = PlacesStore()
    @StateObject private var location = LocationService()
    @StateObject private var favorites = FavoritesStore()
    @StateObject private var auth = AuthSession()
    @StateObject private var update = UpdateStore()
    @StateObject private var route = RouteStore()
    @StateObject private var rideGuide = RideGuideStore()

    init() {
        Task.detached(priority: .utility) { MapyTiles.deleteStored() }
    }

    var body: some Scene {
        WindowGroup {
            AppEntryView()
                .safeAreaInset(edge: .top, spacing: 0) { RideGuideBanner() }
                .fullScreenCover(isPresented: $rideGuide.presentFromBanner) { RideGuideCover() }
                .environmentObject(places)
                .environmentObject(location)
                .environmentObject(favorites)
                .environmentObject(auth)
                .environmentObject(update)
                .environmentObject(route)
                .environmentObject(rideGuide)
                .tint(Theme.tint)
                .onAppear { Analytics.track(.appOpen) }
                .task { await update.refreshIfDue() }
        }
    }
}
