package fr.marcnunes.andronomicisland.boot

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.core.content.ContextCompat
import fr.marcnunes.andronomicisland.island.IslandOverlayService
import fr.marcnunes.andronomicisland.settings.SettingsRepository

class BootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        val settings = SettingsRepository.get(context)
        if (!settings.autoStart || !settings.overlayEnabled) return
        if (!Settings.canDrawOverlays(context)) return
        ContextCompat.startForegroundService(
            context,
            Intent(context, IslandOverlayService::class.java)
        )
    }
}
