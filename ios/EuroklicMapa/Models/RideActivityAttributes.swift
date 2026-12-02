import ActivityKit
import Foundation

/// Živá aktivita průvodce (zamčená obrazovka a Dynamic Island). Soubor je v appce i v rozšíření widgetů.
/// Vše se aktualizuje přímo z appky, žádný server ani push.
struct RideActivityAttributes: ActivityAttributes {
    struct ContentState: Codable, Hashable {
        /// Např. „Jedete linkou 135“ nebo „Blíží se váš výstup: Na Smetance“.
        var title: String
        /// Např. „Další zastávka: Římská · zbývá 3“.
        var detail: String
        /// Označení linky pro štítek (prázdné, když se jde pěšky).
        var lineLabel: String
        /// `bus` / `tram` / `train` / `metro` / ... pro barvu štítku.
        var mode: String?
        /// Blíží se výstup: aktivita se zvýrazní.
        var urgent: Bool
    }

    /// Cíl cesty (název místa).
    var destination: String
}
