import SwiftUI

/// First run: one question, three big answers, nothing to log in to. Skippable (= both);
/// the answer can be changed any time in Nastavení.
struct ModulesOnboardingView: View {
    @AppStorage(AppModules.storageKey) private var modules: AppModules = .both
    @AppStorage(AppModules.onboardingKey) private var done = false
    /// Stored only at the very end, so the map does not start (and ask for location) behind the tour.
    @State private var chosen: AppModules?
    @State private var touring = false

    var body: some View {
        if let chosen {
            if touring {
                AppTourView(modules: chosen) { finish(chosen) }
            } else {
                TourQuestionView(onYes: { touring = true }, onNo: { finish(chosen) })
            }
        } else {
            question
        }
    }

    private func finish(_ value: AppModules) {
        modules = value
        done = true
    }

    private var question: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 16) {
                Text("Co hledáte?")
                    .font(.largeTitle.bold())
                    .accessibilityAddTraits(.isHeader)
                Text("Vyberte, co chcete v aplikaci mít. Kdykoli to změníte v Nastavení.")
                    .font(.body)
                    .foregroundStyle(.secondary)
                choice(.toilets, "figure.roll", L("Jen toalety"), L("Bezbariérové WC s Euroklíčem"))
                choice(.transport, "bus.fill", L("Jen dopravu"), L("Odjezdy, spojení a vozidla na mapě"))
                choice(.both, "square.grid.2x2", L("Obojí"), L("Toalety i doprava"))
                Text("Přihlášení není potřeba. Přihlásit se můžete později v Nastavení.")
                    .font(.footnote)
                    .foregroundStyle(.secondary)
                Button(L("Přeskočit")) { done = true }
                    .frame(maxWidth: .infinity, minHeight: 48)
            }
            .padding(24)
        }
        .interactiveDismissDisabled()
    }

    private func choice(_ value: AppModules, _ symbol: String, _ title: String, _ subtitle: String) -> some View {
        Button {
            chosen = value
        } label: {
            HStack(spacing: 14) {
                Image(systemName: symbol).font(.title2).frame(width: 32).accessibilityHidden(true)
                VStack(alignment: .leading, spacing: 2) {
                    Text(title).font(.headline)
                    Text(subtitle).font(.subheadline).foregroundStyle(.secondary)
                }
                Spacer(minLength: 0)
            }
            .padding(16)
            .frame(maxWidth: .infinity, minHeight: 72, alignment: .leading)
            .background(RoundedRectangle(cornerRadius: 16, style: .continuous).fill(Color(.secondarySystemGroupedBackground)))
            .overlay(RoundedRectangle(cornerRadius: 16, style: .continuous).stroke(Color(.separator), lineWidth: 1))
        }
        .buttonStyle(.plain)
        .accessibilityElement(children: .combine)
    }
}
