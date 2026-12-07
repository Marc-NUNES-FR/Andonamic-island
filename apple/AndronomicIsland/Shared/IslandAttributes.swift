import ActivityKit
import Foundation
import SwiftUI

/// Les modules disponibles dans l'île.
enum IslandModule: String, Codable, Hashable, CaseIterable {
    case timer
    case music
    case battery
    case clock
    case customText

    var symbolName: String {
        switch self {
        case .timer: return "timer"
        case .music: return "music.note"
        case .battery: return "battery.75percent"
        case .clock: return "clock"
        case .customText: return "text.bubble"
        }
    }

    var displayName: String {
        switch self {
        case .timer: return String(localized: "Minuteur")
        case .music: return String(localized: "Musique")
        case .battery: return String(localized: "Batterie")
        case .clock: return String(localized: "Horloge")
        case .customText: return String(localized: "Texte personnalisé")
        }
    }
}

/// Attributs de la Live Activity : une seule activité "Andronomic Island"
/// affiche à tout moment un seul module, avec l'accent choisi par l'utilisateur.
struct IslandAttributes: ActivityAttributes {
    struct ContentState: Codable & Hashable {
        var module: IslandModule
        var accentHex: String

        var timerEnd: Date?
        var timerLabel: String?

        var songTitle: String?
        var songArtist: String?
        var artworkData: Data?

        var customText: String?

        var batteryLevel: Int?
        var batteryCharging: Bool?
    }

    /// Nom interne utilisé pour retrouver l'activité (un seul module à la fois).
    var activityName: String
}

extension Color {
    /// Décode une couleur depuis un hex "#RRGGBB" (avec ou sans '#').
    init(glassHex hex: String) {
        var sanitized = hex.trimmingCharacters(in: .whitespacesAndNewlines)
        if sanitized.hasPrefix("#") { sanitized.removeFirst() }
        var value: UInt64 = 0
        Scanner(string: sanitized).scanHexInt64(&value)
        let red = Double((value >> 16) & 0xFF) / 255.0
        let green = Double((value >> 8) & 0xFF) / 255.0
        let blue = Double(value & 0xFF) / 255.0
        self.init(red: red, green: green, blue: blue)
    }
}
