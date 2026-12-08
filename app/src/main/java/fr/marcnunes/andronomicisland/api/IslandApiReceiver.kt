package fr.marcnunes.andronomicisland.api

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import fr.marcnunes.andronomicisland.island.IslandBus
import fr.marcnunes.andronomicisland.island.IslandContent
import fr.marcnunes.andronomicisland.island.IslandElement
import fr.marcnunes.andronomicisland.island.IslandEvent
import fr.marcnunes.andronomicisland.island.IslandShape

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

        val customIcon: Drawable? = readCustomIcon(context, intent)
        val icon = customIcon ?: if (pkg.isNotEmpty()) runCatching {
            pm.getApplicationIcon(pkg)
        }.getOrNull() else null

        val durationMs = intent.getLongExtra(IslandApi.EXTRA_DURATION_MS, IslandApi.DEFAULT_DURATION_MS)
            .coerceIn(IslandApi.MIN_DURATION_MS, IslandApi.MAX_DURATION_MS)

        val progress = intent.getIntExtra(IslandApi.EXTRA_PROGRESS, -1).coerceIn(-1, 100)
        val session = intent.getStringExtra(IslandApi.EXTRA_SESSION)?.trim()?.takeIf { it.isNotEmpty() }
        val key = session ?: "api-${System.currentTimeMillis()}"

        val expandedTitle = intent.getStringExtra(IslandApi.EXTRA_EXPANDED_TITLE)?.trim().orEmpty()
        val expandedText = intent.getStringExtra(IslandApi.EXTRA_EXPANDED_TEXT)?.trim().orEmpty()
        val actions = intent
            .getStringArrayListExtra(IslandApi.EXTRA_ACTIONS)
            ?.mapNotNull { it?.trim()?.takeIf { label -> label.isNotEmpty() } }
            ?.take(IslandApi.MAX_ACTIONS)
            .orEmpty()
        val elements = intent
            .getStringArrayListExtra(IslandApi.EXTRA_ELEMENTS)
            ?.mapNotNull { parseElement(it) }
            ?.take(IslandApi.MAX_ELEMENTS)
            .orEmpty()

        IslandBus.post(
            IslandEvent.ApiShow(
                content = IslandContent.Notification(
                    pkg = pkg,
                    appLabel = appLabel.ifEmpty { title },
                    title = title,
                    text = text,
                    icon = icon,
                    key = key,
                    progress = progress,
                    expandedTitle = expandedTitle,
                    expandedText = expandedText,
                    actions = actions,
                    elements = elements
                ),
                durationMs = durationMs
            )
        )
    }

    private fun readCustomIcon(context: Context, intent: Intent): Drawable? {
        @Suppress("DEPRECATION")
        val bitmap = runCatching {
            intent.getParcelableExtra(IslandApi.EXTRA_ICON) as? Bitmap
        }.getOrNull() ?: return null
        return BitmapDrawable(context.resources, bitmap)
    }

    private fun parseElement(raw: String?): IslandElement? {
        val spec = raw?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        val parts = spec.split("|")
        if (parts.size < 3) return null
        val shape = when (parts[0].trim().lowercase()) {
            "square" -> IslandShape.SQUARE
            "rectangle" -> IslandShape.RECTANGLE
            "circle", "round" -> IslandShape.CIRCLE
            "star" -> IslandShape.STAR
            else -> return null
        }
        val color = runCatching {
            val hex = parts[1].trim().removePrefix("#")
            when (hex.length) {
                6 -> Integer.parseInt("FF$hex", 16)
                8 -> Integer.parseInt(hex, 16)
                else -> return null
            }
        }.getOrNull() ?: return null
        val sizePart = parts[2].trim()
        val dimensions = sizePart.split("x", "×", " ")
        val widthDp = dimensions.firstOrNull()?.toFloatOrNull() ?: return null
        val heightDp = dimensions.getOrNull(1)?.toFloatOrNull() ?: widthDp
        return IslandElement(shape, color, widthDp, heightDp)
    }
}
