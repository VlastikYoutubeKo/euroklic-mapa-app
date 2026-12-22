import SwiftUI

/// 3 tabs, same IA as the Android app: Toalety / Doprava / Nastavení (a part can be switched off).
struct RootTabView: View {
    @AppStorage("last_seen_version") private var lastSeenVersion = ""
    @State private var whatsNew: ChangelogEntry?
    @State private var announcements = AnnouncementStore()

    @AppStorage(AppModules.storageKey) private var modules: AppModules = .both
    @AppStorage(AppModules.onboardingKey) private var onboardingDone = false
    @State private var tab: Tab = .toilets

    enum Tab: Hashable { case toilets, transport, settings }

    var body: some View {
        // The tabs must not exist behind the first-run question: the map would ask for location
        // before the person has read anything.
        if onboardingDone {
            tabs
        } else {
            ModulesOnboardingView()
        }
    }

    private var tabs: some View {
        TabView(selection: $tab) {
            if modules.showsToilets {
                MapScreen()
                    .tabItem { Label("Toalety", systemImage: "figure.roll") }
                    .tag(Tab.toilets)
            }
            if modules.showsTransport {
                OdjezdyRootView()
                    .tabItem { Label("Doprava", systemImage: "bus.fill") }
                    .tag(Tab.transport)
            }
            MoreView()
                .tabItem { Label("Nastavení", systemImage: "gearshape") }
                .tag(Tab.settings)
        }
        .onAppear { fixTab() }
        .onChange(of: modules) { _ in fixTab() }
        .safeAreaInset(edge: .top, spacing: 0) {
            if let notice = announcements.current {
                AnnouncementBanner(announcement: notice) { announcements.dismiss(notice.id) }
            }
        }
        .task { await announcements.refresh() }
        .sheet(item: $whatsNew) { WhatsNewSheet(entry: $0) }
        .onAppear(perform: checkWhatsNew)
    }

    /// Keeps the selected tab valid when a part is switched off (or on first launch with only transport).
    private func fixTab() {
        if tab == .toilets && !modules.showsToilets { tab = .transport }
        if tab == .transport && !modules.showsTransport { tab = .toilets }
    }

    /// First launch ever: just remember the version. After an update: show that release's notes once.
    private func checkWhatsNew() {
        let current = Changelog.currentVersion
        guard !current.isEmpty, lastSeenVersion != current else { return }
        defer { lastSeenVersion = current }
        guard !lastSeenVersion.isEmpty else { return }
        whatsNew = Changelog.entry(for: current, in: Changelog.load())
    }
}
