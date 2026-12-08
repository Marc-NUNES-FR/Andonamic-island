package fr.marcnunes.andronomicisland.view

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.util.AttributeSet
import android.view.View
import android.view.animation.LinearInterpolator
import kotlin.math.sin

class WaveView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        strokeCap = Paint.Cap.ROUND
        strokeWidth = resources.displayMetrics.density * 2.5f
    }

    private val barCount = 4
    private var phase = 0.0
    private var animator: ValueAnimator? = null

    fun start() {
        if (animator?.isRunning == true) return
        animator = ValueAnimator.ofFloat(0f, (2.0 * Math.PI).toFloat()).apply {
            duration = 900L
            repeatCount = ValueAnimator.INFINITE
            interpolator = LinearInterpolator()
            addUpdateListener { animation ->
                phase = (animation.animatedValue as Float).toDouble()
                invalidate()
            }
            start()
        }
    }

    fun setWaveColor(color: Int) {
        paint.color = color
        invalidate()
    }

    fun stop() {
        animator?.cancel()
        animator = null
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val step = width / (barCount + 1).toFloat()
        val minBarHeight = height * 0.3f
        val maxBarHeight = height * 0.95f
        for (i in 0 until barCount) {
            val factor = (sin(phase + i * 0.9) + 1.0) / 2.0
            val barHeight = minBarHeight + (maxBarHeight - minBarHeight) * factor.toFloat()
            val x = step * (i + 1)
            canvas.drawLine(
                x,
                height / 2f - barHeight / 2f,
                x,
                height / 2f + barHeight / 2f,
                paint
            )
        }
    }

    override fun onDetachedFromWindow() {
        stop()
        super.onDetachedFromWindow()
    }
}
