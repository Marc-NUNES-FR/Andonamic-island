package fr.marcnunes.andronomicisland

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.View
import android.widget.Button
import android.widget.CompoundButton
import android.widget.LinearLayout
import android.widget.NumberPicker
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.SeekBar
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.google.android.material.switchmaterial.SwitchMaterial
import fr.marcnunes.andronomicisland.island.IslandBus
import fr.marcnunes.andronomicisland.island.IslandEvent
import fr.marcnunes.andronomicisland.island.IslandOverlayService
import fr.marcnunes.andronomicisland.island.ScreenMetrics
import fr.marcnunes.andronomicisland.settings.SettingsRepository
import fr.marcnunes.andronomicisland.timer.TimerRepository
import kotlinx.coroutines.launch

class MainActivity : AppCompatActivity() {

    private lateinit var settings: SettingsRepository

    private lateinit var textOverlayStatus: TextView
    private lateinit var textListenerStatus: TextView
    private lateinit var textNotificationsStatus: TextView
    private lateinit var btnOverlay: Button
    private lateinit var btnListener: Button
    private lateinit var btnNotifications: Button
    private lateinit var switchService: SwitchMaterial
    private lateinit var switchAlways: SwitchMaterial
    private lateinit var seekOffset: SeekBar
    private lateinit var textOffsetValue: TextView
    private lateinit var seekHorizontal: SeekBar
    private lateinit var textHorizontalValue: TextView
    private lateinit var seekSize: SeekBar
    private lateinit var textSizeValue: TextView
    private lateinit var switchModuleNotifications: SwitchMaterial
    private lateinit var switchModuleMusic: SwitchMaterial
    private lateinit var switchModuleTimer: SwitchMaterial
    private lateinit var switchModuleBattery: SwitchMaterial
    private lateinit var switchModuleClock: SwitchMaterial
    private lateinit var switchModuleSystem: SwitchMaterial
    private lateinit var switchModuleTorch: SwitchMaterial
    private lateinit var switchApiPopExpanded: SwitchMaterial
    private lateinit var radioGroupIslandStyle: RadioGroup
    private lateinit var radioStyleGlass: RadioButton
    private lateinit var radioStyleUniform: RadioButton
    private lateinit var accentColorsRow: LinearLayout
    private lateinit var switchMiniIsland: SwitchMaterial
    private lateinit var switchMiniBlurEnabled: SwitchMaterial
    private lateinit var seekMiniBlur: SeekBar
    private lateinit var textMiniBlurValue: TextView
    private lateinit var pickerMinutes: NumberPicker
    private lateinit var pickerSeconds: NumberPicker
    private lateinit var btnTimerToggle: Button
    private lateinit var btnTimerReset: Button
    private lateinit var btnTestIsland: Button
    private lateinit var btnStopService: Button

    private var suppressSwitchCallback = false

    private val serviceSwitchListener = CompoundButton.OnCheckedChangeListener { _, checked ->
        if (suppressSwitchCallback) return@OnCheckedChangeListener
        if (checked) {
            if (Settings.canDrawOverlays(this)) {
                settings.overlayEnabled = true
                IslandOverlayService.start(this)
            } else {
                setServiceSwitchSilently(false)
                startActivity(
                    Intent(
                        Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        Uri.parse("package:$packageName")
                    )
                )
            }
        } else {
            settings.overlayEnabled = false
            IslandOverlayService.stop(this)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        settings = SettingsRepository.get(this)
        setContentView(R.layout.activity_main)
        bindViews()
        setupPermissionsUi()
        setupSettingsUi()
        setupTimerUi()
        setupTestUi()
        requestNotificationPermissionIfNeeded()
        observeTimerState()
    }

    override fun onResume() {
        super.onResume()
        refreshPermissionStatus()
        setServiceSwitchSilently(settings.overlayEnabled)
    }

    private fun bindViews() {
        textOverlayStatus = findViewById(R.id.text_overlay_status)
        textListenerStatus = findViewById(R.id.text_listener_status)
        textNotificationsStatus = findViewById(R.id.text_notifications_status)
        btnOverlay = findViewById(R.id.btn_overlay_permission)
        btnListener = findViewById(R.id.btn_listener_permission)
        btnNotifications = findViewById(R.id.btn_notifications_permission)
        switchService = findViewById(R.id.switch_service)
        switchAlways = findViewById(R.id.switch_always_visible)
        seekOffset = findViewById(R.id.seek_offset)
        textOffsetValue = findViewById(R.id.text_offset_value)
        seekHorizontal = findViewById(R.id.seek_horizontal)
        textHorizontalValue = findViewById(R.id.text_horizontal_value)
        seekSize = findViewById(R.id.seek_size)
        textSizeValue = findViewById(R.id.text_size_value)
        switchModuleNotifications = findViewById(R.id.switch_module_notifications)
        switchModuleMusic = findViewById(R.id.switch_module_music)
        switchModuleTimer = findViewById(R.id.switch_module_timer)
        switchModuleBattery = findViewById(R.id.switch_module_battery)
        switchModuleClock = findViewById(R.id.switch_module_clock)
        switchModuleSystem = findViewById(R.id.switch_module_system)
        switchModuleTorch = findViewById(R.id.switch_module_torch)
        switchApiPopExpanded = findViewById(R.id.switch_api_pop_expanded)
        radioGroupIslandStyle = findViewById(R.id.radio_group_island_style)
        radioStyleGlass = findViewById(R.id.radio_style_glass)
        radioStyleUniform = findViewById(R.id.radio_style_uniform)
        accentColorsRow = findViewById(R.id.ll_accent_colors)
        switchMiniIsland = findViewById(R.id.switch_mini_island)
        switchMiniBlurEnabled = findViewById(R.id.switch_mini_blur_enabled)
        seekMiniBlur = findViewById(R.id.seek_mini_blur)
        textMiniBlurValue = findViewById(R.id.text_mini_blur_value)
        pickerMinutes = findViewById(R.id.picker_minutes)
        pickerSeconds = findViewById(R.id.picker_seconds)
        btnTimerToggle = findViewById(R.id.btn_timer_toggle)
        btnTimerReset = findViewById(R.id.btn_timer_reset)
        btnTestIsland = findViewById(R.id.btn_test_island)
        btnStopService = findViewById(R.id.btn_stop_service)
    }

    private fun setupPermissionsUi() {
        btnOverlay.setOnClickListener {
            startActivity(
                Intent(
                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:$packageName")
                )
            )
        }
        btnListener.setOnClickListener {
            startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
        }
        btnNotifications.setOnClickListener {
            requestNotificationPermissionIfNeeded()
        }
    }

    private fun refreshPermissionStatus() {
        val overlayOk = Settings.canDrawOverlays(this)
        bindStatus(textOverlayStatus, btnOverlay, overlayOk)

        val listenerOk = NotificationManagerCompat
            .getEnabledListenerPackages(this)
            .contains(packageName)
        bindStatus(textListenerStatus, btnListener, listenerOk)

        val notificationsOk = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        bindStatus(textNotificationsStatus, btnNotifications, notificationsOk)
    }

    private fun bindStatus(statusView: TextView, button: Button, granted: Boolean) {
        statusView.setText(if (granted) R.string.permission_granted else R.string.permission_missing)
        statusView.setTextColor(
            ContextCompat.getColor(
                this,
                if (granted) R.color.status_ok else R.color.status_missing
            )
        )
        button.visibility = if (granted) View.GONE else View.VISIBLE
    }

    // Slider ranges scale with the actual screen so phones and tablets get
    // proportional ranges instead of fixed dp/px limits. Settings are stored
    // per device, so each device keeps its own tuned position.
    private fun verticalOffsetBounds(): IntRange {
        val density = resources.displayMetrics.density
        val screenHeightDp = (ScreenMetrics.realBoundsPx(this).height() / density).toInt()
        val margin = (screenHeightDp * 0.3f).toInt().coerceIn(60, 1000)
        return -margin..margin
    }

    private fun horizontalOffsetBounds(): IntRange {
        val margin = (ScreenMetrics.realBoundsPx(this).width() * 0.3f).toInt().coerceIn(120, 1500)
        return -margin..margin
    }

    private fun setupSettingsUi() {
        switchService.setOnCheckedChangeListener(serviceSwitchListener)
        switchService.isChecked = settings.overlayEnabled

        switchAlways.isChecked = settings.alwaysShowPill
        switchAlways.setOnCheckedChangeListener { _, checked ->
            settings.alwaysShowPill = checked
        }

        val verticalBounds = verticalOffsetBounds()
        seekOffset.max = verticalBounds.last - verticalBounds.first
        seekOffset.progress = (settings.verticalOffsetDp - verticalBounds.first)
            .coerceIn(0, seekOffset.max)
        textOffsetValue.text = getString(R.string.value_dp, settings.verticalOffsetDp)
        seekOffset.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(bar: SeekBar?, value: Int, fromUser: Boolean) {
                val offset = verticalBounds.first + value
                settings.verticalOffsetDp = offset
                textOffsetValue.text = getString(R.string.value_dp, offset)
            }

            override fun onStartTrackingTouch(bar: SeekBar?) = Unit
            override fun onStopTrackingTouch(bar: SeekBar?) = Unit
        })

        val horizontalBounds = horizontalOffsetBounds()
        seekHorizontal.max = horizontalBounds.last - horizontalBounds.first
        seekHorizontal.progress = (settings.horizontalOffsetPx - horizontalBounds.first)
            .coerceIn(0, seekHorizontal.max)
        textHorizontalValue.text = getString(R.string.value_px, settings.horizontalOffsetPx)
        seekHorizontal.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(bar: SeekBar?, value: Int, fromUser: Boolean) {
                val offset = horizontalBounds.first + value
                settings.horizontalOffsetPx = offset
                textHorizontalValue.text = getString(R.string.value_px, offset)
            }

            override fun onStartTrackingTouch(bar: SeekBar?) = Unit
            override fun onStopTrackingTouch(bar: SeekBar?) = Unit
        })

        seekSize.max = 75
        val initialPercent = (settings.sizeScale * 100f).toInt()
        seekSize.progress = (initialPercent - 75).coerceIn(0, 75)
        textSizeValue.text = getString(R.string.value_percent, initialPercent)
        seekSize.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(bar: SeekBar?, value: Int, fromUser: Boolean) {
                val percent = value + 75
                settings.sizeScale = percent / 100f
                textSizeValue.text = getString(R.string.value_percent, percent)
            }

            override fun onStartTrackingTouch(bar: SeekBar?) = Unit
            override fun onStopTrackingTouch(bar: SeekBar?) = Unit
        })


        switchModuleNotifications.isChecked = settings.moduleNotifications
        switchModuleNotifications.setOnCheckedChangeListener { _, checked ->
            settings.moduleNotifications = checked
        }
        switchModuleMusic.isChecked = settings.moduleMusic
        switchModuleMusic.setOnCheckedChangeListener { _, checked ->
            settings.moduleMusic = checked
        }
        switchModuleTimer.isChecked = settings.moduleTimer
        switchModuleTimer.setOnCheckedChangeListener { _, checked ->
            settings.moduleTimer = checked
        }
        switchModuleBattery.isChecked = settings.moduleBattery
        switchModuleBattery.setOnCheckedChangeListener { _, checked ->
            settings.moduleBattery = checked
        }
        switchModuleClock.isChecked = settings.moduleClock
        switchModuleClock.setOnCheckedChangeListener { _, checked ->
            settings.moduleClock = checked
        }
        switchModuleSystem.isChecked = settings.moduleSystemModes
        switchModuleSystem.setOnCheckedChangeListener { _, checked ->
            settings.moduleSystemModes = checked
        }
        switchModuleTorch.isChecked = settings.moduleTorch
        switchModuleTorch.setOnCheckedChangeListener { _, checked ->
            settings.moduleTorch = checked
        }

        switchApiPopExpanded.isChecked = settings.apiPopExpanded
        switchApiPopExpanded.setOnCheckedChangeListener { _, checked ->
            settings.apiPopExpanded = checked
        }

        when (settings.islandStyle) {
            "uniform" -> radioGroupIslandStyle.check(R.id.radio_style_uniform)
            else -> radioGroupIslandStyle.check(R.id.radio_style_glass)
        }
        radioGroupIslandStyle.setOnCheckedChangeListener { _, checkedId ->
            settings.islandStyle =
                if (checkedId == R.id.radio_style_uniform) "uniform" else "glass"
        }
        buildAccentSwatches()

        switchMiniIsland.isChecked = settings.miniIslandEnabled
        switchMiniIsland.setOnCheckedChangeListener { _, checked ->
            settings.miniIslandEnabled = checked
        }

        switchMiniBlurEnabled.isChecked = settings.miniIslandBlurEnabled
        switchMiniBlurEnabled.setOnCheckedChangeListener { _, checked ->
            settings.miniIslandBlurEnabled = checked
        }

        seekMiniBlur.max = 10_000
        seekMiniBlur.progress = Math.round(settings.miniIslandBlur * 1000f)
        textMiniBlurValue.text = formatMiniBlur(settings.miniIslandBlur)
        seekMiniBlur.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(bar: SeekBar?, value: Int, fromUser: Boolean) {
                val blur = value / 1000f
                settings.miniIslandBlur = blur
                textMiniBlurValue.text = formatMiniBlur(blur)
            }

            override fun onStartTrackingTouch(bar: SeekBar?) = Unit
            override fun onStopTrackingTouch(bar: SeekBar?) = Unit
        })
    }

    private fun formatMiniBlur(value: Float): String =
        java.util.Locale.US.let { String.format(it, "%.3f dp", value) }

    private fun setupTimerUi() {
        pickerMinutes.minValue = 0
        pickerMinutes.maxValue = 59
        pickerMinutes.value = 5
        pickerMinutes.wrapSelectorWheel = false
        pickerSeconds.minValue = 0
        pickerSeconds.maxValue = 59
        pickerSeconds.value = 0
        pickerSeconds.wrapSelectorWheel = false

        btnTimerToggle.setOnClickListener {
            when (TimerRepository.state.value) {
                is TimerRepository.State.Running -> TimerRepository.togglePause()
                is TimerRepository.State.Paused -> TimerRepository.togglePause()
                else -> {
                    val durationMs =
                        ((pickerMinutes.value * 60) + pickerSeconds.value) * 1000L
                    if (durationMs > 0L) {
                        TimerRepository.start(durationMs)
                        ensureServiceRunning()
                    }
                }
            }
        }
        btnTimerReset.setOnClickListener {
            TimerRepository.reset()
        }
    }


    private fun setupTestUi() {
        btnTestIsland.setOnClickListener {
            ensureServiceRunning()
            IslandBus.post(IslandEvent.ShowTestMenu)
        }
        btnStopService.setOnClickListener {
            setServiceSwitchSilently(false)
            settings.overlayEnabled = false
            IslandOverlayService.stop(this)
        }
    }

    private fun ensureServiceRunning() {
        if (!Settings.canDrawOverlays(this)) return
        if (!settings.overlayEnabled) {
            settings.overlayEnabled = true
            setServiceSwitchSilently(true)
        }
        IslandOverlayService.start(this)
    }

    private fun setServiceSwitchSilently(checked: Boolean) {
        suppressSwitchCallback = true
        switchService.isChecked = checked
        suppressSwitchCallback = false
    }

    private fun observeTimerState() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                TimerRepository.state.collect {
                    btnTimerToggle.setText(
                        when (TimerRepository.state.value) {
                            is TimerRepository.State.Running -> R.string.timer_pause
                            is TimerRepository.State.Paused -> R.string.timer_resume
                            else -> R.string.timer_start
                        }
                    )
                }
            }
        }
    }

    private fun buildAccentSwatches() {
        accentColorsRow.removeAllViews()
        val presets = listOf(
            "",
            "#0A84FF",
            "#30D158",
            "#FF9F0A",
            "#FF375F",
            "#BF5AF2",
            "#FFD60A"
        )
        val density = resources.displayMetrics.density
        presets.forEach { hex ->
            val swatch = View(this)
            val lp = LinearLayout.LayoutParams(
                (28 * density).toInt(),
                (28 * density).toInt()
            )
            lp.marginEnd = (10 * density).toInt()
            swatch.layoutParams = lp
            val background = GradientDrawable()
            background.shape = GradientDrawable.OVAL
            if (hex.isEmpty()) {
                background.setColor(Color.TRANSPARENT)
                background.setStroke((1 * density).toInt(), 0xFF8A8A8E.toInt())
                swatch.contentDescription = getString(R.string.accent_none)
            } else {
                background.setColor(Color.parseColor(hex))
                swatch.contentDescription = hex
            }
            val selected = settings.islandAccentColor == hex
            if (selected) {
                background.setStroke((3 * density).toInt(), 0xFFFFFFFF.toInt())
            }
            swatch.background = background
            swatch.setOnClickListener {
                settings.islandAccentColor = hex
                buildAccentSwatches()
            }
            accentColorsRow.addView(swatch)
        }
    }

    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            ActivityCompat.requestPermissions(
                this,
                arrayOf(Manifest.permission.POST_NOTIFICATIONS),
                REQUEST_POST_NOTIFICATIONS
            )
        }
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == REQUEST_POST_NOTIFICATIONS) {
            refreshPermissionStatus()
        }
    }

    private companion object {
        const val REQUEST_POST_NOTIFICATIONS = 1001
    }
}
