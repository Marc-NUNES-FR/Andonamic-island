import SwiftUI

struct IslandTheme: Identifiable, Hashable {
    let name: String
    let hex: String
    var id: String { hex }
}

enum IslandThemes {
    static let all: [IslandTheme] = [
        IslandTheme(name: "Verre", hex: "#30B0C7"),
        IslandTheme(name: "Océan", hex: "#0A84FF"),
        IslandTheme(name: "Menthe", hex: "#30D158"),
        IslandTheme(name: "Soleil", hex: "#FFD60A"),
        IslandTheme(name: "Lavande", hex: "#BF5AF2"),
        IslandTheme(name: "Orage", hex: "#98989D"),
    ]
}

@MainActor
final class ThemeStore: ObservableObject {
    static let storageKey = "andronomicAccentHex"

    @Published var accentHex: String {
        didSet {
            UserDefaults.standard.set(accentHex, forKey: Self.storageKey)
        }
    }

    init() {
        let stored = UserDefaults.standard.string(forKey: Self.storageKey)
        self.accentHex = stored ?? IslandThemes.all[0].hex
    }

    var accent: Color {
        Color(glassHex: accentHex)
    }

    func apply(_ theme: IslandTheme) {
        accentHex = theme.hex
    }
}
