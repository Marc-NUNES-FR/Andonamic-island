package fr.marcnunes.andronomicisland.island

import android.annotation.SuppressLint
import android.animation.ObjectAnimator
import android.content.Context
import android.graphics.PixelFormat
import android.graphics.drawable.Drawable
import android.os.Build
import android.os.SystemClock
import android.view.Gravity
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowManager
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.dynamicanimation.animation.DynamicAnimation
import androidx.dynamicanimation.animation.FloatPropertyCompat
import androidx.dynamicanimation.animation.SpringAnimation
import androidx.dynamicanimation.animation.SpringForce
import fr.marcnunes.andronomicisland.R
import fr.marcnunes.andronomicisland.settings.SettingsRepository
import fr.marcnunes.andronomicisland.view.WaveView
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.random.Random

class IslandViewController(
    context: Context,
    private val windowManager: WindowManager,
    private val settings: SettingsRepository,
    private val onClickContent: (IslandContent) -> Unit,
    private val onPositionChanged: (xPx: Int, yPx: Int) -> Unit
) {

    private val appContext = context.applicationContext
    private val density = context.resources.displayMetrics.density
    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop

    private val view: View =
        LayoutInflater.from(appContext).inflate(R.layout.view_island, null, false)
    private val pill: LinearLayout = view.findViewById(R.id.island_pill)
    private val icon: ImageView = view.findViewById(R.id.island_icon)
    private val title: TextView = view.findViewById(R.id.island_title)
    private val wave: WaveView = view.findViewById(R.id.island_wave)

    private var downX = 0f
    private var downY = 0f
    private var startWindowX = 0
    private var startWindowY = 0
    private var dragging = false
    private var downAt = 0L

    private var lastKey = ""
    private var rotationAnimator: ObjectAnimator? = null

    private val params = WindowManager.LayoutParams(
        WindowManager.LayoutParams.WRAP_CONTENT,
        WindowManager.LayoutParams.WRAP_CONTENT,
        WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
            or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
            or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
            or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE,
        PixelFormat.TRANSLUCENT
    ).apply {
        gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
        x = settings.horizontalOffsetPx
        y = dp(settings.verticalOffsetDp)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            layoutInDisplayCutoutMode =
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        }
        width = compactWidth().roundToInt()
        height = compactHeight().roundToInt()
    }

    private var attached = false
    private var current: IslandContent = IslandContent.Hidden

    private val widthProperty = object : FloatPropertyCompat<View>("islandWidth") {
        override fun setValue(target: View, value: Float) {
            params.width = value.roundToInt().coerceAtLeast(MIN_SIZE_PX)
            relayout()
        }

        override fun getValue(target: View): Float = params.width.toFloat()
    }

    private val heightProperty = object : FloatPropertyCompat<View>("islandHeight") {
        override fun setValue(target: View, value: Float) {
            params.height = value.roundToInt().coerceAtLeast(MIN_SIZE_PX)
            relayout()
        }

        override fun getValue(target: View): Float = params.height.toFloat()
    }

    private val widthSpring = SpringAnimation(view, widthProperty).apply {
        spring = SpringForce(params.width.toFloat())
            .setDampingRatio(SpringForce.DAMPING_RATIO_MEDIUM_BOUNCY)
            .setStiffness(SpringForce.STIFFNESS_LOW)
    }

    private val heightSpring = SpringAnimation(view, heightProperty).apply {
        spring = SpringForce(params.height.toFloat())
            .setDampingRatio(SpringForce.DAMPING_RATIO_MEDIUM_BOUNCY)
            .setStiffness(SpringForce.STIFFNESS_LOW)
    }

    init {
        installTouch()
    }

    fun ensureAttached() {
        if (attached) return
        attached = runCatching { windowManager.addView(view, params) }.isSuccess
    }

    fun detach() {
        if (!attached) return
        runCatching { windowManager.removeView(view) }
        attached = false
    }

    fun applySettings() {
        params.x = settings.horizontalOffsetPx
        params.y = dp(settings.verticalOffsetDp)
        relayout()
    }

    fun show(content: IslandContent) {
        ensureAttached()
        if (!attached) return
        val typeChanged = content::class != current::class
        val key = contentKey(content)
        val keyChanged = key != lastKey
        current = content
        lastKey = key
        when (content) {
            IslandContent.Hidden -> {
                wave.stop()
                view.visibility = View.GONE
                setTouchable(false)
            }
            IslandContent.Idle -> {
                view.visibility = View.VISIBLE
                bindRow(iconDrawable = null, text = null, waveVisible = false)
                setTouchable(false)
                animateSize(compactWidth(), compactHeight())
            }
            is IslandContent.Clock -> {
                view.visibility = View.VISIBLE
                bindRow(
                    iconDrawable = drawable(R.drawable.ic_clock),
                    text = content.text,
                    waveVisible = false
                )
                setTouchable(false)
                animateSize(
                    targetWidth(content.text, withIcon = true, withWave = false),
                    expandedHeight()
                )
            }
            is IslandContent.Notification -> {
                view.visibility = View.VISIBLE
                val display = content.title
                bindRow(
                    iconDrawable = content.icon ?: drawable(R.drawable.ic_bell),
                    text = display,
                    waveVisible = false
                )
                setTouchable(true)
                animateSize(
                    targetWidth(display, withIcon = true, withWave = false),
                    expandedHeight()
                )
            }
            is IslandContent.Music -> {
                view.visibility = View.VISIBLE
                val display = if (content.artist.isEmpty()) {
                    content.title
                } else {
                    "${content.title} — ${content.artist}"
                }
                bindRow(
                    iconDrawable = content.art ?: drawable(R.drawable.ic_music),
                    text = display,
                    waveVisible = true
                )
                setTouchable(true)
                animateSize(
                    targetWidth(display, withIcon = true, withWave = true),
                    expandedHeight()
                )
            }
            is IslandContent.Countdown -> {
                view.visibility = View.VISIBLE
                val display = if (content.finished) {
                    appContext.getString(R.string.timer_finished)
                } else {
                    formatDuration(content.remainingMs)
                }
                bindRow(
                    iconDrawable = drawable(R.drawable.ic_timer),
                    text = display,
                    waveVisible = false
                )
                setTouchable(true)
                animateSize(
                    targetWidth(display, withIcon = true, withWave = false),
                    expandedHeight()
                )
            }
            is IslandContent.Battery -> {
                view.visibility = View.VISIBLE
                val display = "${content.percent}%"
                bindRow(
                    iconDrawable = drawable(R.drawable.ic_bolt),
                    text = display,
                    waveVisible = false
                )
                setTouchable(true)
                animateSize(
                    targetWidth(display, withIcon = true, withWave = false),
                    expandedHeight()
                )
            }
            is IslandContent.Pop -> {
                view.visibility = View.VISIBLE
                bindRow(
                    iconDrawable = content.iconRes?.let { drawable(it) },
                    text = content.text,
                    waveVisible = false
                )
                setTouchable(true)
                animateSize(
                    targetWidth(content.text, withIcon = content.iconRes != null, withWave = false),
                    expandedHeight()
                )
                playPopAnimation()
            }
        }
        when {
            typeChanged -> fadeIn(icon, title, wave)
            keyChanged && content !is IslandContent.Countdown &&
                content !is IslandContent.Pop -> playJelly()
        }
    }

    private fun contentKey(content: IslandContent): String = when (content) {
        IslandContent.Hidden -> "hidden"
        IslandContent.Idle -> "idle"
        is IslandContent.Notification -> "notif:${content.key}"
        is IslandContent.Music -> "music:${content.title}:${content.artist}"
        is IslandContent.Countdown -> "countdown"
        is IslandContent.Battery -> "battery:${content.percent}"
        is IslandContent.Clock -> "clock"
        is IslandContent.Pop -> "pop:${content.text}:${content.iconRes}"
    }

    private fun bindRow(iconDrawable: Drawable?, text: String?, waveVisible: Boolean) {
        if (iconDrawable != null) {
            icon.setImageDrawable(iconDrawable)
            icon.visibility = View.VISIBLE
        } else {
            icon.setImageDrawable(null)
            icon.visibility = View.GONE
        }
        if (text != null) {
            title.text = text
            title.visibility = View.VISIBLE
        } else {
            title.text = null
            title.visibility = View.GONE
        }
        if (waveVisible) {
            wave.visibility = View.VISIBLE
            wave.start()
        } else {
            wave.stop()
            wave.visibility = View.GONE
        }
    }

    private fun fadeIn(vararg views: View) {
        views.forEach { target ->
            if (target.visibility == View.VISIBLE) {
                target.alpha = 0f
                target.animate().alpha(1f).setDuration(160L).start()
            }
        }
    }

    private fun animateSize(targetWidthPx: Float, targetHeightPx: Float) {
        widthSpring.animateToFinalPosition(targetWidthPx.coerceAtLeast(MIN_SIZE_PX.toFloat()))
        heightSpring.animateToFinalPosition(targetHeightPx.coerceAtLeast(MIN_SIZE_PX.toFloat()))
    }

    private fun playPopAnimation() {
        when (Random.nextInt(5)) {
            0 -> popScaleBounce()
            1 -> popWiggle()
            2 -> popSpin()
            3 -> popHeartbeat()
            else -> popShake()
        }
    }

    private fun popScaleBounce() {
        view.scaleX = 0.55f
        view.scaleY = 0.55f
        springView(DynamicAnimation.SCALE_X, 1f, 0.32f)
        springView(DynamicAnimation.SCALE_Y, 1f, 0.32f)
    }

    private fun popWiggle() {
        rotationAnimator?.cancel()
        view.rotation = if (Random.nextBoolean()) 10f else -10f
        SpringAnimation(view, DynamicAnimation.ROTATION, 0f).apply {
            spring = SpringForce(0f)
                .setDampingRatio(0.22f)
                .setStiffness(SpringForce.STIFFNESS_MEDIUM)
            start()
        }
    }

    private fun popSpin() {
        rotationAnimator?.cancel()
        rotationAnimator = ObjectAnimator.ofFloat(view, View.ROTATION, 0f, 360f).apply {
            duration = 650L
            start()
        }
    }

    private fun popHeartbeat() {
        ObjectAnimator.ofFloat(view, View.SCALE_X, 1f, 1.25f, 1f, 1.15f, 1f).apply {
            duration = 550L
            start()
        }
        ObjectAnimator.ofFloat(view, View.SCALE_Y, 1f, 1.25f, 1f, 1.15f, 1f).apply {
            duration = 550L
            start()
        }
    }

    private fun popShake() {
        ObjectAnimator.ofFloat(
            view,
            View.TRANSLATION_X,
            0f, -14f, 14f, -9f, 9f, -4f, 4f, 0f
        ).apply {
            duration = 450L
            start()
        }
    }

    private fun playJelly() {
        view.scaleX = 1.18f
        view.scaleY = 0.86f
        springView(DynamicAnimation.SCALE_X, 1f, SpringForce.DAMPING_RATIO_MEDIUM_BOUNCY)
        springView(DynamicAnimation.SCALE_Y, 1f, 0.4f)
    }

    private fun springView(
        property: DynamicAnimation.ViewProperty,
        finalValue: Float,
        dampingRatio: Float
    ) {
        SpringAnimation(view, property, finalValue).apply {
            spring = SpringForce(finalValue)
                .setDampingRatio(dampingRatio)
                .setStiffness(SpringForce.STIFFNESS_MEDIUM)
            start()
        }
    }

    fun setAdaptiveTheme(isDark: Boolean) {
        pill.background = drawable(
            if (isDark) R.drawable.bg_island_glass else R.drawable.bg_island_glass_light
        )
        val contentColor = if (isDark) CONTENT_COLOR_ON_DARK else CONTENT_COLOR_ON_LIGHT
        title.setTextColor(contentColor)
        icon.setColorFilter(contentColor)
        wave.setWaveColor(contentColor)
    }

    private fun setTouchable(touchable: Boolean) {
        val desiredFlags = if (touchable) {
            params.flags and WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE.inv()
        } else {
            params.flags or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
        }
        if (desiredFlags != params.flags) {
            params.flags = desiredFlags
            relayout()
        }
    }

    private fun relayout() {
        if (!attached) return
        runCatching { windowManager.updateViewLayout(view, params) }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun installTouch() {
        pill.setOnTouchListener { _, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downX = event.rawX
                    downY = event.rawY
                    startWindowX = params.x
                    startWindowY = params.y
                    dragging = false
                    downAt = SystemClock.elapsedRealtime()
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    if (!dragging && (abs(event.rawX - downX) > touchSlop ||
                            abs(event.rawY - downY) > touchSlop)
                    ) {
                        dragging = true
                    }
                    if (dragging) {
                        params.x = startWindowX + (event.rawX - downX).roundToInt()
                        params.y =
                            (startWindowY + (event.rawY - downY).roundToInt()).coerceAtLeast(-40)
                        relayout()
                    }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    val quickTap = !dragging &&
                        SystemClock.elapsedRealtime() - downAt < TAP_TIMEOUT_MS
                    if (quickTap) {
                        onClickContent(current)
                    } else if (dragging) {
                        onPositionChanged(params.x, params.y)
                    }
                    true
                }
                MotionEvent.ACTION_CANCEL -> {
                    if (dragging) {
                        onPositionChanged(params.x, params.y)
                    }
                    true
                }
                else -> false
            }
        }
    }

    private fun drawable(resId: Int): Drawable? =
        runCatching { appContext.getDrawable(resId) }.getOrNull()

    private fun dp(value: Int): Int = (value * density).roundToInt()

    private fun compactWidth(): Float = dp(COMPACT_WIDTH_DP) * settings.sizeScale

    private fun compactHeight(): Float = dp(COMPACT_HEIGHT_DP) * settings.sizeScale

    private fun expandedHeight(): Float = dp(EXPANDED_HEIGHT_DP) * settings.sizeScale

    private fun targetWidth(text: String, withIcon: Boolean, withWave: Boolean): Float {
        var width = dp(ROW_PADDING_DP) * 2f + title.paint.measureText(text)
        if (withIcon) width += dp(ICON_SIZE_DP) + dp(GAP_DP)
        if (withWave) width += dp(WAVE_WIDTH_DP) + dp(GAP_DP)
        val maxWidth = dp(MAX_WIDTH_DP) * settings.sizeScale
        val minWidth = compactWidth() * 1.6f
        return width.coerceIn(minWidth, maxWidth)
    }

    private fun formatDuration(remainingMs: Long): String {
        val totalSeconds = (remainingMs + 999L) / 1000L
        val hours = totalSeconds / 3600L
        val minutes = (totalSeconds % 3600L) / 60L
        val seconds = totalSeconds % 60L
        return if (hours > 0L) {
            String.format("%d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format("%02d:%02d", minutes, seconds)
        }
    }

    private companion object {
        const val MIN_SIZE_PX = 2
        const val COMPACT_WIDTH_DP = 92
        const val COMPACT_HEIGHT_DP = 30
        const val EXPANDED_HEIGHT_DP = 50
        const val MAX_WIDTH_DP = 250
        private val CONTENT_COLOR_ON_DARK: Int = 0xFFFFFFFF.toInt()
        private val CONTENT_COLOR_ON_LIGHT: Int = 0xFF14141A.toInt()
        const val ROW_PADDING_DP = 14
        const val ICON_SIZE_DP = 20
        const val WAVE_WIDTH_DP = 22
        const val GAP_DP = 8
        const val TAP_TIMEOUT_MS = 400L
    }
}
