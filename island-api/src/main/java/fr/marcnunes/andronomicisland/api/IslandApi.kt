package fr.marcnunes.andronomicisland.api

import android.content.Context
import android.content.Intent

/**
 * Client Kotlin de l'API Andronomic Island.
 *
 * Permet à n'importe quelle application d'afficher du contenu dans la pilule
 * Dynamic Island d'Andronomic Island via le broadcast `SHOW_ISLAND`.
 *
 * Voir docs/INTEGRATION.md pour le guide complet.
 */
object IslandApi {

    const val ISLAND_PACKAGE = "fr.marcnunes.andronomicisland"
    const val ACTION_SHOW = "$ISLAND_PACKAGE.action.SHOW_ISLAND"
    const val PERMISSION_SHOW_ISLAND = "$ISLAND_PACKAGE.permission.SHOW_ISLAND"

    const val EXTRA_TITLE = "title"
    const val EXTRA_TEXT = "text"
    const val EXTRA_PACKAGE = "pkg"
    const val EXTRA_DURATION_MS = "duration_ms"
    const val EXTRA_PROGRESS = "progress"
    const val EXTRA_SESSION = "session"

    const val DEFAULT_DURATION_MS = 5_000L
    const val MIN_DURATION_MS = 1_000L
    const val MAX_DURATION_MS = 60_000L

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
     * @return true si le broadcast a bien été envoyé.
     */
    fun show(
        context: Context,
        title: String,
        text: String,
        durationMs: Long = DEFAULT_DURATION_MS,
        progress: Int = -1,
        session: String? = null
    ): Boolean {
        val trimmedTitle = title.trim()
        val trimmedText = text.trim()
        if (trimmedTitle.isEmpty() && trimmedText.isEmpty()) return false
        val trimmedSession = session?.trim()?.takeIf { it.isNotEmpty() }

        val intent = Intent(ACTION_SHOW).apply {
            setPackage(ISLAND_PACKAGE)
            putExtra(EXTRA_TITLE, trimmedTitle)
            putExtra(EXTRA_TEXT, trimmedText)
            putExtra(EXTRA_PACKAGE, context.packageName)
            putExtra(EXTRA_DURATION_MS, durationMs.coerceIn(MIN_DURATION_MS, MAX_DURATION_MS))
            if (progress in 0..100) putExtra(EXTRA_PROGRESS, progress)
            if (trimmedSession != null) putExtra(EXTRA_SESSION, trimmedSession)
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
