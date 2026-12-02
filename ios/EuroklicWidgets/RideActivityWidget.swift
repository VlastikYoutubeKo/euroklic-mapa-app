import ActivityKit
import SwiftUI
import WidgetKit

/// Živá aktivita průvodce během jízdy: stav jízdy na zamčené obrazovce a v Dynamic Island.
struct RideActivityWidget: Widget {
    var body: some WidgetConfiguration {
        ActivityConfiguration(for: RideActivityAttributes.self) { context in
            lockScreen(context)
                .padding(16)
                .activityBackgroundTint(context.state.urgent ? Color(hex: 0xC4161C) : Color(hex: 0x16181D))
                .activitySystemActionForegroundColor(.white)
        } dynamicIsland: { context in
            DynamicIsland {
                DynamicIslandExpandedRegion(.leading) {
                    badge(context.state)
                }
                DynamicIslandExpandedRegion(.trailing) {
                    Image(systemName: context.state.urgent ? "bell.fill" : "location.fill")
                        .foregroundStyle(context.state.urgent ? .yellow : .white)
                }
                DynamicIslandExpandedRegion(.center) {
                    Text(context.state.title).font(.headline).lineLimit(2)
                }
                DynamicIslandExpandedRegion(.bottom) {
                    Text(context.state.detail).font(.subheadline).lineLimit(2)
                }
            } compactLeading: {
                badge(context.state)
            } compactTrailing: {
                Image(systemName: context.state.urgent ? "bell.fill" : "location.fill")
                    .foregroundStyle(context.state.urgent ? .yellow : .white)
            } minimal: {
                Image(systemName: context.state.urgent ? "bell.fill" : "bus.fill")
            }
        }
    }

    private func lockScreen(_ context: ActivityViewContext<RideActivityAttributes>) -> some View {
        HStack(alignment: .center, spacing: 12) {
            badge(context.state)
            VStack(alignment: .leading, spacing: 3) {
                Text(context.state.title)
                    .font(.headline)
                    .foregroundStyle(.white)
                    .lineLimit(2)
                Text(context.state.detail)
                    .font(.subheadline)
                    .foregroundStyle(.white.opacity(0.85))
                    .lineLimit(2)
            }
            Spacer(minLength: 0)
        }
    }

    @ViewBuilder
    private func badge(_ state: RideActivityAttributes.ContentState) -> some View {
        if state.lineLabel.isEmpty {
            Image(systemName: "figure.walk").foregroundStyle(.white)
        } else {
            Text(state.lineLabel)
                .font(.subheadline.weight(.bold))
                .foregroundStyle(.white)
                .padding(.horizontal, 7)
                .padding(.vertical, 2)
                .background(RoundedRectangle(cornerRadius: 4).fill(color(for: state.mode)))
        }
    }

    private func color(for mode: String?) -> Color {
        switch mode {
        case "train": return Color(hex: 0x0B7A4B)
        case "tram": return Color(hex: 0xC4161C)
        case "metro": return Color(hex: 0x3A4350)
        case "bus", "trolleybus", "ferry": return Color(hex: 0x1D5FD1)
        default: return Color(hex: 0x5C6470)
        }
    }
}
