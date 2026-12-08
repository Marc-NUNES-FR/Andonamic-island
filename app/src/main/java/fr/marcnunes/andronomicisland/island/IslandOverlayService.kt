package fr.marcnunes.andronomicisland.island

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.app.WallpaperManager
import android.graphics.Bitmap
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.SystemClock
import android.view.WindowManager
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.toBitmap
import fr.marcnunes.andronomicisland.MainActivity
import fr.marcnunes.andronomicisland.api.IslandApi
import fr.marcnunes.andronomicisland.R
import fr.marcnunes.andronomicisland.battery.BatteryWatcher
import fr.marcnunes.andronomicisland.media.MediaSessionWatcher
import fr.marcnunes.andronomicisland.settings.SettingsRepository
import fr.marcnunes.andronomicisland.system.SystemModesWatcher
import fr.marcnunes.andronomicisland.torch.TorchWatcher
import fr.marcnunes.andronomicisland.timer.TimerRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.random.Random

class IslandOverlayService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var settings: SettingsRepository
    private var controller: IslandViewController? = null
    private var miniIsland: MiniIslandViewController? = null
    private var mediaWatcher: MediaSessionWatcher? = null
    private var batteryWatcher: BatteryWatcher? = null

    private var music: IslandContent.Music? = null
    private var lastNotification: IslandContent.Notification? = null
    private var lastNotificationAt = 0L
    private val apiSessions = LinkedHashMap<String, IslandContent.Notification>()
    private val apiSessionExpiry = HashMap<String, Long>()
    private var expandedApiSessionKey: String? = null
    private var sessionTickerJob: Job? = null
    private var lastNotificationDisplayMs = NOTIFICATION_DISPLAY_MS
    private var battery: IslandContent.Battery? = null
    private var timeoutJob: Job? = null
    private var finishedResetJob: Job? = null
    private var pinnedModuleIndex: Int? = null
    private var clockJob: Job? = null
    private var testResetJob: Job? = null
    private var controllerReady = false
    private var dotMode = false
    private var testMenuMode = false
    private var dismissedMiniKey: String? = null
    private var miniRequested = false
    private var systemMode: IslandContent.SystemMode? = null
    private var systemModeJob: Job? = null
    private var batteryAlertJob: Job? = null
    private var torch: IslandContent.Torch? = null
    private var torchLevel = 1
    private var systemModesWatcher: SystemModesWatcher? = null
    private var torchWatcher: TorchWatcher? = null
    private var tapCount = 0
    private var tapSettleJob: Job? = null

    private var lastContent: IslandContent = IslandContent.Hidden

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        settings = SettingsRepository.get(this)
        TimerRepository.attach(this)
        startForegroundCompat()

        val windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        controller = IslandViewController(
            context = this,
            windowManager = windowManager,
            settings = settings,
            onGesture = ::handleGesture,
            onTestOption = ::onTestOptionPicked,
            onTorchLevel = ::onTorchLevelChanged,
            onApiAction = ::onApiAction
        )
        miniIsland = MiniIslandViewController(
            context = this,
            windowManager = windowManager,
            settings = settings,
            onClick = ::openCurrentNotificationApp,
            onDismiss = ::dismissMiniIsland
        )

        mediaWatcher = MediaSessionWatcher(this).also { it.start() }
        batteryWatcher = BatteryWatcher(this).also { it.start() }
        systemModesWatcher = SystemModesWatcher(this).also { it.start() }
        torchWatcher = TorchWatcher(this).also { it.start() }

        serviceScope.launch {
            IslandBus.events.collect { onEvent(it) }
        }
        serviceScope.launch {
            combine(TimerRepository.state, TimerRepository.remainingMs) { state, remaining ->
                Pair(state, remaining)
            }.collect { onTimerChanged() }
        }
        serviceScope.launch {
            settings.changes.collect {
                controller?.applySettings()
                miniIsland?.applySettings()
                syncClockTicker()
                refreshAdaptiveTheme()
                recompute()
            }
        }
        syncClockTicker()
        refreshAdaptiveTheme()
        serviceScope.launch {
            delay(START_DELAY_MS)
            controllerReady = true
            recompute()
        }
        recompute()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopSelf()
            return START_NOT_STICKY
        }
        return START_STICKY
    }

    override fun onDestroy() {
        mediaWatcher?.stop()
        batteryWatcher?.stop()
        systemModesWatcher?.stop()
        torchWatcher?.stop()
        systemModeJob?.cancel()
        systemModeJob = null
        batteryAlertJob?.cancel()
        batteryAlertJob = null
        clockJob?.cancel()
        clockJob = null
        testResetJob?.cancel()
        testResetJob = null
        tapSettleJob?.cancel()
        tapSettleJob = null
        testResetJob?.cancel()
        testResetJob = null
        miniIsland?.detach()
        controller?.detach()
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun syncClockTicker() {
        if (settings.moduleClock && clockJob == null) {
            clockJob = serviceScope.launch {
                while (isActive) {
                    delay(1_000L)
                    if (settings.moduleClock) recompute()
                }
            }
        } else if (!settings.moduleClock && clockJob != null) {
            clockJob?.cancel()
            clockJob = null
        }
    }

    private var wallpaperBitmap: Bitmap? = null

    private fun refreshAdaptiveTheme() {
        serviceScope.launch(Dispatchers.IO) {
            val isDark = sampleWallpaperIsDark()
            withContext(Dispatchers.Main) {
                controller?.setAdaptiveTheme(isDark)
                controller?.setWallpaperBackdrop(wallpaperBitmap)
                miniIsland?.setAdaptiveTheme(isDark)
            }
        }
    }

    private fun sampleWallpaperIsDark(): Boolean = runCatching {
        val drawable = WallpaperManager.getInstance(this).drawable
            ?: return true
        val bitmap = drawable.toBitmap(64, 128)
        wallpaperBitmap = bitmap
        val bounds = ScreenMetrics.realBoundsPx(this)
        val screenW = bounds.width().toFloat().coerceAtLeast(1f)
        val screenH = bounds.height().toFloat().coerceAtLeast(1f)
        val density = resources.displayMetrics.density
        val scale = settings.sizeScale
        val halfWidthDp = 125f * scale * density
        val left = (screenW / 2f - halfWidthDp).coerceIn(0f, screenW)
        val right = (screenW / 2f + halfWidthDp).coerceIn(0f, screenW)
        val top = (settings.verticalOffsetDp * density).coerceAtLeast(0f)
            .coerceAtMost(screenH)
        val bottom = (top + 50f * scale * density).coerceAtMost(screenH)

        var total = 0f
        var count = 0
        val xStart = (left / screenW * bitmap.width).toInt()
            .coerceIn(0, bitmap.width - 1)
        val xEnd = (right / screenW * bitmap.width).toInt()
            .coerceIn(xStart + 1, bitmap.width)
        val yStart = (top / screenH * bitmap.height).toInt()
            .coerceIn(0, bitmap.height - 1)
        val yEnd = (bottom / screenH * bitmap.height).toInt()
            .coerceIn(yStart + 1, bitmap.height)
        for (y in yStart until yEnd) {
            for (x in xStart until xEnd) {
                val pixel = bitmap.getPixel(x, y)
                val r = (pixel shr 16) and 0xFF
                val g = (pixel shr 8) and 0xFF
                val b = pixel and 0xFF
                total += (0.2126f * r + 0.7152f * g + 0.0722f * b) / 255f
                count++
            }
        }
        if (count == 0) true else total / count < 0.55f
    }.getOrDefault(true)

    private fun clockText(): String =
        SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date())

    private fun onEvent(event: IslandEvent) {
        when (event) {
            is IslandEvent.NotificationPosted -> {
                if (!settings.moduleNotifications) return
                pinnedModuleIndex = null
                testMenuMode = false
                dismissedMiniKey = null
                miniRequested = false
                lastNotification = event.content
                lastNotificationAt = SystemClock.elapsedRealtime()
                lastNotificationDisplayMs = NOTIFICATION_DISPLAY_MS
                scheduleTimeout(NOTIFICATION_DISPLAY_MS)
            }
            is IslandEvent.ApiShow -> {
                if (!settings.moduleNotifications) return
                val key = event.content.key
                if (key.startsWith(API_SESSION_KEY_PREFIX)) {
                    val sessionId = key.removePrefix(API_SESSION_KEY_PREFIX)
                    val isNew = !apiSessions.containsKey(sessionId)
                    apiSessions.remove(sessionId)
                    apiSessions[sessionId] = event.content
                    apiSessionExpiry[sessionId] =
                        SystemClock.elapsedRealtime() + event.durationMs
                    startSessionTicker()
                    if (isNew) {
                        pinnedModuleIndex = null
                        testMenuMode = false
                        miniRequested = false
                        if (settings.apiPopExpanded && event.content.hasExpandedData) {
                            expandedApiSessionKey = event.content.key
                        }
                    }
                    recompute()
                } else {
                    pinnedModuleIndex = null
                    testMenuMode = false
                    dismissedMiniKey = null
                    miniRequested = false
                    lastNotification = event.content
                    lastNotificationAt = SystemClock.elapsedRealtime()
                    lastNotificationDisplayMs = event.durationMs
                    scheduleTimeout(event.durationMs)
                }
            }
            is IslandEvent.SystemModeChanged -> {
                if (!settings.moduleSystemModes) return
                pinnedModuleIndex = null
                testMenuMode = false
                systemMode = event.content
                systemModeJob?.cancel()
                systemModeJob = serviceScope.launch {
                    delay(SYSTEM_MODE_DISPLAY_MS)
                    systemMode = null
                    recompute()
                }
                recompute()
            }
            is IslandEvent.LowBattery -> {
                if (!settings.moduleBattery) return
                pinnedModuleIndex = null
                battery = IslandContent.Battery(
                    percent = event.percent,
                    charging = false,
                    alert = true
                )
                batteryAlertJob?.cancel()
                batteryAlertJob = serviceScope.launch {
                    delay(BATTERY_ALERT_DISPLAY_MS)
                    if (battery?.alert == true) {
                        battery = null
                        recompute()
                    }
                }
                recompute()
            }
            is IslandEvent.TorchChanged -> {
                if (!settings.moduleTorch) return
                pinnedModuleIndex = null
                torch = if (event.on) {
                    IslandContent.Torch(
                        on = true,
                        level = torchLevel.coerceAtLeast(1),
                        maxLevel = torchWatcher?.maxLevel ?: 1
                    )
                } else {
                    null
                }
                recompute()
            }
            is IslandEvent.MusicChanged -> {
                music = event.content?.takeIf { settings.moduleMusic }
            }
            is IslandEvent.Charging -> {
                if (!settings.moduleBattery) return
                pinnedModuleIndex = null
                testMenuMode = false
                battery = IslandContent.Battery(percent = event.percent, charging = true)
            }
            IslandEvent.Unplugged -> {
                battery = null
            }
            IslandEvent.TestNotification -> showTestNotification()
            IslandEvent.TestMusic -> showTestMusic()
            IslandEvent.TestTimer -> startTestTimer()
            IslandEvent.TestBattery -> showTestBattery()
            IslandEvent.ShowTestMenu -> {
                testMenuMode = true
                scheduleTestReset(TEST_DISPLAY_MS) {
                    if (testMenuMode) testMenuMode = false
                }
            }
        }
        recompute()
    }

    private fun onTestOptionPicked(index: Int) {
        testMenuMode = false
        if (index == -1) {
            recompute()
            return
        }
        when (index) {
            0 -> showTestNotification()
            1 -> showTestMusic()
            2 -> startTestTimer()
            3 -> showTestBattery()
            4 -> {
                showTestNotification()
                miniRequested = true
                dismissedMiniKey = null
            }
        }
        recompute()
    }

    private fun showTestNotification() {
        val app = randomFrom(R.array.test_app_labels)
        lastNotification = IslandContent.Notification(
            pkg = packageName,
            appLabel = app,
            title = app,
            text = randomFrom(R.array.test_messages),
            icon = null,
            key = "test-${System.currentTimeMillis()}"
        )
        lastNotificationAt = SystemClock.elapsedRealtime()
        scheduleTimeout(NOTIFICATION_DISPLAY_MS)
        scheduleTestReset(TEST_DISPLAY_MS) {
            if (lastNotification?.key?.startsWith("test-") == true) {
                lastNotification = null
                lastNotificationAt = 0L
            }
        }
    }

    private fun showTestMusic() {
        music = IslandContent.Music(
            pkg = packageName,
            title = randomFrom(R.array.test_music_titles),
            artist = randomFrom(R.array.test_music_artists),
            art = null
        )
        scheduleTestReset(TEST_DISPLAY_MS) {
            if (music?.pkg == packageName) music = null
        }
    }

    private fun startTestTimer() {
        TimerRepository.start(30_000L)
    }

    private fun showTestBattery() {
        battery = IslandContent.Battery(
            percent = Random.nextInt(60, 101),
            charging = true
        )
        scheduleTestReset(TEST_DISPLAY_MS) { battery = null }
    }

    private fun onTimerChanged() {
        if (TimerRepository.state.value is TimerRepository.State.Finished &&
            finishedResetJob == null
        ) {
            finishedResetJob = serviceScope.launch {
                delay(FINISHED_DISPLAY_MS)
                finishedResetJob = null
                if (TimerRepository.state.value is TimerRepository.State.Finished) {
                    TimerRepository.reset()
                }
            }
        }
        recompute()
    }

    private fun recompute() {
        if (!controllerReady) return
        val now = SystemClock.elapsedRealtime()
        dropExpiredSessions(now)
        val timerState = TimerRepository.state.value
        val timerActive = settings.moduleTimer && timerState !is TimerRepository.State.Idle
        val activeSession = apiSessions.values.lastOrNull()
        val content: IslandContent = when {
            testMenuMode -> IslandContent.TestMenu
            dotMode -> IslandContent.Dot
            systemMode != null -> systemMode!!
            torch != null -> torch!!
            pinnedModuleIndex != null -> pinnedModule()
            timerActive -> IslandContent.Countdown(
                remainingMs = TimerRepository.remainingMs.value,
                finished = timerState is TimerRepository.State.Finished
            )
            music != null -> music!!
            activeSession != null -> activeSession
            lastNotification != null && now - lastNotificationAt < lastNotificationDisplayMs ->
                lastNotification!!
            battery != null && settings.moduleBattery -> battery!!
            settings.moduleClock -> IslandContent.Clock(clockText())
            settings.alwaysShowPill -> IslandContent.Idle
            else -> IslandContent.Hidden
        }
        lastContent = content
        controller?.setExpandedMode(
            content is IslandContent.Notification &&
                content.key == expandedApiSessionKey
        )
        controller?.show(content)
        updateMiniIsland(content)
    }

    private fun updateMiniIsland(content: IslandContent) {
        val mini = miniIsland ?: return
        val showMini = (settings.miniIslandEnabled || miniRequested) &&
            content is IslandContent.Notification &&
            content.key != dismissedMiniKey
        if (showMini) {
            val notification = content as IslandContent.Notification
            mini.show(
                titleText = notification.title,
                contentText = notification.text.ifEmpty { notification.appLabel }
            )
        } else {
            mini.hide()
        }
        controller?.setMiniIslandShown(showMini)
    }

    private fun onTorchLevelChanged(level: Int) {
        torchLevel = level
        val watcher = torchWatcher ?: return
        torch = if (level <= 0) {
            watcher.setLevel(0)
            null
        } else {
            IslandContent.Torch(on = true, level = level, maxLevel = watcher.maxLevel)
        }
        if (level > 0) watcher.setLevel(level)
        recompute()
    }

    private fun expandMiniIsland() {
        if (lastContent !is IslandContent.Notification) return
        miniRequested = true
        dismissedMiniKey = null
        recompute()
    }

    private fun dismissMiniIsland() {
        (lastContent as? IslandContent.Notification)?.let { dismissedMiniKey = it.key }
        miniIsland?.hide()
    }

    private fun openCurrentNotificationApp() {
        val content = lastNotification ?: return
        val launch = packageManager.getLaunchIntentForPackage(content.pkg) ?: return
        launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        startActivity(launch)
    }

    private fun scheduleTimeout(durationMs: Long) {
        timeoutJob?.cancel()
        timeoutJob = serviceScope.launch {
            delay(durationMs)
            recompute()
        }
    }

    private fun handleGesture(gesture: IslandGesture) {
        if (dotMode) {
            when (gesture) {
                IslandGesture.Tap -> registerTap()
                IslandGesture.SwipeDown -> exitDotMode()
                else -> Unit
            }
            return
        }
        val currentNotification = lastContent as? IslandContent.Notification
        val apiSessionKey = currentNotification?.key
            ?.takeIf { it.startsWith(API_SESSION_KEY_PREFIX) && it == expandedApiSessionKey }
        when (gesture) {
            IslandGesture.Tap -> {
                if (apiSessionKey == null) openLinkedApp(lastContent)
            }
            IslandGesture.LongPress -> expandMiniIsland()
            IslandGesture.SwipeRight -> {
                val modules = availableModules()
                if (modules.isNotEmpty()) {
                    val start = pinnedModuleIndex
                        ?: modules.indexOf(lastContent).coerceAtLeast(-1)
                    pinnedModuleIndex = start + 1
                    recompute()
                }
            }
            IslandGesture.SwipeLeft -> {
                val modules = availableModules()
                if (modules.isNotEmpty()) {
                    val start = pinnedModuleIndex
                        ?: modules.indexOf(lastContent).coerceAtLeast(0)
                    pinnedModuleIndex = start - 1
                    recompute()
                }
            }
            IslandGesture.SwipeUp -> {
                if (apiSessionKey != null) {
                    expandedApiSessionKey = null
                    recompute()
                } else {
                    enterDotMode()
                }
            }
            IslandGesture.SwipeDown -> {
                if (currentNotification?.hasExpandedData == true &&
                    apiSessionKey == null &&
                    currentNotification.key.startsWith(API_SESSION_KEY_PREFIX)
                ) {
                    expandedApiSessionKey = currentNotification.key
                    recompute()
                } else {
                    openLinkedApp(lastContent)
                }
            }
        }
    }

    private fun onApiAction(key: String, actionIndex: Int) {
        val content = apiSessions[key.removePrefix(API_SESSION_KEY_PREFIX)] ?: return
        if (content.pkg.isEmpty()) return
        val label = content.actions.getOrNull(actionIndex) ?: return
        val intent = Intent(IslandApi.ACTION_ISLAND_ACTION).apply {
            setPackage(content.pkg)
            putExtra(IslandApi.EXTRA_ACTION_SESSION, key.removePrefix(API_SESSION_KEY_PREFIX))
            putExtra(IslandApi.EXTRA_ACTION_INDEX, actionIndex)
            putExtra(IslandApi.EXTRA_ACTION_LABEL, label)
        }
        runCatching { sendBroadcast(intent) }
    }

    private fun enterDotMode() {
        dotMode = true
        pinnedModuleIndex = null
        testMenuMode = false
        recompute()
    }

    private fun exitDotMode() {
        dotMode = false
        pinnedModuleIndex = null
        recompute()
    }

    private fun registerTap() {
        tapCount++
        tapSettleJob?.cancel()
        tapSettleJob = serviceScope.launch {
            delay(MULTI_TAP_WINDOW_MS)
            val count = tapCount
            tapCount = 0
            onTapSettled(count)
        }
    }

    private fun onTapSettled(count: Int) {
        if (dotMode && count >= 2) {
            exitDotMode()
        }
    }

    private fun dropExpiredSessions(now: Long) {
        val expired = apiSessionExpiry.filterValues { it <= now }.keys.toList()
        if (expired.isEmpty()) return
        expired.forEach { sessionId ->
            apiSessions.remove(sessionId)
            apiSessionExpiry.remove(sessionId)
            if (API_SESSION_KEY_PREFIX + sessionId == expandedApiSessionKey) {
                expandedApiSessionKey = null
            }
        }
        recompute()
    }

    private fun startSessionTicker() {
        if (sessionTickerJob?.isActive == true) return
        sessionTickerJob = serviceScope.launch {
            while (apiSessions.isNotEmpty()) {
                delay(500L)
                dropExpiredSessions(SystemClock.elapsedRealtime())
            }
        }
    }

    private fun availableModules(): List<IslandContent> {
        val modules = mutableListOf<IslandContent>()
        lastNotification?.let { modules.add(it) }
        modules.addAll(apiSessions.values.reversed())
        music?.let { modules.add(it) }
        val timerState = TimerRepository.state.value
        if (settings.moduleTimer && timerState !is TimerRepository.State.Idle) {
            modules.add(
                IslandContent.Countdown(
                    remainingMs = TimerRepository.remainingMs.value,
                    finished = timerState is TimerRepository.State.Finished
                )
            )
        }
        if (battery != null && settings.moduleBattery) battery?.let { modules.add(it) }
        if (settings.moduleClock) modules.add(IslandContent.Clock(clockText()))
        return modules
    }

    private fun pinnedModule(): IslandContent {
        val modules = availableModules()
        if (modules.isEmpty()) {
            pinnedModuleIndex = null
            return IslandContent.Hidden
        }
        return modules[Math.floorMod(pinnedModuleIndex!!, modules.size)]
    }

    private fun openLinkedApp(content: IslandContent) {
        val pkg = when (content) {
            is IslandContent.Notification -> content.pkg
            is IslandContent.Music -> content.pkg
            else -> return
        }
        val launch = packageManager.getLaunchIntentForPackage(pkg) ?: return
        launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        startActivity(launch)
    }

    private fun scheduleTestReset(delayMs: Long, reset: () -> Unit) {
        testResetJob?.cancel()
        testResetJob = serviceScope.launch {
            delay(delayMs)
            reset()
            recompute()
        }
    }

    private fun randomFrom(resId: Int): String =
        resources.getStringArray(resId).random()

    private fun startForegroundCompat() {
        val manager = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        manager.createNotificationChannel(
            NotificationChannel(
                SERVICE_CHANNEL_ID,
                getString(R.string.notif_channel_service),
                NotificationManager.IMPORTANCE_LOW
            )
        )
        val stopIntent = PendingIntent.getService(
            this,
            0,
            Intent(this, IslandOverlayService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val contentIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(this, SERVICE_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_island)
            .setContentTitle(getString(R.string.notif_service_title))
            .setContentText(getString(R.string.notif_service_text))
            .setOngoing(true)
            .setContentIntent(contentIntent)
            .addAction(0, getString(R.string.action_stop), stopIntent)
            .build()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                SERVICE_NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(SERVICE_NOTIFICATION_ID, notification)
        }
    }

    companion object {
        private const val SERVICE_CHANNEL_ID = "andronomic_service"
        private const val SERVICE_NOTIFICATION_ID = 42
        private const val ACTION_STOP = "fr.marcnunes.andronomicisland.action.STOP"
        private const val NOTIFICATION_DISPLAY_MS = 5_000L
        private const val API_SESSION_KEY_PREFIX = "api:"

        private const val FINISHED_DISPLAY_MS = 10_000L
        private const val MULTI_TAP_WINDOW_MS = 400L
        private const val TEST_DISPLAY_MS = 15_000L
        private const val SYSTEM_MODE_DISPLAY_MS = 3_500L
        private const val BATTERY_ALERT_DISPLAY_MS = 3_500L
        private const val START_DELAY_MS = 10_000L
        const val MIN_VERTICAL_OFFSET_DP = -20
        const val MAX_VERTICAL_OFFSET_DP = 400

        fun start(context: Context) {
            ContextCompat.startForegroundService(
                context,
                Intent(context, IslandOverlayService::class.java)
            )
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, IslandOverlayService::class.java))
        }
    }
}
