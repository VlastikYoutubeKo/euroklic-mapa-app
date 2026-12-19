import Foundation
import Observation

/// Notice the author posts from the web admin (e.g. "NRZP paused key distribution").
struct Announcement: Decodable, Identifiable, Equatable {
    let id: Int
    let title: String
    let text: String
    let text_en: String?
    let url: String?
    /// `info` | `warning` | `critical`
    let severity: String

    var isUrgent: Bool { severity != "info" }
    var body: String { appIsCzech ? text : (text_en?.isEmpty == false ? text_en! : text) }
}

private struct AnnouncementsResponse: Decodable {
    let success: Bool
    let announcements: [Announcement]
}

/// Fetched once per launch, kept in memory; a failure just means no banner. Dismissed ids are
/// remembered so a closed notice stays closed while a new one still shows.
@MainActor
@Observable
final class AnnouncementStore {
    private(set) var all: [Announcement] = []
    private var dismissed: Set<Int>

    private static let dismissedKey = "dismissed_announcements"

    init() {
        dismissed = Set((UserDefaults.standard.array(forKey: Self.dismissedKey) as? [Int]) ?? [])
    }

    var current: Announcement? { all.first { !dismissed.contains($0.id) } }

    func refresh() async {
        var comps = URLComponents(url: EuroklicAPI.baseURL.appendingPathComponent("api_announcements.php"), resolvingAgainstBaseURL: false)!
        comps.queryItems = [URLQueryItem(name: "platform", value: "ios")]
        guard let url = comps.url,
              let (data, response) = try? await URLSession.shared.data(from: url),
              (response as? HTTPURLResponse)?.statusCode == 200,
              let decoded = try? JSONDecoder().decode(AnnouncementsResponse.self, from: data),
              decoded.success else { return }
        all = decoded.announcements
    }

    func dismiss(_ id: Int) {
        dismissed.insert(id)
        UserDefaults.standard.set(Array(dismissed), forKey: Self.dismissedKey)
    }
}
