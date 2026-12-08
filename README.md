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

## 🔌 Developer API

> 📘 **Full integration guide: [docs/INTEGRATION.md](docs/INTEGRATION.md)**
> (Kotlin library `island-api` via JitPack, raw broadcast, extras table,
> per-device positioning).

Any app can push content into the island with a broadcast. In your own app,
declare the permission in your manifest:

```xml
<uses-permission android:name="fr.marcnunes.andronomicisland.permission.SHOW_ISLAND" />
```

Then send the intent:

```kotlin
context.sendBroadcast(
    Intent("fr.marcnunes.andronomicisland.action.SHOW_ISLAND").apply {
        setPackage("fr.marcnunes.andronomicisland")
        putExtra("title", "Hello from my app")
        putExtra("text", "Anything you want to show")
        putExtra("pkg", "com.example.myapp")  // optional: icon + opened on tap
        putExtra("duration_ms", 5_000L)        // optional, clamped 1000–60000
    }
)
```

The overlay service must be running, and the **Notifications** module
enabled in Andronomic Island settings.

## 📱 Build

```bash
./gradlew assembleDebug    # app/build/outputs/apk/debug/app-debug.apk
./gradlew assembleRelease  # unsigned release APK
```

## ⚠️ Play Protect blocks the install?

The APK is distributed outside the Play Store and requests sensitive
permissions (notification access, overlay), so Play Protect may show
**"App blocked to protect your device"**. This is a false positive, not a virus.
To install anyway: Play Store → profile picture → **Play Protect** →
gear icon ⚙️ → turn off **Scan apps with Play Protect**, install the APK,
then turn the scan back on. You can also open Play Protect's blocked-apps
list and pick **Install anyway**.

💡 Prefer the **AndronomicIsland-release-apk** CI artifact (signed release
APK) over the debug APK — Play Protect flags it far less. With the CI's
ephemeral key, uninstall the previous version before installing a new build.
For a stable signature, set the `SIGNING_KEYSTORE_BASE64`,
`SIGNING_KEYSTORE_PASSWORD`, `SIGNING_KEY_ALIAS` and `SIGNING_KEY_PASSWORD`
repository secrets.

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
- **API développeurs** — vos propres apps peuvent afficher du contenu dans
  l'île via un broadcast (voir la section API dans la partie anglaise).
- **Économe en batterie** — aucun module actif = pilule réduite ou masquée,
  rien n'est dessiné.
- **Barre de statut préservée** — la pilule au repos est
  `FLAG_NOT_TOUCHABLE` : la barre de statut n'est jamais bloquée. Glissez la
  pilule quand elle est déployée pour la déplacer.

```bash
./gradlew assembleDebug    # APK debug
./gradlew assembleRelease  # APK release (non signé)
```

🔌 **API développeurs** — depuis votre app, envoyez un broadcast
`fr.marcnunes.andronomicisland.action.SHOW_ISLAND` (extras : `title`,
`text`, `pkg` optionnel, `duration_ms` optionnel) après avoir déclaré
`<uses-permission android:name="fr.marcnunes.andronomicisland.permission.SHOW_ISLAND" />`.
L'île affiche alors titre + texte, avec l'icône de votre app et son ouverture
au tap.
📘 **Guide complet d'intégration (Kotlin) : [docs/INTEGRATION.md](docs/INTEGRATION.md)**
— bibliothèque `island-api` via JitPack, broadcast brut, extras, position
adaptée à l'appareil.

⚠️ **Play Protect bloque l'installation ?** L'APK est installé hors Play Store
et demande des autorisations sensibles (accès aux notifications, superposition) :
Play Protect peut afficher **« Appli bloquée pour protéger votre appareil »**.
C'est un faux positif. Pour installer quand même : Play Store → photo de
profil → **Play Protect** → engrenage ⚙️ → désactivez **Analyser les applis
avec Play Protect**, installez l'APK, puis réactivez l'analyse. Vous pouvez
aussi ouvrir la liste des applis bloquées de Play Protect et choisir
**Installer quand même**.

💡 Préférez l'artefact CI **AndronomicIsland-release-apk** (APK release signé)
a l'APK debug : Play Protect le signale beaucoup moins. Avec la clé de
signature éphémère de la CI, désinstallez l'ancienne version avant
d'installer une nouvelle build. Pour une signature stable, configurez les
secrets du dépôt `SIGNING_KEYSTORE_BASE64`, `SIGNING_KEYSTORE_PASSWORD`,
`SIGNING_KEY_ALIAS` et `SIGNING_KEY_PASSWORD`.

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
- **API para desarrolladores**: otras apps pueden mostrar contenido en la
  píldora enviando el broadcast
  `fr.marcnunes.andronomicisland.action.SHOW_ISLAND` (extras: `title`, `text`,
  `pkg` opcional, `duration_ms` opcional) con el permiso
  `fr.marcnunes.andronomicisland.permission.SHOW_ISLAND`.
- **Batería**: animación + porcentaje al conectar el cargador.
- **Ajustes**: posición, tamaño, módulos, modo oscuro automático y onboarding
  de permisos.

```bash
./gradlew assembleDebug    # APK debug
./gradlew assembleRelease  # APK release (sin firmar)
```

⚠️ **¿Play Protect bloquea la instalación?** El APK se instala fuera de Play
Store y pide permisos sensibles (acceso a notificaciones, overlay): Play
Protect puede mostrar **«App bloqueada para proteger tu dispositivo»**. Es un
falso positivo. Para instalarla igualmente: Play Store → foto de perfil →
**Play Protect** → engranaje ⚙️ → desactiva **Analizar apps con Play
Protect**, instala el APK y vuelve a activar el análisis. Usa preferiblemente
el artefacto CI **AndronomicIsland-release-apk** (APK release firmado): Play
Protect lo marca mucho menos que el APK debug.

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
- **Entwickler-API**: andere Apps können Inhalte über den Broadcast
  `fr.marcnunes.andronomicisland.action.SHOW_ISLAND` (Extras: `title`, `text`,
  optional `pkg`, `duration_ms`) mit dem
  `fr.marcnunes.andronomicisland.permission.SHOW_ISLAND` anzeigen.
- **Akku**: Animation + Prozent beim Anschließen des Ladegeräts.
- **Einstellungen**: Position, Größe, Module, automatischer Dunkelmodus und
  Permission-Onboarding.

```bash
./gradlew assembleDebug    # Debug-APK
./gradlew assembleRelease  # Release-APK (uns signiert)
```

⚠️ **Play Protect blockiert die Installation?** Die APK wird außerhalb des
Play Stores installiert und verlangt sensible Berechtigungen
(Benachrichtigungszugriff, Overlay): Play Protect zeigt dann evtl.
**„App zum Schutz deines Geräts blockiert"**. Das ist ein Fehlalarm. Um sie
trotzdem zu installieren: Play Store → Profilbild → **Play Protect** →
Zahnrad ⚙️ → **Apps mit Play Protect scannen** ausschalten, APK installieren,
Scan wieder einschalten. Nutze bevorzugt das CI-Artefakt
**AndronomicIsland-release-apk** (signierte Release-APK): Play Protect meldet
seltener als bei der Debug-APK.

---

## 📄 License

See [LICENSE](LICENSE).
