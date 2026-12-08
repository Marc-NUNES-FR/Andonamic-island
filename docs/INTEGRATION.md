# Intégrer Andronomic Island dans votre app

Ce guide explique comment afficher du contenu dans la pilule Dynamic Island
d'Andronomic Island depuis **votre** application, en Kotlin (ou Java).
L'API est un simple broadcast Android : aucune dépendance réseau, aucun SDK
lourd.

---

## 1. Prérequis

1. Andronomic Island est installée sur l'appareil et l'overlay est **activé**
   (le service doit tourner).
2. Le module **Notifications** est activé dans les réglages d'Andronomic
   Island (c'est lui qui gère le contenu envoyé par l'API).
3. Votre app déclare la permission (niveau `normal`, accordée
   automatiquement à l'installation) :

```xml
<uses-permission android:name="fr.marcnunes.andronomicisland.permission.SHOW_ISLAND" />
```

## 2. Option A — la bibliothèque Kotlin `island-api` (recommandé)

Le dépôt contient un module Android Library prêt à l'emploi :
[`island-api`](../island-api). Il expose un objet `IslandApi` avec toutes les
constantes et une méthode `show()` qui gère les extras, la durée et le
package cible.

### Via JitPack

```groovy
// build.gradle.kts du projet
repositories {
    maven { url = uri("https://jitpack.io") }
}

// build.gradle.kts de l'app
dependencies {
    implementation("com.github.Marc-NUNES-FR.Andronomic-island:island-api:<tag-ou-commit>")
}
```

`<tag-ou-commit>` peut être un tag du dépôt ou un hash de commit (JitPack
construit aussi les branches).

### Usage

```kotlin
import fr.marcnunes.andronomicisland.api.IslandApi

if (IslandApi.isIslandInstalled(context)) {
    IslandApi.show(
        context,
        title = "Mathématiques",
        text = "Salle 204 · dans 5 min",
        durationMs = 60_000L   // borné entre 1 s et 60 s
    )
}
```

## 3. Option B — le broadcast brut (sans dépendance)

Si vous ne voulez aucune dépendance, envoyez directement l'intent :

```kotlin
context.sendBroadcast(
    Intent("fr.marcnunes.andronomicisland.action.SHOW_ISLAND").apply {
        setPackage("fr.marcnunes.andronomicisland")
        putExtra("title", "Hello from my app")
        putExtra("text", "Anything you want to show")
        putExtra("pkg", "com.example.myapp")   // optionnel : icône + ouverture au tap
        putExtra("duration_ms", 5_000L)        // optionnel, borné 1 000–60 000 ms
        addFlags(Intent.FLAG_INCLUDE_STOPPED_PACKAGES)
    }
)
```

## 4. Contrat de l'API

| Extra         | Type   | Obligatoire | Rôle                                                      |
| ------------- | ------ | ----------- | --------------------------------------------------------- |
| `title`       | String | oui*        | Titre principal (matière, événement, nom d'app…)          |
| `text`        | String | oui*        | Ligne de détail (salle, temps restant, état…)             |
| `pkg`         | String | non         | Package de votre app : icône affichée + ouverture au tap  |
| `duration_ms` | Long   | non         | Durée d'affichage, bornée entre 1 000 et 60 000 ms (déf. 5 000) |
| `progress`    | Int    | non         | Progression 0–100 affichée en barre dans la pilule ; absent ou négatif = pas de barre |
| `session`     | String | non         | Identifiant de session : les broadcasts suivants avec la même valeur mettent à jour cet îlot en place, sans voler le focus ; les sessions actives se naviguent au swipe gauche/droite et expirent après `duration_ms` sans renouvellement |
| `expanded_title` | String | non      | Titre de la **vue étendue** (si absent, `title` est réutilisé) |
| `expanded_text`  | String | non      | Texte détaillé de la vue étendue, jusqu'à 6 lignes (si absent, `text` est réutilisé) |
| `icon`        | Bitmap | non         | Logo personnalisé de la vue étendue (Bitmap parcelable) ; si absent, l'icône de l'app émettrice est utilisée |
| `actions`     | ArrayList&lt;String&gt; | non | Libellés des boutons de la vue étendue (3 max). Chaque appui envoie un broadcast `ISLAND_ACTION` vers votre app (voir ci-dessous) |
| `elements`    | ArrayList&lt;String&gt; | non | Éléments décoratifs de la vue étendue (6 max), format `forme|couleur|taille` (voir ci-dessous) |

\* au moins un des deux (`title` ou `text`) doit être non vide.

Comportement à connaître :

- L'affichage est **transitoire** : la pilule apparaît puis se replie après
  `duration_ms` (60 s maximum). En dehors des affichages, la pilule reste
  discrète et non tactile.
- **Mise à jour fluide** : ré-émettre un broadcast pendant qu'un affichage
  est en cours met la pilule à jour **en place** (crossfade du texte,
  ressort de largeur, barre de progression animée) au lieu de rejouer
  l'animation d'apparition — idéal pour les activités « vivantes »
  (navigation, téléchargement, chrono…) : émettez à chaque tick avec
  `duration_ms` légèrement supérieur à l'intervalle.
- **Sessions nommées (recommandé pour les activités vivantes)** : passez
  `session = "download-1234"` (n'importe quel identifiant stable). Tant que
  l'app ré-émet avant expiration, l'îlot reste affiché et se met à jour en
  place — sans écraser ce que l'utilisateur regarde. Plusieurs apps peuvent
  avoir des sessions simultanées : l'utilisateur bascule entre elles au
  swipe gauche/droite, et une session sans renouvellement disparaît
  proprement à l'expiration de `duration_ms`.
- `pkg` est fortement recommandé : il fournit l'icône de votre app et permet
  d'ouvrir celle-ci au tap sur la pilule.
- **Vue étendue** : une session qui fournit au moins un des extras
  `expanded_title` / `expanded_text` / `actions` / `elements` est « étendable ».
  Navigation de l'utilisateur :

  - **Swipe vers le bas (⬇️)** sur l'îlot compact → ouvre la vue étendue
  - **Swipe vers le haut (⬆️)** sur la vue étendue → revenir à la pilule
  - Dans la vue étendue, l'îlot elle-même n'est **pas cliquable** : seuls les
    boutons déclarés dans `actions` réagissent au toucher, tout le reste
    n'intercepte pas l'app.
  - L'utilisateur peut aussi activer « Open API islands expanded by default »
    dans l'app : les nouvelles sessions étendables apparaissent alors
    directement en grand.
  - La vue étendue s'adapte à son contenu : hauteur mesurée dynamiquement
    (100–420dp), texte jusqu'à 6 lignes. Si `progress` est fourni (0–100),
    une barre de progression est affichée dans la vue étendue. Le premier
    bouton d'action est rendu « primaire » (rempli avec la couleur d'accent
    si définie), les suivants restent outline.

- **Retour d'action** : quand l'utilisateur touche un bouton déclaré dans
  `actions`, l'Island envoie un broadcast `ISLAND_ACTION` ciblé sur le package
  émetteur, avec les extras `session` (id de session), `action_index` (Int) et
  `action` (String). Avec le module `island-api`, un appel à
  `IslandApi.registerActionListener(context) { index, label -> ... }` suffit ;
  désenregistrez le récepteur retourné dans `onDestroy`.

- **Éléments décoratifs** (`elements`) : chaque entrée suit le format
  `forme|couleur|taille` :

  - `forme` : `square`, `rectangle`, `circle` (ou `round`), `star`
  - `couleur` : hexadécimal `#RRGGBB` ou `#AARRGGBB`
  - `taille` : en dp, un nombre (`16`) pour square/circle/star, ou
    `largeurxhauteur` (`40x12`) pour rectangle

  Exemple : `circle|#4CAF50|14`, `rectangle|#2196F3|40x10`, `star|#FFC107|18`.
  Avec le module `island-api` :
  `IslandApi.ElementSpec(IslandApi.IslandShape.STAR, 0xFFFFC107.toInt(), 18f)`.
  Les dimensions sont bornées à 120 dp et le nombre d'éléments à 6.
- L'Island doit être en cours d'exécution ; si l'app a été forcée à l'arrêt,
  le flag `FLAG_INCLUDE_STOPPED_PACKAGES` (déjà géré par `IslandApi.show()`)
  permet quand même la livraison.

## 5. Position de la pilule — s'adapte à l'appareil

Les curseurs de position (vertical et horizontal) dans les réglages
d'Andronomic Island ont des **bornes proportionnelles à l'écran de
l'appareil** :

- vertical : ±25 % de la hauteur de l'écran (en dp) — on peut donc montrer
  bien plus haut que la caméra ;
- horizontal : ±25 % de la largeur de l'écran (en px) — utile sur tablette
  pour décaler la pilule vers la gauche ou la droite.

Les réglages sont stockés **par appareil** : chacun garde sa position
optimale, rien à configurer deux fois avec les mêmes valeurs.

## 6. Exemple réel

L'app [Papillon](https://github.com/Marc-NUNES-FR/Papillon) intègre cette API
avec un module natif Expo (Kotlin) qui envoie le cours en cours : matière,
salle, temps avant le début/la fin, et devoirs non finis — voir
[`modules/andronomic-island`](https://github.com/Marc-NUNES-FR/Papillon/pull/1)
dans la PR d'intégration.

---

# English version

## Integrate Andronomic Island into your app

1. Declare the permission in your manifest:
   `<uses-permission android:name="fr.marcnunes.andronomicisland.permission.SHOW_ISLAND" />`
2. Either add the Kotlin library through JitPack
   (`com.github.Marc-NUNES-FR.Andronomic-island:island-api:<tag>`) and call
   `IslandApi.show(context, title, text, durationMs)`, or send the raw
   broadcast shown in section 3.
3. Extras: `title`, `text` (at least one required), `pkg` (optional: your
   package name, gives icon + tap-to-open), `duration_ms` (optional, clamped
   1 000–60 000 ms, default 5 000), `progress` (optional Int 0–100, shows a
   progress bar in the pill), `session` (optional String id: re-broadcasts
   with the same id update that island in place without stealing focus;
   live sessions are swipe-cyclable and expire after `duration_ms`).
4. The display is transient (max 60 s); the pill stays idle otherwise.
   Re-broadcasting while a display is live updates the pill **in place**
   (text crossfade + width spring + progress bar) instead of replaying the
   appear animation — perfect for live activities: emit every tick with
   `duration_ms` slightly above the interval. The
   overlay service must be running with the **Notifications** module enabled.
5. Position sliders in the Island settings scale with the device screen
   (±25 % of height in dp vertically, ±25 % of width in px horizontally) and
   are stored per device.
