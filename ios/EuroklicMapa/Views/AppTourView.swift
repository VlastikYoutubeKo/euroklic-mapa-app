import SwiftUI

/// One step of "Jak aplikace funguje". Only the parts the person has switched on are shown
/// (the ride guide opens from a toilet's "Spojení MHD").
enum TourStep: CaseIterable {
    case find, card, navigate, rideGuide, transport

    static func steps(for modules: AppModules) -> [TourStep] {
        switch modules {
        case .toilets: return [.find, .card, .navigate, .rideGuide]
        case .transport: return [.transport]
        case .both: return allCases
        }
    }

    var title: String {
        switch self {
        case .find: return L("Najděte nejbližší WC")
        case .card: return L("Podívejte se, co je to za místo")
        case .navigate: return L("Nechte se dovést")
        case .rideGuide: return L("Průvodce vám řekne, kdy vystoupit")
        case .transport: return L("Odjezdy a vozidla")
        }
    }

    var text: String {
        switch self {
        case .find: return L("Na mapě klepněte na modré tlačítko „Nejbližší WC“. Aplikace se zeptá na polohu a najde nejbližší toaletu. Nechcete polohu povolit? Napište nahoru adresu.")
        case .card: return L("Dole se ukáže karta místa: jak je daleko a jestli ostatním klíč fungoval. Klepnutím na podrobnosti zjistíte víc.")
        case .navigate: return L("„Navigovat“ otevře Mapy v telefonu a ty vás dovedou pěšky. Autobusem, tramvají nebo vlakem? V podrobnostech místa zvolte „Spojení MHD“.")
        case .rideGuide: return L("U nalezeného spojení zapněte „Průvodce během jízdy“. Sleduje cestu a před vaší zastávkou vás upozorní i hlasem.")
        case .transport: return L("V záložce Doprava klepněte na zastávku a uvidíte nejbližší odjezdy. Na mapě jsou i vozidla, která právě jedou.")
        }
    }
}

/// Asked right after the first-run choice: the tour never starts by itself.
struct TourQuestionView: View {
    let onYes: () -> Void
    let onNo: () -> Void
    @AccessibilityFocusState private var titleFocused: Bool

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 16) {
                Text("Chcete ukázat, jak to funguje?")
                    .font(.largeTitle.bold())
                    .accessibilityAddTraits(.isHeader)
                    .accessibilityFocused($titleFocused)
                Text("Zabere to asi minutu. Ukázku najdete kdykoli i v Nastavení.")
                    .foregroundStyle(.secondary)
                TourButton(title: L("Ano, ukázat"), action: onYes)
                Button(action: onNo) {
                    Text("Ne, rovnou začít").font(.headline).frame(maxWidth: .infinity, minHeight: 44)
                }
                .buttonStyle(.bordered)
                .buttonBorderShape(.roundedRectangle(radius: 16))
            }
            .padding(24)
        }
        .onAppear { titleFocused = true }
    }
}

/// Short tour with small pictures of the real buttons. Asks for no permission and sends nothing.
struct AppTourView: View {
    let modules: AppModules
    let onDone: () -> Void

    @State private var index = 0
    @State private var speaker = RideSpeaker()
    @AccessibilityFocusState private var titleFocused: Bool

    private var steps: [TourStep] { TourStep.steps(for: modules) }
    private var step: TourStep { steps[min(index, steps.count - 1)] }
    private var isLast: Bool { index >= steps.count - 1 }

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 16) {
                HStack {
                    Text("Krok \(index + 1) ze \(steps.count)")
                        .font(.subheadline)
                        .foregroundStyle(.secondary)
                    Spacer()
                    if !isLast {
                        Button(L("Přeskočit"), action: finish).frame(minHeight: 44)
                    }
                }
                Text(step.title)
                    .font(.title.bold())
                    .accessibilityAddTraits(.isHeader)
                    .accessibilityFocused($titleFocused)
                Text(step.text)
                picture.accessibilityHidden(true)
                if step == .rideGuide {
                    Button {
                        speaker.stop()
                        speaker.speak(L("Příští zastávka je vaše: \(L("Náměstí"))") + ". " + L("Připravte se na výstup."), evenIfDisabled: true)
                    } label: {
                        Label("Přehrát ukázku hlasu", systemImage: "speaker.wave.2.fill")
                            .font(.headline)
                            .frame(maxWidth: .infinity, minHeight: 44)
                    }
                    .buttonStyle(.bordered)
                    .buttonBorderShape(.roundedRectangle(radius: 16))
                }
            }
            .padding(24)
        }
        .id(index) // each step starts at the top
        .safeAreaInset(edge: .bottom) {
            VStack(spacing: 4) {
                TourButton(title: isLast ? L("Hotovo") : L("Další")) {
                    if isLast { finish() } else { move(to: index + 1) }
                }
                if index > 0 {
                    Button(L("Zpět")) { move(to: index - 1) }.frame(maxWidth: .infinity, minHeight: 44)
                }
            }
            .padding(.horizontal, 24)
            .padding(.vertical, 10)
            .background(.bar)
        }
        .onDisappear { speaker.stop() }
    }

    private func move(to new: Int) {
        speaker.stop()
        index = new
        DispatchQueue.main.async { titleFocused = true }
    }

    private func finish() {
        speaker.stop()
        onDone()
    }

    private var picture: some View {
        VStack(alignment: .leading, spacing: 14) {
            switch step {
            case .find:
                pill(L("Nejbližší WC"), "location.fill", filled: true)
                Label("Hledat adresu", systemImage: "magnifyingglass")
            case .card:
                Text("WC v nákupním centru").font(.title3.bold())
                Text("✓ " + L("Ověřeno · \(4)👍")).font(.subheadline.weight(.semibold)).foregroundStyle(Theme.successText)
                Text(verbatim: "350 m")
            case .navigate:
                pill(L("Navigovat"), "arrow.triangle.turn.up.right.diamond.fill", filled: true)
                pill(L("Spojení MHD"), "bus.fill", filled: false)
            case .rideGuide:
                Text(L("Příští zastávka je vaše: \(L("Náměstí"))")).font(.title3.bold())
                Text("Připravte se na výstup.")
            case .transport:
                Label("12 · \(L("Náměstí")) · 3 min", systemImage: "bus.fill")
                Label("5 · \(L("Nádraží")) · 8 min", systemImage: "tram.fill")
            }
        }
        .padding(20)
        .frame(maxWidth: .infinity, alignment: .leading)
        .background(RoundedRectangle(cornerRadius: 16, style: .continuous).fill(Color(.secondarySystemBackground)))
    }

    private func pill(_ title: String, _ symbol: String, filled: Bool) -> some View {
        Label(title, systemImage: symbol)
            .font(.headline)
            .foregroundStyle(filled ? Color.white : Theme.tint)
            .padding(12)
            .frame(maxWidth: .infinity)
            .background(Capsule().fill(filled ? Theme.brand : Color(.tertiarySystemFill)))
    }
}

private struct TourButton: View {
    let title: String
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            Text(title).font(.headline).frame(maxWidth: .infinity, minHeight: 44)
        }
        .buttonStyle(.borderedProminent)
        .buttonBorderShape(.roundedRectangle(radius: 16))
        .tint(Theme.brand)
    }
}
