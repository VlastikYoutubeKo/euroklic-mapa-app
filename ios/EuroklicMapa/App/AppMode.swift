import SwiftUI

/// The app has two modes sharing one install: Euroklíč (accessible toilets) and Odjezdy
/// (public transport, like app.odjezdy.online). The choice is remembered.
enum AppMode: String, CaseIterable, Identifiable {
    case euroklic
    case odjezdy

    static let storageKey = "app_mode"
    var id: String { rawValue }

    var label: String {
        switch self {
        case .euroklic: return L("Euroklíč")
        case .odjezdy: return L("Odjezdy")
        }
    }
}

/// Row used in both Více screens to switch mode.
struct ModePickerSection: View {
    @AppStorage(AppMode.storageKey) private var mode: AppMode = .euroklic

    var body: some View {
        Section {
            Picker("Režim aplikace", selection: $mode) {
                ForEach(AppMode.allCases) { Text($0.label).tag($0) }
            }
            .pickerStyle(.segmented)
            .onChange(of: mode) { newMode in
                if newMode == .odjezdy { Analytics.track(.modeDeparture) }
            }
        } header: {
            Text("Režim aplikace")
        } footer: {
            Text("Euroklíč: toalety s Euroklíčem. Odjezdy: veřejná doprava, odjezdy a vozidla na mapě.")
        }
    }
}

/// Which parts of the app the person wants. Whatever is switched off has no tab and no screen.
enum AppModules: String, CaseIterable, Identifiable {
    case both, toilets, transport

    static let storageKey = "app_modules"
    static let onboardingKey = "onboarding_done_v2"
    var id: String { rawValue }

    var label: String {
        switch self {
        case .both: return L("Toalety i doprava")
        case .toilets: return L("Jen toalety")
        case .transport: return L("Jen doprava")
        }
    }
    var showsToilets: Bool { self != .transport }
    var showsTransport: Bool { self != .toilets }
}

/// Nastavení: choose which parts of the app are on.
struct ModulesPickerSection: View {
    @AppStorage(AppModules.storageKey) private var modules: AppModules = .both

    var body: some View {
        Section {
            Picker("Co v aplikaci chcete", selection: $modules) {
                ForEach(AppModules.allCases) { Text($0.label).tag($0) }
            }
            .pickerStyle(.inline)
            .labelsHidden()
        } header: {
            Text("Co v aplikaci chcete")
        } footer: {
            Text("Co vypnete, nemá v aplikaci záložku ani obrazovku. Kdykoli to můžete změnit.")
        }
    }
}
