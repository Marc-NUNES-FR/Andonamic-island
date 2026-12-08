package fr.marcnunes.andronomicisland.island

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.PixelFormat
import android.os.Build
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowManager
import kotlin.math.abs
import kotlin.math.roundToInt

class IslandSideZones(
    context: Context,
    private val onGesture: (IslandGesture) -> Unit
) {

    private val appContext = context.applicationContext
    private val density = context.resources.displayMetrics.density
    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop
    private val swipeThreshold = touchSlop * 2f

    private val baseFlags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
        WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
        WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS

    private fun zoneParams(): WindowManager.LayoutParams =
        WindowManager.LayoutParams(
            (SIDE_WIDTH_DP * density).roundToInt(),
            1,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            baseFlags or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }

    private val leftParams = zoneParams()
    private val rightParams = zoneParams()
    private val leftView = View(appContext)
    private val rightView = View(appContext)
    private var attached = false

    init {
        leftView.setOnTouchListener(swipeListener(leftView))
        rightView.setOnTouchListener(swipeListener(rightView))
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun swipeListener(zone: View) = View.OnTouchListener { _, event ->
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                zone.tag = Pair(event.rawX, event.rawY)
                true
            }
            MotionEvent.ACTION_MOVE -> {
                val start = zone.tag as? Pair<Float, Float>
                if (start != null) {
                    val dx = event.rawX - start.first
                    val dy = event.rawY - start.second
                    if (abs(dx) >= swipeThreshold || abs(dy) >= swipeThreshold) {
                        zone.tag = null
                        onGesture(detectSwipe(dx, dy))
                    }
                }
                true
            }
            MotionEvent.ACTION_UP -> {
                zone.tag = null
                true
            }
            MotionEvent.ACTION_CANCEL -> {
                zone.tag = null
                true
            }
            else -> true
        }
    }

    private fun detectSwipe(dx: Float, dy: Float): IslandGesture =
        if (abs(dx) >= abs(dy)) {
            if (dx > 0f) IslandGesture.SwipeRight else IslandGesture.SwipeLeft
        } else {
            if (dy > 0f) IslandGesture.SwipeDown else IslandGesture.SwipeUp
        }

    fun ensureAttached() {
        if (attached) return
        val windowManager =
            appContext.getSystemService(Context.WINDOW_SERVICE) as WindowManager
        attached = runCatching {
            windowManager.addView(leftView, leftParams)
            windowManager.addView(rightView, rightParams)
        }.isSuccess
    }

    fun detach() {
        if (!attached) return
        val windowManager =
            appContext.getSystemService(Context.WINDOW_SERVICE) as WindowManager
        runCatching { windowManager.removeView(leftView) }
        runCatching { windowManager.removeView(rightView) }
        attached = false
    }

    fun setActive(active: Boolean) {
        val flags = if (active) {
            baseFlags
        } else {
            baseFlags or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
        }
        if (leftParams.flags != flags) {
            leftParams.flags = flags
            rightParams.flags = flags
            relayout()
        }
    }

    fun layout(
        windowWidth: Int,
        windowHeight: Int,
        overscanH: Int,
        overscanV: Int,
        xOffset: Int,
        yOffset: Int
    ) {
        if (!attached) return
        val stripWidth = (SIDE_WIDTH_DP * density).roundToInt()
        val extensionPx = (BOTTOM_EXTENSION_DP * density).roundToInt()
        val stripHeight = (windowHeight - 2 * overscanV)
            .coerceAtLeast((MIN_HEIGHT_DP * density).roundToInt()) + extensionPx
        val pillWidth = windowWidth - 2 * overscanH
        leftParams.x = xOffset - windowWidth / 2 + overscanH + stripWidth / 2
        rightParams.x = xOffset + windowWidth / 2 - overscanH - stripWidth / 2
        leftParams.y = yOffset + overscanV
        rightParams.y = yOffset + overscanV
        leftParams.width = stripWidth
        rightParams.width = stripWidth
        leftParams.height = stripHeight
        rightParams.height = stripHeight
        relayout()
    }

    private fun relayout() {
        if (!attached) return
        val windowManager =
            appContext.getSystemService(Context.WINDOW_SERVICE) as WindowManager
        runCatching { windowManager.updateViewLayout(leftView, leftParams) }
        runCatching { windowManager.updateViewLayout(rightView, rightParams) }
    }

    companion object {
        const val SIDE_WIDTH_DP = 32
        const val MIN_HEIGHT_DP = 10
        const val BOTTOM_EXTENSION_DP = 20
    }
}
