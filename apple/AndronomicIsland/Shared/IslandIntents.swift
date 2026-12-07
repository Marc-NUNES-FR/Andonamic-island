import ActivityKit
import AppIntents
import Foundation

/// iOS 17+ : permet d'arrêter la Live Activity directement depuis un bouton
/// de l'île, sans ouvrir l'application.
@available(iOS 17.0, *)
struct StopIslandActivityIntent: LiveActivityIntent {
    static let title: LocalizedStringResource = "Arrêter"
    static let description = IntentDescription("Arrête l'activité en direct Andronomic Island.")
    static let openAppWhenRun = false

    @Parameter(title: "Activité")
    var activityID: String

    init() {
        self.activityID = ""
    }

    init(activityID: String) {
        self.activityID = activityID
    }

    func perform() async throws -> some IntentResult {
        let activities = Activity<IslandAttributes>.activities
        if let target = activities.first(where: { $0.id == activityID }) {
            await target.end(target.content, dismissalPolicy: .immediate)
        } else {
            for activity in activities {
                await activity.end(activity.content, dismissalPolicy: .immediate)
            }
        }
        return .result()
    }
}
