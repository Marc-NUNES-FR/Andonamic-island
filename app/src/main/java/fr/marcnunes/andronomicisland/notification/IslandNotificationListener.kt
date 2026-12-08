package fr.marcnunes.andronomicisland.notification

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import fr.marcnunes.andronomicisland.island.IslandBus
import fr.marcnunes.andronomicisland.system.SystemModesWatcher
import fr.marcnunes.andronomicisland.island.IslandContent
import fr.marcnunes.andronomicisland.island.IslandEvent
import fr.marcnunes.andronomicisland.settings.SettingsRepository

class IslandNotificationListener : NotificationListenerService() {

    private val systemModes = SystemModesWatcher(this)
    private var firstFilterCallback = true

    override fun onInterruptionFilterChanged(currentFilter: Int) {
        super.onInterruptionFilterChanged(currentFilter)
        if (firstFilterCallback) {
            firstFilterCallback = false
            return
        }
        systemModes.onInterruptionFilterChanged(currentFilter)
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        val settings = SettingsRepository.get(applicationContext)
        if (!settings.moduleNotifications) return
        if (sbn.packageName == packageName) return

        val notification = sbn.notification ?: return
        if (notification.flags and Notification.FLAG_ONGOING_EVENT != 0) return
        if (notification.flags and Notification.FLAG_GROUP_SUMMARY != 0) return

        val extras = notification.extras
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
        val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.trim().orEmpty()
        if (title.isEmpty() && text.isEmpty()) return

        val appLabel = runCatching {
            packageManager.getApplicationLabel(
                packageManager.getApplicationInfo(sbn.packageName, 0)
            ).toString()
        }.getOrDefault(sbn.packageName)

        val icon = runCatching {
            notification.smallIcon?.loadDrawable(this)
        }.getOrNull()

        IslandBus.post(
            IslandEvent.NotificationPosted(
                IslandContent.Notification(
                    pkg = sbn.packageName,
                    appLabel = appLabel,
                    title = title.ifEmpty { appLabel },
                    text = text,
                    icon = icon,
                    key = sbn.key
                )
            )
        )
    }
}
