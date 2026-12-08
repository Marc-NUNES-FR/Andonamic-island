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
    private var lastPostedPercent = -1
    private var lowBatteryAlerted = false

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(receiverContext: Context, intent: Intent) {
            when (intent.action) {
                Intent.ACTION_POWER_CONNECTED -> {
                    val batteryManager =
                        receiverContext.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
                    val percent = batteryManager
                        ?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY) ?: -1
                    if (percent in 1..100) {
                        lastPostedPercent = percent
                        IslandBus.post(IslandEvent.Charging(percent))
                    }
                }
                Intent.ACTION_BATTERY_CHANGED -> {
                    val plugged = intent.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0)
                    val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
                    val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
                    if (level >= 0 && scale > 0) {
                        val percent = level * 100 / scale
                        if (percent in 1..100) {
                            if (plugged != 0) {
                                lowBatteryAlerted = false
                                if (percent != lastPostedPercent) {
                                    lastPostedPercent = percent
                                    IslandBus.post(IslandEvent.Charging(percent))
                                }
                            } else {
                                if (percent >= LOW_BATTERY_RESET_PERCENT) {
                                    lowBatteryAlerted = false
                                } else if (percent <= LOW_BATTERY_PERCENT && !lowBatteryAlerted) {
                                    lowBatteryAlerted = true
                                    IslandBus.post(IslandEvent.LowBattery(percent))
                                }
                            }
                        }
                    }
                }
                Intent.ACTION_POWER_DISCONNECTED -> {
                    lastPostedPercent = -1
                    IslandBus.post(IslandEvent.Unplugged)
                }
            }
        }
    }

    private var registered = false

    private companion object {
        const val LOW_BATTERY_PERCENT = 15
        const val LOW_BATTERY_RESET_PERCENT = 20
    }

    fun start() {
        if (registered) return
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_POWER_CONNECTED)
            addAction(Intent.ACTION_POWER_DISCONNECTED)
            addAction(Intent.ACTION_BATTERY_CHANGED)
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
