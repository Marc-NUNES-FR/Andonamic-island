import SwiftUI

@main
struct AndronomicIslandApp: App {
    @StateObject private var themeStore = ThemeStore()

    var body: some Scene {
        WindowGroup {
            ContentView()
                .environmentObject(themeStore)
                .tint(Color(glassHex: themeStore.accentHex))
                .onOpenURL { url in
                    DeepLinkRouter.post(url)
                }
        }
    }
}

/// Routage des liens `andronomicisland://` provenant de l'île.
enum DeepLinkRouter {
    static let received = Notification.Name("andronomicisland.linkReceived")

    static func post(_ url: URL) {
        NotificationCenter.default.post(name: received, object: url)
    }
}
