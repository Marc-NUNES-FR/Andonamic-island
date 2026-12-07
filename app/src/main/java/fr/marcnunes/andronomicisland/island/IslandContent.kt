package fr.marcnunes.andronomicisland.island

import android.graphics.drawable.Drawable
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow

sealed interface IslandContent {

    data object Hidden : IslandContent

    data object Idle : IslandContent

    data class Notification(
        val pkg: String,
        val appLabel: String,
        val title: String,
        val text: String,
        val icon: Drawable?,
        val key: String
    ) : IslandContent

    data class Music(
        val pkg: String,
        val title: String,
        val artist: String,
        val art: Drawable?
    ) : IslandContent

    data class Countdown(
        val remainingMs: Long,
        val finished: Boolean
    ) : IslandContent

    data class Battery(
        val percent: Int,
        val charging: Boolean
    ) : IslandContent

    data class Clock(val text: String) : IslandContent

    data class Pop(
        val text: String,
        val iconRes: Int? = null
    ) : IslandContent
}

enum class IslandGesture {
    Tap,
    SwipeLeft,
    SwipeRight,
    SwipeUp,
    SwipeDown
}

sealed interface IslandEvent {
    data class NotificationPosted(val content: IslandContent.Notification) : IslandEvent
    data class MusicChanged(val content: IslandContent.Music?) : IslandEvent
    data class Charging(val percent: Int) : IslandEvent
    data object Unplugged : IslandEvent
    data object TestNotification : IslandEvent
    data object TestMusic : IslandEvent
    data object TestTimer : IslandEvent
    data object TestBattery : IslandEvent
    data object TestPop : IslandEvent
}

object IslandBus {

    private val _events = MutableSharedFlow<IslandEvent>(extraBufferCapacity = 32)
    val events: SharedFlow<IslandEvent> = _events.asSharedFlow()

    fun post(event: IslandEvent) {
        _events.tryEmit(event)
    }
}
