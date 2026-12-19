import SwiftUI

/// Přepínač Toalety | Odjezdy. Stejný na obou mapách a na stejném místě (vlevo nahoře),
/// aby bylo vidět, že jde o dva režimy jedné aplikace a ve kterém právě jste.
struct ModeSwitchPill: View {
    @AppStorage(AppMode.storageKey) private var mode: AppMode = .euroklic

    var body: some View {
        HStack(spacing: 2) {
            segment(.euroklic, title: L("Toalety"), symbol: "figure.roll")
            segment(.odjezdy, title: L("Odjezdy"), symbol: "bus.fill")
        }
        .padding(3)
        .background(Capsule().fill(.regularMaterial))
        .overlay(Capsule().stroke(Color(.separator), lineWidth: 0.5))
        .shadow(color: .black.opacity(0.12), radius: 4, y: 2)
        .accessibilityElement(children: .contain)
        .accessibilityLabel(L("Režim aplikace"))
    }

    private func segment(_ target: AppMode, title: String, symbol: String) -> some View {
        let on = mode == target
        return Button {
            guard !on else { return }
            if target == .odjezdy { Analytics.track(.modeDeparture) }
            withAnimation(.easeInOut(duration: 0.2)) { mode = target }
        } label: {
            Label(title, systemImage: symbol)
                .font(.footnote.weight(.semibold))
                .lineLimit(1)
                .padding(.horizontal, 12)
                .frame(minHeight: 40)
                .foregroundStyle(on ? Color.white : Color.primary)
                .background(Capsule().fill(on ? Theme.brand : Color.clear))
                .contentShape(Capsule())
        }
        .buttonStyle(.plain)
        .frame(minHeight: 44)
        .accessibilityAddTraits(on ? .isSelected : [])
    }
}
