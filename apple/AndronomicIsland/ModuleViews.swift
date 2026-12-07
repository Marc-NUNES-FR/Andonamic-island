import Combine
import MediaPlayer
import SwiftUI
import UIKit

// MARK: - Minuteur

struct TimerModuleView: View {
    @EnvironmentObject private var themeStore: ThemeStore
    @Environment(\.dismiss) private var dismiss

    @State private var minutes: Double = 5
    @State private var label = ""

    private let presets: [Double] = [1, 5, 10, 25, 45, 60]

    var body: some View {
        Form {
            Section {
                Slider(value: $minutes, in: 1...180, step: 1) {
                    Text("Durée")
                } minimumValueLabel: {
                    Text("1 min")
                } maximumValueLabel: {
                    Text("180 min")
                }
                HStack {
                    Text("Durée")
                    Spacer()
                    Text(durationText)
                        .foregroundStyle(.secondary)
                        .monospacedDigit()
                }
                ScrollView(.horizontal, showsIndicators: false) {
                    HStack(spacing: 8) {
                        ForEach(presets, id: \.self) { preset in
                            Button {
                                minutes = preset
                            } label: {
                                Text("\(Int(preset)) min")
                                    .font(.callout.weight(.medium))
                                    .padding(.horizontal, 12)
                                    .padding(.vertical, 6)
                                    .background(
                                        minutes == preset ? themeStore.accent.opacity(0.2) : Color(.tertiarySystemFill),
                                        in: Capsule()
                                    )
                            }
                            .buttonStyle(.plain)
                        }
                    }
                }
            } header: {
                Text("Compte à rebours")
            } footer: {
                Text("Le décompte s'affiche avec Text(timerInterval:) : il s'actualise tout seul dans l'île, sans consommer de budget de mise à jour.")
            }

            Section("Étiquette (optionnelle)") {
                TextField("Ex. : Pâtes au four 🍝", text: $label)
            }

            Section {
                Button {
                    start()
                } label: {
                    Text("Lancer dans l'île")
                        .frame(maxWidth: .infinity)
                        .font(.headline)
                }
            }
        }
    }

    private var durationText: String {
        let total = Int(minutes)
        if total >= 60 {
            let h = total / 60
            let m = total % 60
            return m == 0 ? "\(h) h" : String(format: "%d h %02d", h, m)
        }
        return "\(total) min"
    }

    private func start() {
        let endDate = Date().addingTimeInterval(minutes * 60)
        var state = IslandAttributes.ContentState.base(module: .timer, accentHex: themeStore.accentHex)
        state.timerEnd = endDate
        state.timerLabel = label.isEmpty ? nil : label
        Task {
            await LiveActivityManager.shared.startActivity(named: IslandModule.timer.rawValue, state: state)
            dismiss()
        }
    }
}

// MARK: - Musique

struct MusicModuleView: View {
    @EnvironmentObject private var themeStore: ThemeStore
    @Environment(\.dismiss) private var dismiss

    @State private var songTitle = ""
    @State private var songArtist = ""
    @State private var artworkData: Data?
    @State private var showingPicker = false

    var body: some View {
        Form {
            Section {
                HStack(spacing: 14) {
                    artworkPreview
                    VStack(alignment: .leading, spacing: 4) {
                        Text(songTitle.isEmpty ? "Titre inconnu" : songTitle)
                            .font(.headline)
                            .lineLimit(1)
                        Text(songArtist.isEmpty ? "Artiste inconnu" : songArtist)
                            .font(.subheadline)
                            .foregroundStyle(.secondary)
                            .lineLimit(1)
                    }
                    Spacer()
                }
                .padding(.vertical, 4)

                Button {
                    showingPicker = true
                } label: {
                    Label("Choisir dans la bibliothèque", systemImage: "music.note.list")
                }
            } header: {
                Text("Métadonnées")
            } footer: {
                Text("La sélection remplit automatiquement le titre, l'artiste et la pochette. Vous pouvez aussi tout saisir à la main.")
            }

            Section("Saisie manuelle") {
                TextField("Titre", text: $songTitle)
                TextField("Artiste", text: $songArtist)
            }

            Section {
                Button {
                    start()
                } label: {
                    Text("Afficher dans l'île")
                        .frame(maxWidth: .infinity)
                        .font(.headline)
                }
            }
        }
        .sheet(isPresented: $showingPicker) {
            MediaPickerView { item in
                apply(mediaItem: item)
            }
        }
    }

    @ViewBuilder
    private var artworkPreview: some View {
        if let data = artworkData, let image = UIImage(data: data) {
            Image(uiImage: image)
                .resizable()
                .scaledToFill()
                .frame(width: 56, height: 56)
                .clipShape(RoundedRectangle(cornerRadius: 10))
        } else {
            RoundedRectangle(cornerRadius: 10)
                .fill(
                    LinearGradient(
                        colors: [themeStore.accent, themeStore.accent.opacity(0.5)],
                        startPoint: .topLeading,
                        endPoint: .bottomTrailing
                    )
                )
                .frame(width: 56, height: 56)
                .overlay {
                    Image(systemName: "music.note")
                        .font(.title2)
                        .foregroundStyle(.white)
                }
        }
    }

    private func apply(mediaItem: MPMediaItem) {
        songTitle = mediaItem.title ?? ""
        songArtist = mediaItem.artist ?? ""
        if let artwork = mediaItem.artwork,
           let image = artwork.image(at: CGSize(width: 300, height: 300)) {
            artworkData = Self.downscaledImageData(from: image)
        }
    }

    private func start() {
        var state = IslandAttributes.ContentState.base(module: .music, accentHex: themeStore.accentHex)
        state.songTitle = songTitle.isEmpty ? String(localized: "Musique") : songTitle
        state.songArtist = songArtist.isEmpty ? nil : songArtist
        state.artworkData = artworkData
        Task {
            await LiveActivityManager.shared.startActivity(named: IslandModule.music.rawValue, state: state)
            dismiss()
        }
    }

    static func downscaledImageData(from image: UIImage, maxSide: CGFloat = 128) -> Data? {
        let longest = max(image.size.width, image.size.height)
        let scale = longest > 0 ? min(1, maxSide / longest) : 1
        let newSize = CGSize(width: image.size.width * scale, height: image.size.height * scale)
        let renderer = UIGraphicsImageRenderer(size: newSize)
        let resized = renderer.image { _ in
            image.draw(in: CGRect(origin: .zero, size: newSize))
        }
        return resized.jpegData(compressionQuality: 0.8)
    }
}

/// MPMediaPickerController : sélection hors-processus, aucune requête réseau.
struct MediaPickerView: UIViewControllerRepresentable {
    var onPick: (MPMediaItem) -> Void
    @Environment(\.dismiss) private var dismiss

    func makeUIViewController(context: Context) -> MPMediaPickerController {
        let picker = MPMediaPickerController(mediaTypes: .music)
        picker.delegate = context.coordinator
        picker.allowsPickingMultipleItems = false
        picker.showsCloudItems = false
        return picker
    }

    func updateUIViewController(_ uiViewController: MPMediaPickerController, context: Context) {}

    func makeCoordinator() -> Coordinator {
        Coordinator(self)
    }

    final class Coordinator: NSObject, MPMediaPickerControllerDelegate {
        let parent: MediaPickerView

        init(_ parent: MediaPickerView) {
            self.parent = parent
        }

        func mediaPicker(_ mediaPicker: MPMediaPickerController, didPickMediaItems mediaItemCollection: MPMediaItemCollection) {
            if let item = mediaItemCollection.items.first {
                parent.onPick(item)
            }
            parent.dismiss()
        }

        func mediaPickerDidCancel(_ mediaPicker: MPMediaPickerController) {
            parent.dismiss()
        }
    }
}

// MARK: - Batterie

struct BatteryModuleView: View {
    @EnvironmentObject private var themeStore: ThemeStore
    @Environment(\.dismiss) private var dismiss

    @State private var level: Int = 0
    @State private var isCharging = false

    var body: some View {
        Form {
            Section {
                VStack(spacing: 12) {
                    Text(batteryText)
                        .font(.system(size: 44, weight: .bold, design: .rounded))
                        .monospacedDigit()
                        .foregroundStyle(themeStore.accent)
                    ProgressView(value: Double(max(0, level)), total: 100)
                        .tint(themeStore.accent)
                }
                .frame(maxWidth: .infinity)
                .padding(.vertical, 8)
            } header: {
                Text("Niveau actuel")
            } footer: {
                Text("L'app surveille les notifications batterie et met à jour l'île en arrière-plan tant que l'activité est active.")
            }

            Section {
                Button {
                    start()
                } label: {
                    Text("Afficher dans l'île")
                        .frame(maxWidth: .infinity)
                        .font(.headline)
                }
            }
        }
        .onAppear(perform: refresh)
        .onReceive(NotificationCenter.default.publisher(for: UIDevice.batteryLevelDidChangeNotification)) { _ in
            refresh()
        }
        .onReceive(NotificationCenter.default.publisher(for: UIDevice.batteryStateDidChangeNotification)) { _ in
            refresh()
        }
    }

    private var batteryText: String {
        level < 0 ? "-- %" : "\(level) %"
    }

    private func refresh() {
        UIDevice.current.isBatteryMonitoringEnabled = true
        let device = UIDevice.current
        level = device.batteryLevel < 0 ? -1 : Int(round(device.batteryLevel * 100))
        isCharging = device.batteryState == .charging || device.batteryState == .full
    }

    private func start() {
        refresh()
        var state = IslandAttributes.ContentState.base(module: .battery, accentHex: themeStore.accentHex)
        state.batteryLevel = max(0, level)
        state.batteryCharging = isCharging
        Task {
            let manager = LiveActivityManager.shared
            await manager.startActivity(named: IslandModule.battery.rawValue, state: state)
            manager.startBatteryMonitoring()
            dismiss()
        }
    }
}

// MARK: - Texte personnalisé

struct CustomTextModuleView: View {
    @EnvironmentObject private var themeStore: ThemeStore
    @Environment(\.dismiss) private var dismiss

    @State private var text = ""
    @FocusState private var fieldFocused: Bool

    var body: some View {
        Form {
            Section {
                TextField("Votre texte…", text: $text, axis: .vertical)
                    .lineLimit(2...4)
                    .focused($fieldFocused)
            } header: {
                Text("Texte à afficher")
            } footer: {
                Text("Astuce : relancez ce module à tout moment pour remplacer le texte affiché dans l'île.")
            }

            Section {
                Button {
                    start()
                } label: {
                    Text("Afficher dans l'île")
                        .frame(maxWidth: .infinity)
                        .font(.headline)
                }
                .disabled(text.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty)
            }
        }
        .onAppear { fieldFocused = true }
    }

    private func start() {
        var state = IslandAttributes.ContentState.base(module: .customText, accentHex: themeStore.accentHex)
        state.customText = text.trimmingCharacters(in: .whitespacesAndNewlines)
        Task {
            await LiveActivityManager.shared.startActivity(named: IslandModule.customText.rawValue, state: state)
            dismiss()
        }
    }
}

// MARK: - Horloge

struct ClockModuleView: View {
    @EnvironmentObject private var themeStore: ThemeStore
    @Environment(\.dismiss) private var dismiss

    var body: some View {
        Form {
            Section {
                VStack(spacing: 8) {
                    Text(Date(), style: .time)
                        .font(.system(size: 44, weight: .bold, design: .rounded))
                        .monospacedDigit()
                        .foregroundStyle(themeStore.accent)
                    Text(Date(), style: .date)
                        .font(.subheadline)
                        .foregroundStyle(.secondary)
                }
                .frame(maxWidth: .infinity)
                .padding(.vertical, 8)
            } header: {
                Text("Aperçu")
            } footer: {
                Text("L'horloge s'actualise toute seule dans l'île, sans consommer de budget de mise à jour.")
            }

            Section {
                Button {
                    start()
                } label: {
                    Text("Afficher dans l'île")
                        .frame(maxWidth: .infinity)
                        .font(.headline)
                }
            }
        }
    }

    private func start() {
        let state = IslandAttributes.ContentState.base(module: .clock, accentHex: themeStore.accentHex)
        Task {
            await LiveActivityManager.shared.startActivity(named: IslandModule.clock.rawValue, state: state)
            dismiss()
        }
    }
}
