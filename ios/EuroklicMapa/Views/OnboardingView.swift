import SwiftUI

/// Vstup do appky. První spuštění ukáže otázku „Co hledáte?“ (viz RootTabView); stávající uživatelé ji nevidí.
struct AppEntryView: View {
    init() {
        // Existing users (they have a stored version for "Co je nového") skip the first-run question.
        let d = UserDefaults.standard
        if d.object(forKey: AppModules.onboardingKey) == nil,
           !(d.string(forKey: "last_seen_version") ?? "").isEmpty {
            d.set(true, forKey: AppModules.onboardingKey)
        }
    }

    var body: some View {
        RootTabView()
    }
}
