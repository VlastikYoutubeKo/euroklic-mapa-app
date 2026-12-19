import SwiftUI

/// One notice from the author: plain text, dismissible, icon as well as colour for warnings.
struct AnnouncementBanner: View {
    let announcement: Announcement
    let onDismiss: () -> Void
    @Environment(\.openURL) private var openURL

    var body: some View {
        HStack(alignment: .top, spacing: 10) {
            Image(systemName: announcement.isUrgent ? "exclamationmark.triangle.fill" : "info.circle.fill")
                .font(.title3)
                .foregroundStyle(announcement.isUrgent ? Color.orange : Theme.brand)
                .accessibilityHidden(true)
            VStack(alignment: .leading, spacing: 4) {
                Text(announcement.title.isEmpty ? L("Oznámení") : announcement.title)
                    .font(.headline)
                    .accessibilityAddTraits(.isHeader)
                if !announcement.body.isEmpty {
                    Text(announcement.body).font(.subheadline)
                }
                if let link = announcement.url, let url = URL(string: link) {
                    Button(L("Více informací")) { openURL(url) }
                        .font(.subheadline.weight(.semibold))
                        .frame(minHeight: 44, alignment: .leading)
                }
            }
            Spacer(minLength: 0)
            Button(action: onDismiss) {
                Image(systemName: "xmark")
                    .font(.body.weight(.semibold))
                    .frame(width: 44, height: 44)
            }
            .accessibilityLabel(L("Zavřít oznámení"))
        }
        .padding(.leading, 14)
        .padding(.vertical, 4)
        .background(RoundedRectangle(cornerRadius: 14).fill(Color(.secondarySystemBackground)))
        .overlay(RoundedRectangle(cornerRadius: 14).stroke(Color(.separator), lineWidth: 0.5))
        .padding(.horizontal, 12)
        .padding(.top, 6)
        .accessibilityElement(children: .contain)
        .onAppear { Analytics.track(.announcementView) }
    }
}
