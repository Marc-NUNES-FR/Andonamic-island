import ActivityKit
import Foundation
import UIKit

/// Point d'entrée unique vers ActivityKit côté application :
/// démarrage, mise à jour et arrêt de la Live Activity.
@MainActor
final class LiveActivityManager: ObservableObject {
    static let shared = LiveActivityManager()

    @Published var activeActivityID: String?
    @Published var lastErrorMessage: String?

    private var batteryObserver: NSObjectProtocol?

    var areActivitiesEnabled: Bool {
        ActivityAuthorizationInfo().areActivitiesEnabled
    }

    var currentActivity: Activity<IslandAttributes>? {
        if let id = activeActivityID {
            return Activity<IslandAttributes>.activities.first { $0.id == id }
        }
        return nil
    }

    var isActive: Bool {
        currentActivity != nil
    }

    /// Arrête toute activité existante puis démarre le module demandé.
    func startActivity(named name: String, state: IslandAttributes.ContentState) async {
        guard areActivitiesEnabled else {
            lastErrorMessage = String(localized: "Les activités en direct sont désactivées dans Réglages.")
            return
        }
        await endAll()
        do {
            let activity = try Activity.request(
                attributes: IslandAttributes(activityName: name),
                content: ActivityContent(state: state, staleDate: nil)
            )
            activeActivityID = activity.id
            lastErrorMessage = nil
            observeActivityState(activity)
        } catch {
            lastErrorMessage = error.localizedDescription
        }
    }

    /// Met à jour le contenu de l'activité courante (texte, batterie, thème...).
    func update(state: IslandAttributes.ContentState) async {
        guard let activity = currentActivity else { return }
        await activity.update(ActivityContent(state: state, staleDate: nil))
    }

    func endAll() async {
        batteryObserver.map { NotificationCenter.default.removeObserver($0) }
        batteryObserver = nil
        for activity in Activity<IslandAttributes>.activities {
            await activity.end(activity.content, dismissalPolicy: .immediate)
        }
        activeActivityID = nil
    }

    /// Active la surveillance système de la batterie pour le module dédié.
    func startBatteryMonitoring() {
        UIDevice.current.isBatteryMonitoringEnabled = true
        guard batteryObserver == nil else { return }
        batteryObserver = NotificationCenter.default.addObserver(
            forName: UIDevice.batteryLevelDidChangeNotification,
            object: nil,
            queue: .main
        ) { [weak self] _ in
            Task { @MainActor [weak self] in
                await self?.pushCurrentBatteryState()
            }
        }
    }

    func pushCurrentBatteryState() async {
        guard let activity = currentActivity, activity.content.state.module == .battery else { return }
        let device = UIDevice.current
        guard device.batteryState != .unknown else { return }
        var state = activity.content.state
        state.batteryLevel = max(0, min(100, Int(round(device.batteryLevel * 100))))
        state.batteryCharging = device.batteryState == .charging || device.batteryState == .full
        await activity.update(ActivityContent(state: state, staleDate: nil))
    }

    private func observeActivityState(_ activity: Activity<IslandAttributes>) {
        Task { [weak self] in
            for await activityState in activity.activityStateUpdates {
                guard let self else { return }
                if activityState == .ended || activityState == .dismissed {
                    if self.activeActivityID == activity.id {
                        self.activeActivityID = nil
                    }
                }
            }
        }
    }
}

extension IslandAttributes.ContentState {
    /// État de base commun à tous les modules (module + couleur d'accent).
    static func base(module: IslandModule, accentHex: String) -> IslandAttributes.ContentState {
        IslandAttributes.ContentState(
            module: module,
            accentHex: accentHex,
            timerEnd: nil,
            timerLabel: nil,
            songTitle: nil,
            songArtist: nil,
            artworkData: nil,
            customText: nil,
            batteryLevel: nil,
            batteryCharging: nil
        )
    }
}
