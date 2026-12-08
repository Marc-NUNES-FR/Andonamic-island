package fr.marcnunes.andronomicisland.system

import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioManager
import androidx.core.content.ContextCompat
import fr.marcnunes.andronomicisland.R
import fr.marcnunes.andronomicisland.island.IslandBus
import fr.marcnunes.andronomicisland.island.IslandContent
import fr.marcnunes.andronomicisland.island.IslandEvent
import fr.marcnunes.andronomicisland.island.SystemModeKind

class SystemModesWatcher(private val context: Context) {

    private val appContext = context.applicationContext
    private var registered = false
    private var lastDndEmitAt = 0L

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(receiverContext: Context, intent: Intent) {
            when (intent.action) {
                AudioManager.RINGER_MODE_CHANGED_ACTION -> {
                    when (intent.getIntExtra(AudioManager.EXTRA_RINGER_MODE, -1)) {
                        AudioManager.RINGER_MODE_SILENT,
                        AudioManager.RINGER_MODE_VIBRATE -> emit(SystemModeKind.SILENT, true)
                        AudioManager.RINGER_MODE_NORMAL -> emit(SystemModeKind.SILENT, false)
                    }
                }
                Intent.ACTION_AIRPLANE_MODE_CHANGED -> {
                    emit(SystemModeKind.AIRPLANE, intent.getBooleanExtra("state", false))
                }
            }
        }
    }

    fun onInterruptionFilterChanged(filter: Int) {
        lastDndEmitAt = System.currentTimeMillis()
        emit(SystemModeKind.DND, filter != NotificationManager.INTERRUPTION_FILTER_ALL)
    }

    private fun emit(kind: SystemModeKind, active: Boolean) {
        if (kind == SystemModeKind.SILENT &&
            System.currentTimeMillis() - lastDndEmitAt < DND_ECHO_WINDOW_MS
        ) {
            return
        }
        val label = appContext.getString(
            when (kind) {
                SystemModeKind.DND ->
                    if (active) R.string.system_dnd_on else R.string.system_dnd_off
                SystemModeKind.SILENT ->
                    if (active) R.string.system_silent_on else R.string.system_silent_off
                SystemModeKind.AIRPLANE ->
                    if (active) R.string.system_airplane_on else R.string.system_airplane_off
            }
        )
        IslandBus.post(
            IslandEvent.SystemModeChanged(
                IslandContent.SystemMode(kind = kind, label = label, active = active)
            )
        )
    }

    fun start() {
        if (registered) return
        val filter = IntentFilter().apply {
            addAction(AudioManager.RINGER_MODE_CHANGED_ACTION)
            addAction(Intent.ACTION_AIRPLANE_MODE_CHANGED)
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

    private companion object {
        const val DND_ECHO_WINDOW_MS = 2_000L
    }
}
