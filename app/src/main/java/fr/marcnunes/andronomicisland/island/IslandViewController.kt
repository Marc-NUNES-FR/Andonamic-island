package fr.marcnunes.andronomicisland.island

import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.SystemClock
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.content.res.ColorStateList
import android.view.WindowManager
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.SeekBar
import android.widget.TextView
import androidx.dynamicanimation.animation.DynamicAnimation
import androidx.dynamicanimation.animation.FloatPropertyCompat
import androidx.dynamicanimation.animation.SpringAnimation
import androidx.dynamicanimation.animation.SpringForce
import fr.marcnunes.andronomicisland.R
import fr.marcnunes.andronomicisland.settings.SettingsRepository
import fr.marcnunes.andronomicisland.view.LiquidGlassView
import fr.marcnunes.andronomicisland.view.MorphingTextView
import fr.marcnunes.andronomicisland.view.ShapeElementView
import fr.marcnunes.andronomicisland.view.WaveView
import kotlin.math.abs
import kotlin.math.roundToInt

class IslandViewController(
    context: Context,
    private val windowManager: WindowManager,
    private val settings: SettingsRepository,
    private val onGesture: (IslandGesture) -> Unit,
    private val onTestOption: (Int) -> Unit,
    private val onTorchLevel: (Int) -> Unit,
    private val onApiAction: (key: String, actionIndex: Int) -> Unit
) {

    private val appContext = context.applicationContext
    private val density = context.resources.displayMetrics.density
    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop
    private val leanMaxPx = 7f * density
    private val overscanHPx = dp(OVERSCAN_H_DP)
    private val overscanVPx = dp(OVERSCAN_V_DP)
    private var targetPillWidthPx: Float = compactWidth()
    private var targetPillHeightPx: Float = compactHeight()

    private val view: View =
        LayoutInflater.from(appContext).inflate(R.layout.view_island, null, false)
    private val pill: LinearLayout = view.findViewById(R.id.island_pill)
    private val icon: ImageView = view.findViewById(R.id.island_icon)
    private val title: MorphingTextView = view.findViewById(R.id.island_title)
    private val wave: WaveView = view.findViewById(R.id.island_wave)
    private val glass: LiquidGlassView = view.findViewById(R.id.island_glass)
    private val menuContainer: LinearLayout = view.findViewById(R.id.island_menu)
    private val menuClose: ImageView = view.findViewById(R.id.island_menu_close)
    private val progressBar: ProgressBar = view.findViewById(R.id.island_progress)
    private val torchSlider: SeekBar = view.findViewById(R.id.island_torch_slider)
    private val menuRows = mutableListOf<TextView>()
    private val expandedContainer: LinearLayout = view.findViewById(R.id.island_expanded)
    private val expandedLogo: ImageView = view.findViewById(R.id.island_expanded_logo)
    private val expandedTitle: MorphingTextView = view.findViewById(R.id.island_expanded_title)
    private val expandedText: TextView = view.findViewById(R.id.island_expanded_text)
    private val expandedProgress: ProgressBar = view.findViewById(R.id.island_expanded_progress)
    private val expandedElements: LinearLayout = view.findViewById(R.id.island_expanded_elements)
    private val expandedActions: LinearLayout = view.findViewById(R.id.island_expanded_actions)
    private var contentColorInt: Int = 0xFFFFFFFF.toInt()
    private var miniIslandShown = false
    private val sideZones = IslandSideZones(appContext, onGesture)

    init {
        pill.foreground = drawable(R.drawable.bg_island_highlight)
        pill.foreground?.alpha = 0
        menuClose.setOnClickListener { onTestOption(-1) }
        torchSlider.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(bar: SeekBar?, progress: Int, fromUser: Boolean) {
                if (fromUser) onTorchLevel(progress)
            }

            override fun onStartTrackingTouch(bar: SeekBar?) = Unit

            override fun onStopTrackingTouch(bar: SeekBar?) = Unit
        })
    }

    private var downX = 0f
    private var downY = 0f
    private var lastMoveAt = 0L
    private var lastMoveX = 0f
    private var lastMoveY = 0f
    private var smoothedVx = 0f
    private var smoothedVy = 0f
    private var highlightAnimator: ValueAnimator? = null
    private var downAt = 0L

    private var lastKey = ""
    private var allowTextMorph = true
    private var expandedRequested = false
    private var expandedActive = false
    private var actionBgRes = R.drawable.bg_island_action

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
        width = (compactWidth() + 2f * overscanHPx).roundToInt()
        height = (compactHeight() + 2f * overscanVPx).roundToInt()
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
        sideZones.ensureAttached()
        updateSideZones()
    }

    fun detach() {
        sideZones.detach()
        if (!attached) return
        runCatching { windowManager.removeView(view) }
        attached = false
    }

    fun applySettings() {
        params.x = settings.horizontalOffsetPx
        params.y = dp(settings.verticalOffsetDp)
        relayout()
    }

    fun setExpandedMode(on: Boolean) {
        expandedRequested = on
    }

    fun show(content: IslandContent) {
        ensureAttached()
        val isMenu = content is IslandContent.TestMenu
        val expandedNotification = content as? IslandContent.Notification
        val showExpanded = expandedRequested && expandedNotification?.hasExpandedData == true
        val wasExpanded = expandedActive
        expandedActive = showExpanded
        pill.visibility = if (isMenu || showExpanded) View.GONE else View.VISIBLE
        expandedContainer.visibility = if (showExpanded) View.VISIBLE else View.GONE
        menuContainer.visibility = if (isMenu) View.VISIBLE else View.GONE
        menuClose.visibility = if (isMenu) View.VISIBLE else View.GONE
        torchSlider.visibility = if (content is IslandContent.Torch) View.VISIBLE else View.GONE
        if (!attached) return
        val typeChanged = content::class != current::class
        allowTextMorph = !typeChanged
        val key = contentKey(content)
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
            IslandContent.TestMenu -> {
                buildMenu()
                setTouchable(true)
                val rows = appContext.resources.getStringArray(R.array.test_options).size + 1
                val menuHeight = rows * dp(MENU_ROW_HEIGHT_DP) + 2 * dp(MENU_V_PADDING_DP)
                animateSize(
                    menuHeight * settings.sizeScale,
                    menuHeight * settings.sizeScale
                )
            }
            IslandContent.Dot -> {
                view.visibility = View.VISIBLE
                bindRow(iconDrawable = null, text = null, waveVisible = false)
                setTouchable(true)
                val dotSize = dp(DOT_SIZE_DP) * settings.sizeScale
                animateSize(dotSize, dotSize)
            }
            is IslandContent.Clock -> {
                view.visibility = View.VISIBLE
                bindRow(
                    iconDrawable = drawable(R.drawable.ic_clock),
                    text = content.text,
                    waveVisible = false
                )
                setTouchable(true)
                animateSize(
                    targetWidth(content.text, withIcon = true, withWave = false),
                    expandedHeight()
                )
            }
            is IslandContent.SystemMode -> {
                view.visibility = View.VISIBLE
                bindRow(
                    iconDrawable = drawable(
                        when (content.kind) {
                            SystemModeKind.DND ->
                                if (content.active) R.drawable.ic_dnd else R.drawable.ic_dnd_off
                            SystemModeKind.SILENT ->
                                if (content.active) R.drawable.ic_mute else R.drawable.ic_bell
                            SystemModeKind.AIRPLANE ->
                                if (content.active) R.drawable.ic_airplane else R.drawable.ic_airplane_off
                        }
                    ),
                    text = content.label,
                    waveVisible = false
                )
                setTouchable(true)
                animateSize(
                    targetWidth(content.label, withIcon = true, withWave = false),
                    expandedHeight()
                )
            }
            is IslandContent.Torch -> {
                view.visibility = View.VISIBLE
                bindRow(
                    iconDrawable = drawable(R.drawable.ic_torch),
                    text = null,
                    waveVisible = false
                )
                torchSlider.max = content.maxLevel
                torchSlider.progress = content.level
                tintTorchSlider()
                setTouchable(true)
                animateSize(
                    dp(ICON_SIZE_DP + GAP_DP + TORCH_SLIDER_WIDTH_DP + ROW_PADDING_DP * 2).toFloat(),
                    expandedHeight()
                )
            }
            is IslandContent.Notification -> {
                view.visibility = View.VISIBLE
                if (showExpanded && expandedNotification != null) {
                    renderExpanded(expandedNotification)
                    animateSize(expandedWidth(), measuredExpandedHeight())
                } else {
                val display = content.title
                val hasProgress = content.progress in 0..100
                progressBar.visibility = if (hasProgress) View.VISIBLE else View.GONE
                if (hasProgress) {
                    progressBar.max = 100
                    progressBar.progress = content.progress
                    tintProgressBar()
                }
                bindRow(
                    iconDrawable = content.icon ?: drawable(R.drawable.ic_bell),
                    text = display,
                    waveVisible = false
                )
                setTouchable(true)
                animateSize(
                    targetWidth(display, withIcon = true, withWave = false) +
                        (if (hasProgress) dp(PROGRESS_WIDTH_DP + GAP_DP).toFloat() else 0f),
                    expandedHeight()
                )
                }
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
        }
        val interactive = content is IslandContent.Notification ||
            content is IslandContent.Dot ||
            content is IslandContent.TestMenu ||
            content is IslandContent.Torch
        setTouchable(interactive)
        sideZones.setActive(
            content !is IslandContent.Hidden &&
                content !is IslandContent.TestMenu &&
                content !is IslandContent.Dot
        )
        updateSideZones()
        if (typeChanged) fadeIn(icon, title, wave)
        if (showExpanded && !wasExpanded) fadeIn(expandedContainer)
        if (typeChanged &&
            content !is IslandContent.Countdown &&
            content !is IslandContent.Clock
        ) {
            playSettlePop()
        }
    }

    private fun buildMenu() {
        menuContainer.removeAllViews()
        menuRows.clear()
        val titleRow = TextView(appContext)
        titleRow.text = appContext.getString(R.string.test_choose_title)
        titleRow.gravity = Gravity.CENTER
        titleRow.textSize = 12f
        titleRow.setTextColor(contentColorInt)
        menuContainer.addView(
            titleRow,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(MENU_ROW_HEIGHT_DP)
            )
        )
        val options = appContext.resources.getStringArray(R.array.test_options)
        options.forEachIndexed { index, label ->
            val row = TextView(appContext)
            row.text = label
            row.gravity = Gravity.CENTER
            row.textSize = 14f
            row.isClickable = true
            row.setTextColor(contentColorInt)
            row.setPadding(dp(12), 0, dp(12), 0)
            row.setOnClickListener { onTestOption(index) }
            menuContainer.addView(
                row,
                LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    dp(MENU_ROW_HEIGHT_DP)
                )
            )
            menuRows.add(row)
        }
    }


    private fun contentKey(content: IslandContent): String = when (content) {
        IslandContent.Hidden -> "hidden"
        IslandContent.Idle -> "idle"
        IslandContent.Dot -> "dot"
        IslandContent.TestMenu -> "menu"
        is IslandContent.Notification -> "notif:${content.key}"
        is IslandContent.Music -> "music:${content.title}:${content.artist}"
        is IslandContent.Countdown -> "countdown"
        is IslandContent.Battery -> "battery:${content.percent}"
        is IslandContent.Clock -> "clock"
        is IslandContent.SystemMode -> "system:${content.kind}:${content.active}"
        is IslandContent.Torch -> "torch:${content.on}:${content.level}"
    }

    fun setMiniIslandShown(shown: Boolean) {
        miniIslandShown = shown
    }

    private fun accentColorInt(): Int? =
        settings.islandAccentColor.takeIf { it.isNotBlank() }?.let { raw ->
            runCatching { Color.parseColor(raw) }.getOrNull()
        }

    private fun accentOrContent(): Int = accentColorInt() ?: contentColorInt

    private fun onAccentTextColor(accent: Int): Int {
        val luminance = 0.299f * Color.red(accent) / 255f +
            0.587f * Color.green(accent) / 255f +
            0.114f * Color.blue(accent) / 255f
        return if (luminance > 0.6f) 0xFF14141A.toInt() else 0xFFFFFFFF.toInt()
    }

    private fun tintProgressBar() {
        val list = ColorStateList.valueOf(accentOrContent())
        progressBar.progressTintList = list
        progressBar.progressBackgroundTintList = list
    }

    private fun tintTorchSlider() {
        val list = ColorStateList.valueOf(accentOrContent())
        torchSlider.thumbTintList = list
        torchSlider.progressTintList = list
        torchSlider.progressBackgroundTintList = list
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
            showText(text)
        } else {
            title.setTextImmediate("")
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

    private fun renderExpanded(content: IslandContent.Notification) {
        expandedLogo.setImageDrawable(content.icon ?: drawable(R.drawable.ic_bell))
        expandedTitle.setTextImmediate(content.expandedDisplayTitle)
        val bodyText = content.expandedDisplayText
        expandedText.text = bodyText
        expandedText.visibility = if (bodyText.isEmpty()) View.GONE else View.VISIBLE
        val hasProgress = content.progress in 0..100
        expandedProgress.visibility = if (hasProgress) View.VISIBLE else View.GONE
        if (hasProgress) {
            expandedProgress.max = 100
            expandedProgress.progress = content.progress
            expandedProgress.progressTintList = ColorStateList.valueOf(accentOrContent())
            expandedProgress.progressBackgroundTintList =
                ColorStateList.valueOf(accentOrContent())
        }
        expandedElements.removeAllViews()
        content.elements.take(MAX_ELEMENTS).forEach { element ->
            val shapeView = ShapeElementView(appContext)
            expandedElements.addView(shapeView)
            shapeView.configure(element.shape, element.color, element.widthDp, element.heightDp)
        }
        expandedElements.visibility =
            if (content.elements.isEmpty()) View.GONE else View.VISIBLE
        expandedActions.removeAllViews()
        val accent = accentColorInt()
        content.actions.take(MAX_ACTIONS).forEachIndexed { index, label ->
            val button = TextView(appContext)
            button.text = label
            button.textSize = 13f
            button.setPadding(dp(16), dp(8), dp(16), dp(8))
            if (index == 0) {
                val primary = GradientDrawable()
                primary.shape = GradientDrawable.RECTANGLE
                primary.cornerRadius = dp(18).toFloat()
                primary.setColor(accent ?: 0xFF48484A.toInt())
                button.background = primary
                button.setTextColor(if (accent != null) onAccentTextColor(accent) else contentColorInt)
            } else {
                button.setTextColor(accentOrContent())
                button.background = drawable(actionBgRes)
            }
            button.isClickable = true
            button.setOnClickListener { onApiAction(content.key, index) }
            val lp = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
            if (index > 0) lp.marginStart = dp(8)
            expandedActions.addView(button, lp)
        }
        expandedActions.visibility =
            if (content.actions.isEmpty()) View.GONE else View.VISIBLE
    }

    private fun expandedWidth(): Float {
        val realWidthPx = ScreenMetrics.realBoundsPx(appContext).width().toFloat()
        val minPx = dp(EXPANDED_MIN_WIDTH_DP).toFloat()
        val maxPx = dp(EXPANDED_MAX_WIDTH_DP).toFloat()
        return (realWidthPx * 0.7f).coerceIn(minPx, maxPx) * settings.sizeScale
    }

    private fun measuredExpandedHeight(): Float {
        val unscaledWidthPx = (expandedWidth() / settings.sizeScale).toInt()
        expandedContainer.measure(
            View.MeasureSpec.makeMeasureSpec(unscaledWidthPx, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)
        )
        val contentHeight = expandedContainer.measuredHeight.toFloat()
        val minPx = dp(EXPANDED_MIN_HEIGHT_DP).toFloat()
        val maxPx = dp(EXPANDED_MAX_HEIGHT_DP).toFloat()
        return contentHeight.coerceIn(minPx, maxPx) * settings.sizeScale
    }

    private fun showText(newText: String) {
        if (title.visibility != View.VISIBLE || !allowTextMorph) {
            title.setTextImmediate(newText)
            title.visibility = View.VISIBLE
            return
        }
        title.setTextAnimated(newText)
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
        targetPillWidthPx = targetWidthPx.coerceAtLeast(MIN_SIZE_PX.toFloat())
        targetPillHeightPx = targetHeightPx.coerceAtLeast(MIN_SIZE_PX.toFloat())
        widthSpring.animateToFinalPosition(targetPillWidthPx + 2f * overscanHPx)
        heightSpring.animateToFinalPosition(targetPillHeightPx + 2f * overscanVPx)
    }

    private fun playSettlePop() {
        view.scaleX = 1.09f
        view.scaleY = 1.09f
        springView(DynamicAnimation.SCALE_X, 1f, 0.58f)
        springView(DynamicAnimation.SCALE_Y, 1f, 0.58f)
    }

    private fun springView(
        property: DynamicAnimation.ViewProperty,
        finalValue: Float,
        dampingRatio: Float,
        stiffness: Float = SpringForce.STIFFNESS_MEDIUM
    ) {
        SpringAnimation(view, property, finalValue).apply {
            spring = SpringForce(finalValue)
                .setDampingRatio(dampingRatio)
                .setStiffness(stiffness)
            start()
        }
    }

    fun setWallpaperBackdrop(bitmap: Bitmap?) {
        val bounds = ScreenMetrics.realBoundsPx(appContext)
        val screenW = bounds.width().toFloat()
        val screenH = bounds.height().toFloat()
        if (bitmap == null || screenW <= 0f || screenH <= 0f) {
            glass.setBackdrop(null, 0f, 0f, 1f, 1f)
            return
        }
        val pillWidth = (params.width - 2 * overscanHPx).coerceAtLeast(MIN_SIZE_PX).toFloat()
        val pillHeight = (params.height - 2 * overscanVPx).coerceAtLeast(MIN_SIZE_PX).toFloat()
        val maxLeft = (screenW - pillWidth).coerceAtLeast(0f)
        val maxTop = (screenH - pillHeight).coerceAtLeast(0f)
        val left = ((screenW - pillWidth) / 2f + params.x).coerceIn(0f, maxLeft)
        val top = params.y.toFloat().coerceIn(0f, maxTop)
        val width = pillWidth.coerceAtMost(screenW - left)
        val height = pillHeight.coerceAtMost(screenH - top)
        glass.setBackdrop(
            bitmap,
            left / screenW,
            top / screenH,
            (width / screenW).coerceIn(0.01f, 1f),
            (height / screenH).coerceIn(0.01f, 1f)
        )
    }

    fun setAdaptiveTheme(isDark: Boolean) {
        val uniform = settings.islandStyle == ISLAND_STYLE_UNIFORM
        val backgroundRes = when {
            uniform -> R.drawable.bg_island_uniform
            isDark -> R.drawable.bg_island_glass
            else -> R.drawable.bg_island_glass_light
        }
        pill.background = drawable(backgroundRes)
        val contentColor = if (uniform || isDark) CONTENT_COLOR_ON_DARK else CONTENT_COLOR_ON_LIGHT
        contentColorInt = contentColor
        menuContainer.background = drawable(backgroundRes)
        menuClose.setColorFilter(contentColor)
        expandedContainer.background = drawable(backgroundRes)
        actionBgRes = if (uniform || isDark) R.drawable.bg_island_action else R.drawable.bg_island_action_light
        val accent = accentColorInt()
        expandedTitle.setTextColor(accent ?: contentColor)
        expandedText.setTextColor(contentColor)
        if (progressBar.visibility == View.VISIBLE) tintProgressBar()
        if (torchSlider.visibility == View.VISIBLE) tintTorchSlider()
        if (expandedProgress.visibility == View.VISIBLE) {
            expandedProgress.progressTintList = ColorStateList.valueOf(accentOrContent())
            expandedProgress.progressBackgroundTintList =
                ColorStateList.valueOf(accentOrContent())
        }
        menuRows.forEach { it.setTextColor(contentColor) }
        title.setTextColor(contentColor)
        icon.setColorFilter(contentColor)
        wave.setWaveColor(accent ?: contentColor)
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
        updateSideZones()
    }

    private fun updateSideZones() {
        sideZones.layout(
            windowWidth = params.width,
            windowHeight = params.height,
            overscanH = overscanHPx,
            overscanV = overscanVPx,
            xOffset = params.x,
            yOffset = params.y
        )
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun installTouch() {
        val touchListener = View.OnTouchListener { _, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downX = event.rawX
                    downY = event.rawY
                    downAt = SystemClock.elapsedRealtime()
                    pressFeedback(event)
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    leanWithFinger(event)
                    true
                }
                MotionEvent.ACTION_UP -> {
                    val gesture = detectGesture(event)
                    val emit = when (current) {
                        is IslandContent.Dot ->
                            gesture == IslandGesture.Tap || gesture == IslandGesture.SwipeDown
                        is IslandContent.Notification -> true
                        else -> false
                    }
                    if (emit) onGesture(gesture)
                    releaseFeedback()
                    true
                }
                MotionEvent.ACTION_CANCEL -> {
                    releaseFeedback()
                    true
                }
                else -> false
            }
        }
        pill.setOnTouchListener(touchListener)
        expandedContainer.setOnTouchListener(touchListener)
    }

    private fun detectGesture(event: MotionEvent): IslandGesture {
        val dx = event.rawX - downX
        val dy = event.rawY - downY
        val adx = abs(dx)
        val ady = abs(dy)
        val quickTap = adx < touchSlop && ady < touchSlop &&
            SystemClock.elapsedRealtime() - downAt < TAP_TIMEOUT_MS
        val longPress = adx < touchSlop && ady < touchSlop &&
            SystemClock.elapsedRealtime() - downAt >= LONG_PRESS_TIMEOUT_MS
        return when {
            quickTap -> IslandGesture.Tap
            longPress -> IslandGesture.LongPress
            adx >= ady && dx > 0f -> IslandGesture.SwipeRight
            adx >= ady -> IslandGesture.SwipeLeft
            dy < 0f -> IslandGesture.SwipeUp
            else -> IslandGesture.SwipeDown
        }
    }

    private fun pressFeedback(event: MotionEvent) {
        smoothedVx = 0f
        smoothedVy = 0f
        lastMoveAt = SystemClock.elapsedRealtime()
        lastMoveX = downX
        lastMoveY = downY
        pill.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
        glass.moveGlow(event.x, event.y)
        animateHighlight(255)
        widthSpring.cancel()
        heightSpring.cancel()
        params.width = (targetPillWidthPx * PRESS_SCALE_X + 2f * overscanHPx)
            .roundToInt().coerceAtLeast(MIN_SIZE_PX)
        params.height = (targetPillHeightPx * PRESS_SCALE_Y + 2f * overscanVPx)
            .roundToInt().coerceAtLeast(MIN_SIZE_PX)
        relayout()
    }

    private fun leanWithFinger(event: MotionEvent) {
        val now = SystemClock.elapsedRealtime()
        val dt = (now - lastMoveAt).coerceAtLeast(1L)
        val rawVx = (event.rawX - lastMoveX) / dt * 1000f
        val rawVy = (event.rawY - lastMoveY) / dt * 1000f
        lastMoveAt = now
        lastMoveX = event.rawX
        lastMoveY = event.rawY
        smoothedVx = smoothedVx * 0.65f + rawVx * 0.35f
        smoothedVy = smoothedVy * 0.65f + rawVy * 0.35f

        val dx = (event.rawX - downX) * LEAN_FACTOR
        val dy = (event.rawY - downY) * LEAN_FACTOR
        view.translationX = dx.coerceIn(-leanMaxPx, leanMaxPx)
        view.translationY = dy.coerceIn(-leanMaxPx, leanMaxPx)

        val stretch = (smoothedVx / VELOCITY_STRETCH_PX_S).coerceIn(-MAX_STRETCH, MAX_STRETCH)
        val squash = (abs(smoothedVy) / (VELOCITY_STRETCH_PX_S * 1.5f)).coerceIn(0f, MAX_SQUASH)
        widthSpring.cancel()
        heightSpring.cancel()
        params.width = (targetPillWidthPx * PRESS_SCALE_X * (1f + stretch) + 2f * overscanHPx)
            .roundToInt().coerceAtLeast(MIN_SIZE_PX)
        params.height = (targetPillHeightPx * PRESS_SCALE_Y * (1f - squash) + 2f * overscanVPx)
            .roundToInt().coerceAtLeast(MIN_SIZE_PX)
        relayout()
        glass.moveGlow(event.x, event.y)
    }

    private fun releaseFeedback() {
        glass.fadeGlow()
        animateHighlight(0)
        animateSize(targetPillWidthPx, targetPillHeightPx)
        springView(DynamicAnimation.TRANSLATION_X, 0f, 0.55f, SpringForce.STIFFNESS_HIGH)
        springView(DynamicAnimation.TRANSLATION_Y, 0f, 0.55f, SpringForce.STIFFNESS_HIGH)
    }

    private fun animateHighlight(target: Int) {
        val foreground = pill.foreground ?: return
        highlightAnimator?.cancel()
        highlightAnimator = ValueAnimator.ofInt(foreground.alpha, target).apply {
            duration = 180
            addUpdateListener { foreground.alpha = it.animatedValue as Int }
            start()
        }
    }

    private fun drawable(resId: Int): Drawable? =
        runCatching { appContext.getDrawable(resId) }.getOrNull()

    private fun dp(value: Int): Int = (value * density).roundToInt()

    private fun compactWidth(): Float = dp(COMPACT_WIDTH_DP) * settings.sizeScale

    private fun compactHeight(): Float = dp(COMPACT_HEIGHT_DP) * settings.sizeScale

    private fun expandedHeight(): Float =
        dp(EXPANDED_HEIGHT_DP) * settings.sizeScale

    private fun targetWidth(text: String, withIcon: Boolean, withWave: Boolean): Float {
        var width = dp(ROW_PADDING_DP) * 2f + title.paint.measureText(text)
        if (withIcon) width += dp(ICON_SIZE_DP) + dp(GAP_DP)
        if (withWave) width += dp(WAVE_WIDTH_DP) + dp(GAP_DP)
        val maxWidth = dp(MAX_WIDTH_DP) * settings.sizeScale
        val minWidth = compactWidth()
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
        const val ISLAND_STYLE_UNIFORM = "uniform"
        const val MIN_SIZE_PX = 2
        const val COMPACT_WIDTH_DP = 92
        const val COMPACT_HEIGHT_DP = 30
        const val EXPANDED_HEIGHT_DP = 50
        const val DOT_SIZE_DP = 16
        const val TORCH_SLIDER_WIDTH_DP = 140
        const val MENU_ROW_HEIGHT_DP = 36
        const val MENU_V_PADDING_DP = 8
        const val PROGRESS_WIDTH_DP = 56
        const val MAX_WIDTH_DP = 250
        const val EXPANDED_MIN_HEIGHT_DP = 100
        const val EXPANDED_MAX_HEIGHT_DP = 420
        const val EXPANDED_MIN_WIDTH_DP = 240
        const val EXPANDED_MAX_WIDTH_DP = 360
        const val MAX_ACTIONS = 3
        const val MAX_ELEMENTS = 6
        private val CONTENT_COLOR_ON_DARK: Int = 0xFFFFFFFF.toInt()
        private val CONTENT_COLOR_ON_LIGHT: Int = 0xFF14141A.toInt()
        const val ROW_PADDING_DP = 14
        const val ICON_SIZE_DP = 20
        const val WAVE_WIDTH_DP = 22
        const val GAP_DP = 8
        const val TAP_TIMEOUT_MS = 400L
        const val LONG_PRESS_TIMEOUT_MS = 500L
        const val PRESS_SCALE_X = 1.06f
        const val PRESS_SCALE_Y = 1.03f
        const val LEAN_FACTOR = 0.12f
        const val VELOCITY_STRETCH_PX_S = 1200f
        const val OVERSCAN_H_DP = 8
        const val OVERSCAN_V_DP = 4
        const val MAX_STRETCH = 0.16f
        const val MAX_SQUASH = 0.08f
    }
}
