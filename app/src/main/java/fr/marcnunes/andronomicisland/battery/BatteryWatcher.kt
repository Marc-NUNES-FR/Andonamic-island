package fr.marcnunes.andronomicisland.battery

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import androidx.core.content.ContextCompat
import fr.marcnunes.andronomicisland.island.IslandBus
import fr.marcnunes.andronomicisland.island.IslandEvent

class BatteryWatcher(private val context: Context) {

    private val appContext = context.applicationContext
    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(receiverContext: Context, intent: Intent) {
            when (intent.action) {
                Intent.ACTION_POWER_CONNECTED -> {
                    val batteryManager =
                        receiverContext.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
                    val percent = batteryManager
                        ?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY) ?: -1
                    if (percent in 1..100) {
                        IslandBus.post(IslandEvent.Charging(percent))
                    }
                }
                Intent.ACTION_POWER_DISCONNECTED -> IslandBus.post(IslandEvent.Unplugged)
            }
        }
    }

    private var registered = false

    fun start() {
        if (registered) return
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_POWER_CONNECTED)
            addAction(Intent.ACTION_POWER_DISCONNECTED)
        }
        ContextCompat.registerReceiver(
            appContext,
            receiver,
            filter,
            ContextCompat.RECEIVER_NOT_EXPORTED
        )
        registered = true
    }

    fun stop() {
        if (!registered) return
        runCatching { appContext.unregisterReceiver(receiver) }
        registered = false
    }
}
