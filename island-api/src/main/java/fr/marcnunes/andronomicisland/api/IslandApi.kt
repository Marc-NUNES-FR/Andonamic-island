package fr.marcnunes.andronomicisland.api

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap

/**
 * Client Kotlin de l'API Andronomic Island.
 *
 * Permet à n'importe quelle application d'afficher du contenu dans la pilule
 * Dynamic Island d'Andronomic Island via le broadcast `SHOW_ISLAND`, avec
 * vue étendue optionnelle (logo, texte détaillé, actions, éléments décoratifs).
 *
 * Voir docs/INTEGRATION.md pour le guide complet.
 */
object IslandApi {

    const val ISLAND_PACKAGE = "fr.marcnunes.andronomicisland"
    const val ACTION_SHOW = "$ISLAND_PACKAGE.action.SHOW_ISLAND"
    const val PERMISSION_SHOW_ISLAND = "$ISLAND_PACKAGE.permission.SHOW_ISLAND"

    /**
     * Broadcast renvoyé vers l'application émettrice quand l'utilisateur
     * touche un bouton d'action déclaré via [show] (paramètre `actions`).
     * Extras : [EXTRA_ACTION_SESSION], [EXTRA_ACTION_INDEX], [EXTRA_ACTION_LABEL].
     */
    const val ACTION_ISLAND_ACTION = "$ISLAND_PACKAGE.action.ISLAND_ACTION"

    const val EXTRA_TITLE = "title"
    const val EXTRA_TEXT = "text"
    const val EXTRA_PACKAGE = "pkg"
    const val EXTRA_DURATION_MS = "duration_ms"
    const val EXTRA_PROGRESS = "progress"
    const val EXTRA_SESSION = "session"
    const val EXTRA_EXPANDED_TITLE = "expanded_title"
    const val EXTRA_EXPANDED_TEXT = "expanded_text"
    const val EXTRA_ICON = "icon"
    const val EXTRA_ACTIONS = "actions"
    const val EXTRA_ELEMENTS = "elements"

    const val EXTRA_ACTION_SESSION = "session"
    const val EXTRA_ACTION_INDEX = "action_index"
    const val EXTRA_ACTION_LABEL = "action"

    const val DEFAULT_DURATION_MS = 5_000L
    const val MIN_DURATION_MS = 1_000L
    const val MAX_DURATION_MS = 60_000L

    const val MAX_ACTIONS = 3
    const val MAX_ELEMENTS = 6

    /** Forme d'un élément décoratif de la vue étendue. */
    enum class IslandShape { SQUARE, RECTANGLE, CIRCLE, STAR }

    /**
     * Élément décoratif (carré, rectangle, rond, étoile) affiché dans la
     * vue étendue. [sizeDp] définit la taille ; pour un rectangle, fournir
     * [heightDp] différent pour obtenir un rectangle large ou fin.
     */
    data class ElementSpec(
        val shape: IslandShape,
        val color: Int,
        val sizeDp: Float,
        val heightDp: Float = sizeDp
    ) {
        internal fun encode(): String {
            val type = when (shape) {
                IslandShape.SQUARE -> "square"
                IslandShape.RECTANGLE -> "rectangle"
                IslandShape.CIRCLE -> "circle"
                IslandShape.STAR -> "star"
            }
            val hex = String.format("#%08X", color)
            val size = if (shape == IslandShape.RECTANGLE) {
                "${sizeDp}x$heightDp"
            } else {
                sizeDp.toString()
            }
            return "$type|$hex|$size"
        }
    }

    /**
     * Écoute les retours d'action de l'Island pour cette application :
     * enregistre un récepteur sur [ACTION_ISLAND_ACTION] ciblant ce package.
     *
     * @param onAction appelé avec l'index et le libellé du bouton touché.
     * @return le BroadcastReceiver enregistré, à désenregistrer dans onDestroy.
     */
    fun registerActionListener(
        context: Context,
        onAction: (actionIndex: Int, actionLabel: String) -> Unit
    ): android.content.BroadcastReceiver {
        val receiver = object : android.content.BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                if (intent?.action != ACTION_ISLAND_ACTION) return
                val index = intent.getIntExtra(EXTRA_ACTION_INDEX, -1)
                val label = intent.getStringExtra(EXTRA_ACTION_LABEL).orEmpty()
                if (index >= 0) onAction(index, label)
            }
        }
        val filter = android.content.IntentFilter(ACTION_ISLAND_ACTION)
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
            context.registerReceiver(receiver, filter, Context.RECEIVER_EXPORTED)
        } else {
            @Suppress("DEPRECATION")
            context.registerReceiver(receiver, filter)
        }
        return receiver
    }

    /**
     * Affiche un contenu dans la pilule de l'Island.
     *
     * @param title Titre principal (matière, nom de l'app, etc.)
     * @param text Ligne de détail (salle, temps restant, etc.)
     * @param durationMs Durée d'affichage, bornée entre [MIN_DURATION_MS] et [MAX_DURATION_MS].
     * @param progress Progression optionnelle (0–100) affichée sous forme de barre ;
     *   négatif ou absent = pas de barre.
     * @param session Identifiant optionnel de session : les broadcasts suivants
     *   avec la même valeur mettent à jour cet îlot en place au lieu de créer
     *   un nouvel affichage, et les sessions actives sont navigables au swipe.
     * @param expandedTitle Titre de la vue étendue (si absent, [title] est réutilisé).
     * @param expandedText Texte détaillé de la vue étendue (jusqu'à 3 lignes ;
     *   si absent, [text] est réutilisé).
     * @param icon Logo personnalisé affiché dans la vue étendue ; si absent,
     *   l'icône de l'application émettrice est utilisée.
     * @param actions Libellés des boutons d'action de la vue étendue (max [MAX_ACTIONS]).
     *   Chaque appui renvoie un broadcast [ACTION_ISLAND_ACTION] vers cette
     *   application — écouter avec [registerActionListener].
     * @param elements Éléments décoratifs (carrés, rectangles, ronds, étoiles)
     *   affichés dans la vue étendue (max [MAX_ELEMENTS]).
     * @return true si le broadcast a bien été envoyé.
     */
    fun show(
        context: Context,
        title: String,
        text: String,
        durationMs: Long = DEFAULT_DURATION_MS,
        progress: Int = -1,
        session: String? = null,
        expandedTitle: String? = null,
        expandedText: String? = null,
        icon: Bitmap? = null,
        actions: List<String> = emptyList(),
        elements: List<ElementSpec> = emptyList()
    ): Boolean {
        val trimmedTitle = title.trim()
        val trimmedText = text.trim()
        if (trimmedTitle.isEmpty() && trimmedText.isEmpty()) return false
        val trimmedSession = session?.trim()?.takeIf { it.isNotEmpty() }
        val trimmedActions = actions.map { it.trim() }.filter { it.isNotEmpty() }
            .take(MAX_ACTIONS)
        val trimmedElements = elements.take(MAX_ELEMENTS)

        val intent = Intent(ACTION_SHOW).apply {
            setPackage(ISLAND_PACKAGE)
            putExtra(EXTRA_TITLE, trimmedTitle)
            putExtra(EXTRA_TEXT, trimmedText)
            putExtra(EXTRA_PACKAGE, context.packageName)
            putExtra(EXTRA_DURATION_MS, durationMs.coerceIn(MIN_DURATION_MS, MAX_DURATION_MS))
            if (progress in 0..100) putExtra(EXTRA_PROGRESS, progress)
            if (trimmedSession != null) putExtra(EXTRA_SESSION, trimmedSession)
            expandedTitle?.trim()?.takeIf { it.isNotEmpty() }?.let {
                putExtra(EXTRA_EXPANDED_TITLE, it)
            }
            expandedText?.trim()?.takeIf { it.isNotEmpty() }?.let {
                putExtra(EXTRA_EXPANDED_TEXT, it)
            }
            if (icon != null) putExtra(EXTRA_ICON, icon)
            if (trimmedActions.isNotEmpty()) {
                putStringArrayListExtra(EXTRA_ACTIONS, ArrayList(trimmedActions))
            }
            if (trimmedElements.isNotEmpty()) {
                putStringArrayListExtra(
                    EXTRA_ELEMENTS,
                    ArrayList(trimmedElements.map { it.encode() })
                )
            }
            addFlags(Intent.FLAG_INCLUDE_STOPPED_PACKAGES)
        }

        return runCatching { context.sendBroadcast(intent) }.isSuccess
    }

    /** Indique si Andronomic Island est installée sur l'appareil. */
    fun isIslandInstalled(context: Context): Boolean = runCatching {
        context.packageManager.getPackageInfo(ISLAND_PACKAGE, 0)
        true
    }.getOrDefault(false)
}
