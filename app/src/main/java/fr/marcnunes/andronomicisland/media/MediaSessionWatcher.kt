package fr.marcnunes.andronomicisland.media

import android.content.ComponentName
import android.content.Context
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Handler
import android.os.Looper
import fr.marcnunes.andronomicisland.island.IslandBus
import fr.marcnunes.andronomicisland.island.IslandContent
import fr.marcnunes.andronomicisland.island.IslandEvent
import fr.marcnunes.andronomicisland.notification.IslandNotificationListener
import fr.marcnunes.andronomicisland.settings.SettingsRepository

class MediaSessionWatcher(private val context: Context) {

    private val appContext = context.applicationContext
    private val handler = Handler(Looper.getMainLooper())
    private val settings get() = SettingsRepository.get(appContext)

    private var manager: MediaSessionManager? = null
    private var sessionsListener: MediaSessionManager.OnActiveSessionsChangedListener? = null
    private var controller: MediaController? = null
    private var controllerCallback: MediaController.Callback? = null

    fun start() {
        if (manager != null) return
        val mediaSessionManager =
            appContext.getSystemService(MediaSessionManager::class.java) ?: return
        val listenerComponent = ComponentName(appContext, IslandNotificationListener::class.java)
        val listener = MediaSessionManager.OnActiveSessionsChangedListener { controllers ->
            bind(controllers.orEmpty().firstPlayingOrNull())
        }
        try {
            mediaSessionManager.addOnActiveSessionsChangedListener(
                listener,
                listenerComponent,
                handler
            )
            manager = mediaSessionManager
            sessionsListener = listener
            bind(mediaSessionManager.getActiveSessions(listenerComponent)
                .orEmpty()
                .firstPlayingOrNull())
        } catch (_: SecurityException) {
            manager = null
        }
    }

    fun stop() {
        controllerCallback?.let { controller?.unregisterCallback(it) }
        controllerCallback = null
        controller = null
        sessionsListener?.let { manager?.removeOnActiveSessionsChangedListener(it) }
        sessionsListener = null
        manager = null
        IslandBus.post(IslandEvent.MusicChanged(null))
    }

    private fun List<MediaController>.firstPlayingOrNull(): MediaController? =
        firstOrNull {
            it.playbackState?.state == PlaybackState.STATE_PLAYING && it.metadata != null
        }

    private fun bind(newController: MediaController?) {
        controllerCallback?.let { controller?.unregisterCallback(it) }
        controllerCallback = null
        controller = newController
        if (newController == null) {
            IslandBus.post(IslandEvent.MusicChanged(null))
            return
        }
        val callback = object : MediaController.Callback() {
            override fun onMetadataChanged(metadata: MediaMetadata?) {
                postFrom(controller)
            }

            override fun onPlaybackStateChanged(playbackState: PlaybackState?) {
                if (playbackState?.state == PlaybackState.STATE_PLAYING) {
                    postFrom(controller)
                } else {
                    IslandBus.post(IslandEvent.MusicChanged(null))
                }
            }
        }
        controllerCallback = callback
        newController.registerCallback(callback, handler)
        postFrom(newController)
    }

    private fun postFrom(target: MediaController?) {
        if (!settings.moduleMusic) {
            IslandBus.post(IslandEvent.MusicChanged(null))
            return
        }
        val metadata = target?.metadata
        val title = metadata?.getString(MediaMetadata.METADATA_KEY_TITLE)?.trim().orEmpty()
        if (target == null || metadata == null || title.isEmpty()) {
            IslandBus.post(IslandEvent.MusicChanged(null))
            return
        }
        val artist = metadata.getString(MediaMetadata.METADATA_KEY_ARTIST)?.trim().orEmpty()
            .ifEmpty {
                metadata.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST)?.trim().orEmpty()
            }
        val art: Drawable? = metadata.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
            ?.let { BitmapDrawable(context.resources, it) }
        IslandBus.post(
            IslandEvent.MusicChanged(
                IslandContent.Music(
                    pkg = target.packageName,
                    title = title,
                    artist = artist,
                    art = art
                )
            )
        )
    }
}
