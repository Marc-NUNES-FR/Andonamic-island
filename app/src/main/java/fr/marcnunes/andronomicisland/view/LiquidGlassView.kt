package fr.marcnunes.andronomicisland.view

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.util.AttributeSet
import android.view.View
import kotlin.math.max

class LiquidGlassView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {

    private var backdrop: Bitmap? = null
    private val srcRect = RectF(0f, 0f, 1f, 1f)

    private val backdropPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val sheenPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val bottomShadowPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG)

    private var sheenShader: LinearGradient? = null
    private var bottomShadowShader: LinearGradient? = null

    private var glowX = 0f
    private var glowY = 0f
    private var glowAlpha = 0f

    fun setBackdrop(
        bitmap: Bitmap?,
        leftFrac: Float,
        topFrac: Float,
        widthFrac: Float,
        heightFrac: Float
    ) {
        backdrop = bitmap
        srcRect.set(leftFrac, topFrac, leftFrac + widthFrac, topFrac + heightFrac)
        invalidate()
    }

    fun moveGlow(x: Float, y: Float) {
        glowX = x
        glowY = y
        if (glowAlpha <= 0f) glowAlpha = 0.55f
        updateGlowShader()
        invalidate()
    }

    fun fadeGlow() {
        glowAlpha = 0f
        glowPaint.shader = null
        invalidate()
    }

    private fun updateGlowShader() {
        val radius = max(width, height) * 0.75f
        glowPaint.shader = RadialGradient(
            glowX, glowY, radius.coerceAtLeast(1f),
            ((glowAlpha * 255f).toInt() shl 24) or 0x00FFFFFF,
            0x00FFFFFF,
            Shader.TileMode.CLAMP
        )
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        if (w <= 0 || h <= 0) return
        sheenShader = LinearGradient(
            0f, 0f, 0f, h * 0.5f,
            0x2EFFFFFF, 0x00FFFFFF,
            Shader.TileMode.CLAMP
        )
        bottomShadowShader = LinearGradient(
            0f, h * 0.55f, 0f, h.toFloat(),
            0x00000000, 0x2E000000,
            Shader.TileMode.CLAMP
        )
    }

    override fun onDraw(canvas: Canvas) {
        val bitmap = backdrop ?: return
        if (width <= 0 || height <= 0) return
        val bw = bitmap.width.toFloat()
        val bh = bitmap.height.toFloat()

        val src = RectF(
            srcRect.left * bw,
            srcRect.top * bh,
            srcRect.right * bw,
            srcRect.bottom * bh
        )
        val refraction = 1.35f
        val cx = src.centerX()
        val cy = src.centerY()
        val halfW = src.width() / 2f * refraction
        val halfH = src.height() / 2f * refraction
        src.set(cx - halfW, cy - halfH, cx + halfW, cy + halfH)
        if (src.left < 0f) src.offset(-src.left, 0f)
        if (src.top < 0f) src.offset(0f, -src.top)
        if (src.right > bw) src.offset(bw - src.right, 0f)
        if (src.bottom > bh) src.offset(0f, bh - src.bottom)

        val matrix = Matrix()
        matrix.setRectToRect(
            src,
            RectF(0f, 0f, width.toFloat(), height.toFloat()),
            Matrix.ScaleToFit.FILL
        )
        canvas.drawBitmap(bitmap, matrix, backdropPaint)

        sheenPaint.shader = sheenShader
        if (sheenShader != null) {
            canvas.drawRect(0f, 0f, width.toFloat(), height * 0.5f, sheenPaint)
        }
        bottomShadowPaint.shader = bottomShadowShader
        if (bottomShadowShader != null) {
            canvas.drawRect(0f, height * 0.55f, width.toFloat(), height.toFloat(), bottomShadowPaint)
        }

        if (glowAlpha > 0f && glowPaint.shader != null) {
            canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), glowPaint)
        }
    }
}
