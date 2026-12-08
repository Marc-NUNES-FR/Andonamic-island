package fr.marcnunes.andronomicisland.view

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.content.Context
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Color
import android.util.AttributeSet
import androidx.appcompat.widget.AppCompatTextView

/**
 * TextView dont le texte se met à jour caractère par caractère :
 * seuls les glyphes qui changent jouent la transition floue,
 * les caractères identiques restent nets.
 */
class MorphingTextView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : AppCompatTextView(context, attrs) {

    private class Glyph(var c: Char, var x: Float, var blur: Float, var alpha: Float)

    private var current: String = ""
    private var glyphs: List<Glyph> = emptyList()
    private var animator: ValueAnimator? = null
    private val blurMax: Float = 6f * resources.displayMetrics.density

    init {
        setLayerType(LAYER_TYPE_SOFTWARE, null)
    }

    fun setTextImmediate(newText: String) {
        animator?.cancel()
        current = newText
        text = newText
        glyphs = measure(newText)
        invalidate()
    }

    fun setTextAnimated(newText: String) {
        val old = current
        if (old == newText) return
        animator?.cancel()
        if (old.isEmpty() || old.length != newText.length) {
            swapWhole(newText)
            return
        }
        current = newText
        text = newText
        val target = measure(newText)
        val source = measure(old)
        val changed = BooleanArray(newText.length) { old[it] != newText[it] }
        glyphs = target.mapIndexed { i, g ->
            if (changed[i]) Glyph(old[i], source[i].x, 0f, 1f) else g
        }
        val anim = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 240L
            addUpdateListener { a ->
                val t = a.animatedValue as Float
                for (i in glyphs.indices) {
                    if (!changed[i]) continue
                    val g = glyphs[i]
                    if (t < 0.5f) {
                        val p = t / 0.5f
                        g.blur = blurMax * p
                        g.alpha = 1f - 0.65f * p
                        g.x = source[i].x + (target[i].x - source[i].x) * p
                    } else {
                        val p = (t - 0.5f) / 0.5f
                        g.c = newText[i]
                        g.x = target[i].x
                        g.blur = blurMax * (1f - p)
                        g.alpha = 0.35f + 0.65f * p
                    }
                }
                invalidate()
            }
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) {
                    glyphs = target
                    invalidate()
                }
            })
        }
        animator = anim
        anim.start()
    }

    private fun swapWhole(newText: String) {
        current = newText
        text = newText
        glyphs = measure(newText)
        val anim = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 240L
            addUpdateListener { a ->
                val t = a.animatedValue as Float
                val blur: Float
                val alpha: Float
                if (t < 0.5f) {
                    val p = t / 0.5f
                    blur = blurMax * p
                    alpha = 1f - 0.65f * p
                } else {
                    val p = (t - 0.5f) / 0.5f
                    blur = blurMax * (1f - p)
                    alpha = 0.35f + 0.65f * p
                }
                glyphs = glyphs.map { Glyph(it.c, it.x, blur, alpha) }
                invalidate()
            }
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) {
                    glyphs = glyphs.map { Glyph(it.c, it.x, 0f, 1f) }
                    invalidate()
                }
            })
        }
        animator = anim
        anim.start()
    }

    private fun measure(target: String): List<Glyph> {
        val out = ArrayList<Glyph>(target.length)
        var x = 0f
        for (c in target) {
            out.add(Glyph(c, x, 0f, 1f))
            x += paint.measureText(c.toString())
        }
        return out
    }

    override fun onDraw(canvas: Canvas) {
        if (glyphs.isEmpty()) {
            super.onDraw(canvas)
            return
        }
        val fm = paint.fontMetrics
        val baseline = height / 2f - (fm.ascent + fm.descent) / 2f
        val baseColor = currentTextColor
        paint.color = baseColor
        val baseAlpha = Color.alpha(baseColor)
        canvas.save()
        canvas.clipRect(0f, 0f, width.toFloat(), height.toFloat())
        for (g in glyphs) {
            if (g.alpha <= 0.01f) continue
            paint.alpha = (baseAlpha * g.alpha).toInt().coerceIn(0, 255)
            paint.maskFilter =
                if (g.blur > 0.5f) BlurMaskFilter(g.blur, BlurMaskFilter.Blur.NORMAL) else null
            canvas.drawText(g.c.toString(), g.x, baseline, paint)
        }
        paint.maskFilter = null
        paint.alpha = baseAlpha
        canvas.restore()
    }
}
