package fr.marcnunes.andronomicisland.view

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.util.AttributeSet
import android.view.ViewGroup
import android.view.View
import fr.marcnunes.andronomicisland.island.IslandShape
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * Élément décoratif de la vue étendue : carré, rectangle, rond ou étoile,
 * dimensionné et coloré par l'application cliente via l'API.
 */
class ShapeElementView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {

    var shape: IslandShape = IslandShape.CIRCLE
        private set

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val starPath = Path()

    fun configure(shape: IslandShape, color: Int, widthDp: Float, heightDp: Float) {
        this.shape = shape
        paint.color = color
        val d = resources.displayMetrics.density
        val w = (widthDp.coerceIn(2f, 120f) * d).toInt()
        val h = (heightDp.coerceIn(2f, 120f) * d).toInt()
        layoutParams = layoutParams ?: ViewGroup.LayoutParams(w, h)
        layoutParams.width = w
        layoutParams.height = h
        requestLayout()
    }

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        when (shape) {
            IslandShape.RECTANGLE -> canvas.drawRect(0f, 0f, w, h, paint)
            IslandShape.SQUARE -> {
                val s = min(w, h)
                val left = (w - s) / 2f
                val top = (h - s) / 2f
                canvas.drawRect(left, top, left + s, top + s, paint)
            }
            IslandShape.CIRCLE ->
                canvas.drawOval(0f, 0f, w, h, paint)
            IslandShape.STAR -> {
                starPath.reset()
                val cx = w / 2f
                val cy = h / 2f
                val outer = min(w, h) / 2f
                val inner = outer * 0.42f
                for (i in 0 until 10) {
                    val radius = if (i % 2 == 0) outer else inner
                    val angle = Math.PI / 2 + i * Math.PI / 5
                    val x = cx + (radius * cos(angle)).toFloat()
                    val y = cy - (radius * sin(angle)).toFloat()
                    if (i == 0) starPath.moveTo(x, y) else starPath.lineTo(x, y)
                }
                starPath.close()
                canvas.drawPath(starPath, paint)
            }
        }
    }
}
