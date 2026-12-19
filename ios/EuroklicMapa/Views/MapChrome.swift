import SwiftUI

// Shared map chrome: the toilet map and the Odjezdy map use the same top row, search bar and
// filter chips, so switching modes changes the content, not the controls.

/// Filter chip: selected = brand fill + white text + checkmark, otherwise material with a hairline.
struct MapChip: View {
    let title: String
    var symbol: String?
    let isOn: Bool
    /// Multi-select filters (Odjezdy) read as toggles; single-select (toilets) as a selected button.
    var isToggle = false
    /// Longer name for VoiceOver when the visible title is abbreviated.
    var accessibilityTitle: String?
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            HStack(spacing: 5) {
                if isOn {
                    Image(systemName: "checkmark").font(.caption.weight(.bold))
                } else if let symbol {
                    Image(systemName: symbol).font(.caption.weight(.semibold))
                }
                Text(title).font(.footnote.weight(isOn ? .semibold : .regular))
            }
            .foregroundStyle(isOn ? Color.white : Color.primary)
            .padding(.horizontal, 12)
            .frame(minHeight: 34)
            .background(Capsule().fill(isOn ? AnyShapeStyle(Theme.brand) : AnyShapeStyle(.regularMaterial)))
            .overlay(Capsule().stroke(isOn ? Color.clear : Color(.separator), lineWidth: 0.5))
            .frame(minHeight: 44)
            .contentShape(Capsule())
        }
        .buttonStyle(.plain)
        .accessibilityLabel(accessibilityTitle ?? title)
        .modifier(MapChipTraits(isOn: isOn, isToggle: isToggle))
    }
}

private struct MapChipTraits: ViewModifier {
    let isOn: Bool
    let isToggle: Bool

    func body(content: Content) -> some View {
        if isToggle {
            content
                .accessibilityValue(isOn ? L("zapnuto") : L("vypnuto"))
                .accessibilityAddTraits(.isToggle)
        } else {
            content.accessibilityAddTraits(isOn ? .isSelected : [])
        }
    }
}

/// Round 44 pt button in the top row (location, "…").
struct MapRoundButtonLabel<Content: View>: View {
    @ViewBuilder let content: Content

    var body: some View {
        content
            .font(.body.weight(.semibold))
            .foregroundStyle(Theme.tint)
            .frame(width: 44, height: 44)
            .background(Circle().fill(.regularMaterial))
            .overlay(Circle().stroke(Color(.separator), lineWidth: 0.5))
            .contentShape(Circle())
    }
}

extension View {
    /// The search bar background shared by both maps.
    func mapSearchBarBackground() -> some View {
        background(RoundedRectangle(cornerRadius: 22, style: .continuous).fill(.regularMaterial))
    }
}
