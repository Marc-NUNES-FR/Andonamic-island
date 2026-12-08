package fr.marcnunes.andronomicisland.timer

import android.content.Context
import android.os.Build
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

object TimerRepository {

    sealed interface State {
        data object Idle : State
        data class Running(val endAtElapsedMs: Long) : State
        data class Paused(val remainingMs: Long) : State
        data object Finished : State
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    private val _state = MutableStateFlow<State>(State.Idle)
    val state: StateFlow<State> = _state.asStateFlow()

    private val _remainingMs = MutableStateFlow(0L)
    val remainingMs: StateFlow<Long> = _remainingMs.asStateFlow()

    private var ticker: Job? = null
    private var appContext: Context? = null

    fun attach(context: Context) {
        appContext = context.applicationContext
    }

    fun start(durationMs: Long) {
        if (durationMs <= 0L) return
        _remainingMs.value = durationMs
        _state.value = State.Running(SystemClock.elapsedRealtime() + durationMs)
        beginTicker()
    }

    fun togglePause() {
        when (val current = _state.value) {
            is State.Running -> {
                ticker?.cancel()
                _state.value = State.Paused(_remainingMs.value)
            }
            is State.Paused -> {
                _state.value = State.Running(SystemClock.elapsedRealtime() + current.remainingMs)
                beginTicker()
            }
            else -> Unit
        }
    }

    fun reset() {
        ticker?.cancel()
        ticker = null
        _state.value = State.Idle
        _remainingMs.value = 0L
    }

    private fun beginTicker() {
        ticker?.cancel()
        ticker = scope.launch {
            while (isActive && _state.value is State.Running) {
                val endAt = (_state.value as? State.Running)?.endAtElapsedMs ?: break
                val remaining = (endAt - SystemClock.elapsedRealtime()).coerceAtLeast(0L)
                _remainingMs.value = remaining
                if (remaining <= 0L) {
                    _state.value = State.Finished
                    vibrate()
                    break
                }
                delay(200L)
            }
        }
    }

    private fun vibrate() {
        val context = appContext ?: return
        val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val manager =
                context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            manager?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        } ?: return
        vibrator.vibrate(VibrationEffect.createOneShot(700L, VibrationEffect.DEFAULT_AMPLITUDE))
    }
}
