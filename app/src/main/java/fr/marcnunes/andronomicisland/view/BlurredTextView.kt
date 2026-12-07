package fr.marcnunes.andronomicisland.view

import android.content.Context
import android.graphics.BlurMaskFilter
import android.graphics.RenderEffect
import android.graphics.Shader
import android.os.Build
import android.util.AttributeSet
import android.view.View
import androidx.appcompat.widget.AppCompatTextView

class BlurredTextView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : AppCompatTextView(context, attrs) {

    var blurRadiusPx: Float = 0f
        set(value) {
            field = value.coerceAtLeast(0f)
            applyBlur()
        }

    private fun applyBlur() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            setLayerType(View.LAYER_TYPE_HARDWARE, null)
            setRenderEffect(
                if (blurRadiusPx > 0f) {
                    RenderEffect.createBlurEffect(
                        blurRadiusPx,
                        blurRadiusPx,
                        Shader.TileMode.CLAMP
                    )
                } else {
                    null
                }
            )
        } else {
            setRenderEffect(null)
            if (blurRadiusPx > 0f) {
                setLayerType(View.LAYER_TYPE_SOFTWARE, null)
                paint.maskFilter = BlurMaskFilter(blurRadiusPx, BlurMaskFilter.Blur.NORMAL)
            } else {
                setLayerType(View.LAYER_TYPE_NONE, null)
                paint.maskFilter = null
            }
            invalidate()
        }
    }
}
