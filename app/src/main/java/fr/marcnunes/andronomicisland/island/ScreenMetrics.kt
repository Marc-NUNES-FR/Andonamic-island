package fr.marcnunes.andronomicisland.island

import android.content.Context
import android.graphics.Point
import android.graphics.Rect
import android.os.Build
import android.view.WindowManager

object ScreenMetrics {

    /**
     * Taille réelle de l'écran, encoche et zones système incluses —
     * l'espace que couvre réellement la fenêtre overlay.
     *
     * `resources.displayMetrics` d'une activité ou d'un service exclut en effet
     * les barres système et ne suit pas toujours la rotation ; les apps overlay
     * (Circle to Search, Dynamic Island…) passent par les WindowMetrics.
     */
    fun realBoundsPx(context: Context): Rect {
        val windowManager =
            context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            return windowManager.maximumWindowMetrics.bounds
        }
        @Suppress("DEPRECATION")
        val display = windowManager.defaultDisplay
        val point = Point()
        @Suppress("DEPRECATION")
        display.getRealSize(point)
        return Rect(0, 0, point.x, point.y)
    }
}
