package fr.marcnunes.andronomicisland.island

import android.graphics.drawable.Drawable
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow

sealed interface IslandContent {

    data object Hidden : IslandContent

    data object Idle : IslandContent

    data object Dot : IslandContent

    data object TestMenu : IslandContent

    data class Notification(
        val pkg: String,
        val appLabel: String,
        val title: String,
        val text: String,
        val icon: Drawable?,
        val key: String,
        val progress: Int = -1,
        val expandedTitle: String = "",
        val expandedText: String = "",
        val actions: List<String> = emptyList(),
        val elements: List<IslandElement> = emptyList()
    ) : IslandContent {
        val hasExpandedData: Boolean
            get() = expandedTitle.isNotEmpty() || expandedText.isNotEmpty() ||
                actions.isNotEmpty() || elements.isNotEmpty()

        val expandedDisplayTitle: String
            get() = expandedTitle.ifEmpty { title }

        val expandedDisplayText: String
            get() = expandedText.ifEmpty { text }
    }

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
        val charging: Boolean,
        val alert: Boolean = false
    ) : IslandContent

    data class Clock(val text: String) : IslandContent

    data class SystemMode(
        val kind: SystemModeKind,
        val label: String,
        val active: Boolean
    ) : IslandContent

    data class Torch(
        val on: Boolean,
        val level: Int,
        val maxLevel: Int
    ) : IslandContent
}

enum class SystemModeKind {
    DND,
    SILENT,
    AIRPLANE
}

enum class IslandShape {
    SQUARE,
    RECTANGLE,
    CIRCLE,
    STAR
}

data class IslandElement(
    val shape: IslandShape,
    val color: Int,
    val widthDp: Float,
    val heightDp: Float
)

enum class IslandGesture {
    Tap,
    LongPress,
    SwipeLeft,
    SwipeRight,
    SwipeUp,
    SwipeDown
}

sealed interface IslandEvent {
    data class NotificationPosted(val content: IslandContent.Notification) : IslandEvent
    data class ApiShow(val content: IslandContent.Notification, val durationMs: Long) : IslandEvent
    data class MusicChanged(val content: IslandContent.Music?) : IslandEvent
    data class Charging(val percent: Int) : IslandEvent
    data object Unplugged : IslandEvent
    data object TestNotification : IslandEvent
    data object TestMusic : IslandEvent
    data object TestTimer : IslandEvent
    data object TestBattery : IslandEvent
    data object ShowTestMenu : IslandEvent
    data class SystemModeChanged(val content: IslandContent.SystemMode) : IslandEvent
    data class LowBattery(val percent: Int) : IslandEvent
    data class TorchChanged(val on: Boolean) : IslandEvent
}

object IslandBus {

    private val _events = MutableSharedFlow<IslandEvent>(extraBufferCapacity = 32)
    val events: SharedFlow<IslandEvent> = _events.asSharedFlow()

    fun post(event: IslandEvent) {
        _events.tryEmit(event)
    }
}
