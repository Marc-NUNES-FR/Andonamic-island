package fr.marcnunes.andronomicisland.island

import android.graphics.PixelFormat
import android.os.Build
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.WindowManager
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import fr.marcnunes.andronomicisland.R
import fr.marcnunes.andronomicisland.settings.SettingsRepository
import fr.marcnunes.andronomicisland.view.BlurredTextView
import kotlin.math.roundToInt

class MiniIslandViewController(
    context: android.content.Context,
    private val windowManager: WindowManager,
    private val settings: SettingsRepository,
    private val onClick: () -> Unit,
    private val onDismiss: () -> Unit
) {

    private val appContext = context.applicationContext
    private val density = context.resources.displayMetrics.density

    private val view: View =
        LayoutInflater.from(appContext).inflate(R.layout.view_mini_island, null, false)
    private val pill: LinearLayout = view.findViewById(R.id.mini_pill)
    private val title: TextView = view.findViewById(R.id.mini_title)
    private val text: BlurredTextView = view.findViewById(R.id.mini_text)
    private val close: ImageView = view.findViewById(R.id.mini_close)

    private val params = WindowManager.LayoutParams(
        WindowManager.LayoutParams.WRAP_CONTENT,
        WindowManager.LayoutParams.WRAP_CONTENT,
        WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
            or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
            or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
        PixelFormat.TRANSLUCENT
    ).apply {
        gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
        x = settings.horizontalOffsetPx
        y = miniY()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            layoutInDisplayCutoutMode =
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        }
    }

    private var attached = false

    init {
        pill.setOnClickListener { onClick() }
        close.setOnClickListener { onDismiss() }
    }

    fun show(titleText: String?, contentText: String?) {
        if (!settings.miniIslandEnabled) {
            hide()
            return
        }
        ensureAttached()
        if (!attached) return
        title.visibility = if (titleText.isNullOrEmpty()) View.GONE else View.VISIBLE
        title.text = titleText
        text.visibility = if (contentText.isNullOrEmpty()) View.GONE else View.VISIBLE
        text.text = contentText
        applyBlur()
        close.visibility = if (titleText.isNullOrEmpty()) View.GONE else View.VISIBLE
        view.visibility = View.VISIBLE
        relayout()
    }

    fun hide() {
        view.visibility = View.GONE
        detach()
    }

    fun setAdaptiveTheme(isDark: Boolean) {
        pill.background = appContext.getDrawable(
            if (isDark) R.drawable.bg_island_glass else R.drawable.bg_island_glass_light
        )
        val contentColor = if (isDark) CONTENT_COLOR_ON_DARK else CONTENT_COLOR_ON_LIGHT
        title.setTextColor(contentColor)
        text.setTextColor(contentColor)
        close.setColorFilter(contentColor)
    }

    fun applySettings() {
        if (!settings.miniIslandEnabled) {
            hide()
            return
        }
        params.x = settings.horizontalOffsetPx
        params.y = miniY()
        applyBlur()
        relayout()
    }

    fun detach() {
        if (!attached) return
        runCatching { windowManager.removeView(view) }
        attached = false
    }

    private fun ensureAttached() {
        if (attached) return
        attached = runCatching { windowManager.addView(view, params) }.isSuccess
    }

    private fun applyBlur() {
        text.blurRadiusPx = settings.miniIslandBlur * density
    }

    private fun miniY(): Int {
        val mainHeightPx = (dp(MAIN_EXPANDED_HEIGHT_DP) * settings.sizeScale).roundToInt()
        return dp(settings.verticalOffsetDp) + mainHeightPx + dp(GAP_DP)
    }

    private fun relayout() {
        if (!attached) return
        runCatching { windowManager.updateViewLayout(view, params) }
    }

    private fun dp(value: Int): Int = (value * density).roundToInt()

    private companion object {
        const val MAIN_EXPANDED_HEIGHT_DP = 50
        const val GAP_DP = 10
        val CONTENT_COLOR_ON_DARK: Int = 0xFFFFFFFF.toInt()
        val CONTENT_COLOR_ON_LIGHT: Int = 0xFF14141A.toInt()
    }
}
