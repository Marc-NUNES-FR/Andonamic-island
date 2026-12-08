package fr.marcnunes.andronomicisland.api

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import fr.marcnunes.andronomicisland.island.IslandBus
import fr.marcnunes.andronomicisland.island.IslandContent
import fr.marcnunes.andronomicisland.island.IslandEvent

class IslandApiReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != IslandApi.ACTION_SHOW) return

        val title = intent.getStringExtra(IslandApi.EXTRA_TITLE)?.trim().orEmpty()
        val text = intent.getStringExtra(IslandApi.EXTRA_TEXT)?.trim().orEmpty()
        if (title.isEmpty() && text.isEmpty()) return

        val pkg = intent.getStringExtra(IslandApi.EXTRA_PACKAGE)?.trim().orEmpty()
        val pm = context.packageManager
        val appLabel = if (pkg.isNotEmpty()) runCatching {
            pm.getApplicationInfo(pkg, 0).loadLabel(pm).toString()
        }.getOrDefault(pkg) else ""

        val icon = if (pkg.isNotEmpty()) runCatching {
            pm.getApplicationIcon(pkg)
        }.getOrNull() else null

        val durationMs = intent.getLongExtra(IslandApi.EXTRA_DURATION_MS, IslandApi.DEFAULT_DURATION_MS)
            .coerceIn(IslandApi.MIN_DURATION_MS, IslandApi.MAX_DURATION_MS)

        val progress = intent.getIntExtra(IslandApi.EXTRA_PROGRESS, -1).coerceIn(-1, 100)
        val session = intent.getStringExtra(IslandApi.EXTRA_SESSION)?.trim()?.takeIf { it.isNotEmpty() }
        val key = session ?: "api-${System.currentTimeMillis()}"

        IslandBus.post(
            IslandEvent.ApiShow(
                content = IslandContent.Notification(
                    pkg = pkg,
                    appLabel = appLabel.ifEmpty { title },
                    title = title,
                    text = text,
                    icon = icon,
                    key = key,
                    progress = progress
                ),
                durationMs = durationMs
            )
        )
    }
}
