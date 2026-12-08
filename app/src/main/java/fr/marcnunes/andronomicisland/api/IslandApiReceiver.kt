package fr.marcnunes.andronomicisland.api

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import fr.marcnunes.andronomicisland.island.IslandBus
import fr.marcnunes.andronomicisland.island.IslandContent
import fr.marcnunes.andronomicisland.island.IslandEvent

class IslandApiReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_SHOW) return

        val title = intent.getStringExtra(EXTRA_TITLE)?.trim().orEmpty()
        val text = intent.getStringExtra(EXTRA_TEXT)?.trim().orEmpty()
        if (title.isEmpty() && text.isEmpty()) return

        val pkg = intent.getStringExtra(EXTRA_PACKAGE)?.trim().orEmpty()
        val pm = context.packageManager
        val appLabel = if (pkg.isNotEmpty()) runCatching {
            pm.getApplicationInfo(pkg, 0).loadLabel(pm).toString()
        }.getOrDefault(pkg) else ""

        val icon = if (pkg.isNotEmpty()) runCatching {
            pm.getApplicationIcon(pkg)
        }.getOrNull() else null

        val durationMs = intent.getLongExtra(EXTRA_DURATION_MS, DEFAULT_DURATION_MS)
            .coerceIn(MIN_DURATION_MS, MAX_DURATION_MS)

        IslandBus.post(
            IslandEvent.ApiShow(
                content = IslandContent.Notification(
                    pkg = pkg,
                    appLabel = appLabel.ifEmpty { title },
                    title = title,
                    text = text,
                    icon = icon,
                    key = "api-${System.currentTimeMillis()}"
                ),
                durationMs = durationMs
            )
        )
    }

    companion object {
        const val ACTION_SHOW = "fr.marcnunes.andronomicisland.action.SHOW_ISLAND"
        const val EXTRA_TITLE = "title"
        const val EXTRA_TEXT = "text"
        const val EXTRA_PACKAGE = "pkg"
        const val EXTRA_DURATION_MS = "duration_ms"

        const val DEFAULT_DURATION_MS = 5_000L
        const val MIN_DURATION_MS = 1_000L
        const val MAX_DURATION_MS = 60_000L
    }
}
