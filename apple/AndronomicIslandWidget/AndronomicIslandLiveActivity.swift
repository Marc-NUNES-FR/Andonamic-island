import ActivityKit
import SwiftUI
import UIKit
import WidgetKit

/// Live Activity unique : l'UI s'adapte au module affiché (minuteur, musique,
/// batterie, texte personnalisé). Sur iPhone sans Dynamic Island, le système
/// utilise automatiquement la présentation écran verrouillé ci-dessous.
struct AndronomicIslandLiveActivityWidget: Widget {
    private let deepLinkBase = "andronic://module/"

    var body: some WidgetConfiguration {
        ActivityConfiguration(for: IslandAttributes.self) { context in
            LockScreenIslandView(context: context)
                .widgetURL(URL(string: deepLinkBase + context.state.module.rawValue))
        } dynamicIsland: { context in
            DynamicIsland {
                DynamicIslandExpandedRegion(.leading) {
                    ArtworkView(state: context.state)
                        .frame(width: 44, height: 44)
                        .clipShape(RoundedRectangle(cornerRadius: 10))
                }
                DynamicIslandExpandedRegion(.center) {
                    VStack(alignment: .leading, spacing: 2) {
                        Text(title(for: context.state))
                            .font(.headline)
                            .lineLimit(1)
                        Text(subtitle(for: context.state))
                            .font(.caption)
                            .foregroundStyle(.secondary)
                            .lineLimit(1)
                    }
                }
                DynamicIslandExpandedRegion(.trailing) {
                    TrailingValueView(state: context.state)
                }
                DynamicIslandExpandedRegion(.bottom) {
                    ExpandedControls(context: context)
                }
            } compactLeading: {
                Image(systemName: context.state.module.symbolName)
                    .foregroundStyle(Color(glassHex: context.state.accentHex))
            } compactTrailing: {
                CompactTrailingView(state: context.state)
                    .padding(.trailing, 2)
            } minimal: {
                Image(systemName: context.state.module.symbolName)
                    .foregroundStyle(Color(glassHex: context.state.accentHex))
            }
            .widgetURL(URL(string: deepLinkBase + context.state.module.rawValue))
            .keylineTint(Color(glassHex: context.state.accentHex))
        }
    }

    private func title(for state: IslandAttributes.ContentState) -> String {
        switch state.module {
        case .timer:
            return state.timerLabel ?? String(localized: "Minuteur")
        case .music:
            return state.songTitle ?? String(localized: "Musique")
        case .battery:
            return String(localized: "Batterie")
        case .clock:
            return String(localized: "Horloge")
        case .customText:
            return String(localized: "Message")
        }
    }

    private func subtitle(for state: IslandAttributes.ContentState) -> String {
        switch state.module {
        case .timer:
            return String(localized: "En cours…")
        case .music:
            return state.songArtist ?? String(localized: "Artiste inconnu")
        case .battery:
            return state.batteryCharging == true
                ? String(localized: "En charge")
                : String(localized: "Sur batterie")
        case .clock:
            return String(localized: "Heure locale")
        case .customText:
            return String(localized: "Texte personnalisé")
        }
    }
}

// MARK: - Écran verrouillé (aussi utilisée sur iPhone sans Dynamic Island)

struct LockScreenIslandView: View {
    let context: ActivityViewContext<IslandAttributes>

    var body: some View {
        HStack(spacing: 12) {
            ArtworkView(state: context.state)
                .frame(width: 42, height: 42)
                .clipShape(RoundedRectangle(cornerRadius: 9))

            VStack(alignment: .leading, spacing: 2) {
                Text(headerTitle)
                    .font(.subheadline.weight(.semibold))
                    .lineLimit(1)
                Text(headerSubtitle)
                    .font(.caption)
                    .foregroundStyle(.secondary)
                    .lineLimit(1)
            }

            Spacer()

            TrailingValueView(state: context.state)
        }
        .padding(14)
        .activityBackgroundTint(Color(glassHex: context.state.accentHex).opacity(0.14))
        .activitySystemActionForegroundColor(Color.primary)
    }

    private var headerTitle: String {
        let state = context.state
        switch state.module {
        case .timer:
            return state.timerLabel ?? String(localized: "Minuteur")
        case .music:
            return state.songTitle ?? String(localized: "Musique")
        case .battery:
            return String(localized: "Batterie")
        case .customText:
            return state.customText ?? ""
        }
    }

    private var headerSubtitle: String {
        let state = context.state
        switch state.module {
        case .music:
            return state.songArtist ?? String(localized: "Artiste inconnu")
        default:
            return state.module.displayName
        }
    }
}

// MARK: - Vues réutilisables

struct ArtworkView: View {
    let state: IslandAttributes.ContentState

    var body: some View {
        if state.module == .music, let data = state.artworkData, let image = UIImage(data: data) {
            Image(uiImage: image)
                .resizable()
                .scaledToFill()
        } else {
            ZStack {
                RoundedRectangle(cornerRadius: 10)
                    .fill(
                        LinearGradient(
                            colors: [accent, accent.opacity(0.55)],
                            startPoint: .topLeading,
                            endPoint: .bottomTrailing
                        )
                    )
                Image(systemName: state.module.symbolName)
                    .font(.system(size: 18, weight: .semibold))
                    .foregroundStyle(.white)
            }
        }
    }

    private var accent: Color {
        Color(glassHex: state.accentHex)
    }
}

/// Valeur d'appoint à droite (décompte, pourcentage, égaliseur…).
struct TrailingValueView: View {
    let state: IslandAttributes.ContentState

    var body: some View {
        switch state.module {
        case .timer:
            if let end = state.timerEnd {
                Text(end, style: .timer)
                    .font(.title3.monospacedDigit().weight(.semibold))
                    .foregroundStyle(accent)
                    .frame(minWidth: 46, alignment: .trailing)
            } else {
                EmptyView()
            }
        case .battery:
            if let level = state.batteryLevel {
                HStack(spacing: 4) {
                    Image(systemName: state.batteryCharging == true ? "bolt.fill" : "battery.75percent")
                        .foregroundStyle(accent)
                    Text("\(level) %")
                        .font(.title3.monospacedDigit().weight(.semibold))
                }
            } else {
                EmptyView()
            }
        case .clock:
            Text(Date(), style: .time)
                .font(.title3.monospacedDigit().weight(.semibold))
                .foregroundStyle(accent)
        default:
            Image(systemName: state.module.symbolName)
                .font(.title3)
                .foregroundStyle(accent)
        }
    }

    private var accent: Color {
        Color(glassHex: state.accentHex)
    }
}

struct CompactTrailingView: View {
    let state: IslandAttributes.ContentState

    var body: some View {
        switch state.module {
        case .timer:
            if let end = state.timerEnd {
                Text(end, style: .timer)
                    .font(.caption2.monospacedDigit().weight(.semibold))
                    .frame(maxWidth: 44)
            } else {
                Image(systemName: "timer")
            }
        case .battery:
            if let level = state.batteryLevel {
                Text("\(level)%")
                    .font(.caption2.monospacedDigit().weight(.semibold))
            } else {
                Image(systemName: "battery.75percent")
            }
        case .clock:
            Text(Date(), style: .time)
                .font(.caption2.monospacedDigit().weight(.semibold))
        case .music:
            Image(systemName: "waveform")
        case .customText:
            Image(systemName: "text.bubble")
        }
    }
}

/// Boutons d'action de l'UI étendue : arrêt natif (iOS 17+) et ouverture de l'app.
struct ExpandedControls: View {
    let context: ActivityViewContext<IslandAttributes>

    var body: some View {
        HStack(spacing: 12) {
            if #available(iOS 17.0, *) {
                Button(intent: StopIslandActivityIntent(activityID: context.activityID)) {
                    Label(String(localized: "Arrêter"), systemImage: "stop.fill")
                        .font(.footnote.weight(.semibold))
                }
                .tint(.red)
                .buttonStyle(.bordered)
                .background(.ultraThinMaterial, in: Capsule())
            } else {
                Link(destination: URL(string: "andronic://stop")!) {
                    Label(String(localized: "Arrêter"), systemImage: "stop.fill")
                        .font(.footnote.weight(.semibold))
                }
                .tint(.red)
                .buttonStyle(.bordered)
                .background(.ultraThinMaterial, in: Capsule())
            }

            Link(destination: URL(string: "andronic://module/\(context.state.module.rawValue)")!) {
                Label(String(localized: "Ouvrir"), systemImage: "arrow.up.forward.app")
                    .font(.footnote.weight(.semibold))
            }
            .buttonStyle(.bordered)
            .background(.ultraThinMaterial, in: Capsule())

            Spacer(minLength: 0)
        }
    }
}
