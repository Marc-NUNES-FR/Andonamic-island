# 🏝️ Andronomic Island

**Bring the iPhone Dynamic Island to any Android phone.**

A floating black pill rendered around your camera punch hole that expands,
bounces and reacts to what your phone is doing — notifications, music, timers
and charging — powered by a native `TYPE_APPLICATION_OVERLAY` foreground
service with spring animations.

| | |
|---|---|
| Language | Kotlin (XML views, no Compose) |
| Min SDK | 26 (Android 8.0) |
| Target SDK | 34 (Android 14) |
| CI | GitHub Actions builds a debug APK on every push |

---

## 🍎 Version Apple (iOS) — `apple/`

**Andronomic Island** existe aussi en application iOS native **Swift + SwiftUI**
(target iOS 16.2+, pensée iOS 17+), dans le dossier [`apple/`](apple/).

Sur iOS, une app tierce **ne peut pas dessiner par-dessus l'écran** : le portage
utilise donc la voie légitime d'Apple, les **Live Activities natives**
(`ActivityKit`) qui s'affichent dans la **vraie Dynamic Island** (iPhone 14 Pro
et plus) et sur l'écran verrouillé.

| Module Android | Équivalent iOS |
|---|---|
| Minuteur | Live Activity `Text(timerInterval:)` auto-actualisée (0 budget de mise à jour) |
| Lecture en cours | Titre, artiste et pochette via `MPMediaPickerController` (bibliothèque locale) |
| Batterie | Niveau temps réel via les notifications système |
| Horloge | `Text(.time)` auto-actualisée |
| Notifications des autres apps | ❌ Impossible sur iOS — remplacé par un module « Texte personnalisé » |

Bonus iOS : sélecteur de thème (6 couleurs, accent « Verre » par défaut), UI
étendue avec boutons d'action (arrêt natif iOS 17+ via `LiveActivityIntent`,
look « verre liquide » `ultraThinMaterial`), liens profonds `andronic://`.

**Build :** ouvrez `apple/AndronomicIsland.xcodeproj` (Xcode 15.2+), schéma
*AndronomicIsland*. Le workflow **Build iOS (Andronomic Island)** publie un
`.app` simulateur et une `.ipa` non signée à chaque push sur `apple/**`.

**Limites vs Android :** pas d'overlay système, pas de lecture des notifications
des autres apps, pas de redémarrage automatique au boot — imposés par le
sandbox iOS.

---

## ✨ Features

- **Overlay service** — foreground service (`specialUse` type, Android 12+/14
  safe) drawing a pill over every app, with bouncy **spring animations**.
- **Notifications** — `NotificationListenerService` mirrors incoming
  notifications: the pill expands and shows icon + title; tap it to open the
  app.
- **Now playing** — `MediaSessionManager` shows track title, artist, album art
  and an animated sound-wave.
- **Timer** — built-in countdown (min/seconds picker, pause/resume) displayed
  live in the pill, with vibration when it ends.
- **Battery** — animated pill + percentage when you plug the charger.
- **Settings** — vertical position, pill size, per-module toggles,
  "always visible" compact pill, automatic dark mode, onboarding screen for
  permissions (overlay + notification access).
- **Battery friendly** — when no module is active the pill shrinks to the
  idle state (or hides completely) and nothing is drawn.
- **Status-bar friendly** — the idle pill is `FLAG_NOT_TOUCHABLE`, so the
  status bar and notifications shade are never blocked. Drag the pill while
  it is expanded to reposition it.

## 🔐 Permissions

| Permission | Why | How |
|---|---|---|
| `SYSTEM_ALERT_WINDOW` | Draw the overlay | In-app button → system settings |
| Notification access | Read incoming notifications | In-app button → system settings |
| `POST_NOTIFICATIONS` (Android 13+) | Foreground service notification | Runtime dialog |

## 📱 Build

```bash
./gradlew assembleDebug    # app/build/outputs/apk/debug/app-debug.apk
./gradlew assembleRelease  # unsigned release APK
```

## 🤖 CI

`.github/workflows/android.yml` builds a **debug APK on every push / PR**
and uploads it as a workflow artifact.

---

# 🇫🇷 Andronomic Island (Français)

**Apportez la Dynamic Island d'iPhone sur n'importe quel téléphone Android.**

Une pilule noire flottante dessinée autour du trou de la caméra, qui s'étire,
rebondit et réagit à ce qui se passe sur le téléphone — notifications, musique,
minuteur, charge — via un service au premier plan
(`TYPE_APPLICATION_OVERLAY`) et des animations à ressort.

- **Service d'overlay** — service au premier plan (type `specialUse`,
  compatible Android 12+/14) qui dessine la pilule au-dessus de toutes les
  applications avec des animations rebondissantes.
- **Notifications** — `NotificationListenerService` : la pilule s'agrandit et
  affiche icône + titre ; un appui ouvre l'application.
- **Lecture en cours** — `MediaSessionManager` affiche titre, artiste,
  pochette et une animation d'ondes.
- **Minuteur** — compte à rebours intégré (pickers minutes/secondes,
  pause/reprise) affiché en direct, vibration à la fin.
- **Batterie** — animation + pourcentage au branchement du chargeur.
- **Paramètres** — position verticale, taille, modules activables un par un,
  pilule compacte permanente, mode sombre automatique, onboarding des
  permissions (superposition + accès notifications).
- **Économe en batterie** — aucun module actif = pilule réduite ou masquée,
  rien n'est dessiné.
- **Barre de statut préservée** — la pilule au repos est
  `FLAG_NOT_TOUCHABLE` : la barre de statut n'est jamais bloquée. Glissez la
  pilule quand elle est déployée pour la déplacer.

```bash
./gradlew assembleDebug    # APK debug
./gradlew assembleRelease  # APK release (non signé)
```

---

# 🇪🇸 Andronomic Island (Español)

**Trae la Dynamic Island del iPhone a cualquier teléfono Android.**

Una píldora negra flotante dibujada alrededor de la cámara, que se estira,
rebota y reacciona a lo que hace el teléfono: notificaciones, música,
temporizador y carga, mediante un servicio en primer plano
(`TYPE_APPLICATION_OVERLAY`) con animaciones de muelle.

- **Servicio de overlay** con animaciones rebote.
- **Notificaciones**: icono + título, toque para abrir la app.
- **Reproduciendo**: título, artista, portada y ondas animadas.
- **Temporizador** con cuenta atrás y vibración.
- **Batería**: animación + porcentaje al conectar el cargador.
- **Ajustes**: posición, tamaño, módulos, modo oscuro automático y onboarding
  de permisos.

```bash
./gradlew assembleDebug    # APK debug
./gradlew assembleRelease  # APK release (sin firmar)
```

---

# 🇩🇪 Andronomic Island (Deutsch)

**Bringe die Dynamic Island des iPhone auf jedes Android-Smartphone.**

Eine schwebende schwarze Pille um die Kamera-Lochung, die sich dehnt,
springt und auf Benachrichtigungen, Musik, Timer und Ladevorgänge reagiert —
mit einem Vordergrunddienst (`TYPE_APPLICATION_OVERLAY`) und
Feder-Animationen.

- **Overlay-Dienst** mit Spring-Animationen.
- **Benachrichtigungen**: Symbol + Titel, Tipp öffnet die App.
- **Aktuelle Wiedergabe**: Titel, Interpret, Cover und Wellen-Animation.
- **Timer** mit Countdown und Vibration.
- **Akku**: Animation + Prozent beim Anschließen des Ladegeräts.
- **Einstellungen**: Position, Größe, Module, automatischer Dunkelmodus und
  Permission-Onboarding.

```bash
./gradlew assembleDebug    # Debug-APK
./gradlew assembleRelease  # Release-APK (uns signiert)
```

---

## 📄 License

See [LICENSE](LICENSE).
