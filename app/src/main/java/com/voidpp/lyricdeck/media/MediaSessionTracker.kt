package com.voidpp.lyricdeck.media

import android.content.ComponentName
import android.content.Context
import android.media.MediaMetadata
import android.util.Log
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import com.voidpp.lyricdeck.model.SongInfo
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class MediaSessionTracker(private val context: Context) {
    private val mediaSessionManager =
        context.getSystemService(Context.MEDIA_SESSION_SERVICE) as MediaSessionManager
    private val componentName = ComponentName(context, WorkoutNotificationListener::class.java)
    private val handler = Handler(Looper.getMainLooper())
    private val scope = CoroutineScope(Dispatchers.Main + SupervisorJob())

    private val _songInfo = MutableStateFlow<SongInfo?>(null)
    val songInfo: StateFlow<SongInfo?> = _songInfo

    private val _isPlaying = MutableStateFlow(false)
    val isPlaying: StateFlow<Boolean> = _isPlaying

    private val _playbackPositionMs = MutableStateFlow(0L)
    val playbackPositionMs: StateFlow<Long> = _playbackPositionMs

    private var activeController: MediaController? = null
    private var positionPollingJob: Job? = null

    private val sessionsChangedListener =
        MediaSessionManager.OnActiveSessionsChangedListener { controllers ->
            updateActiveController(controllers)
        }

    private val controllerCallback = object : MediaController.Callback() {
        override fun onMetadataChanged(metadata: MediaMetadata?) {
            updateSongInfo(metadata)
        }

        override fun onPlaybackStateChanged(state: PlaybackState?) {
            val playing = state?.state == PlaybackState.STATE_PLAYING
            _isPlaying.value = playing
            if (playing) startPositionPolling() else stopPositionPolling()
        }
    }

    fun start() {
        Log.d("MediaSessionTracker", "Starting tracker")
        try {
            mediaSessionManager.addOnActiveSessionsChangedListener(
                sessionsChangedListener,
                componentName,
                handler,
            )
            val sessions = mediaSessionManager.getActiveSessions(componentName)
            Log.d("MediaSessionTracker", "Found ${sessions.size} active sessions")
            updateActiveController(sessions)
        } catch (e: SecurityException) {
            Log.e("MediaSessionTracker", "SecurityException: ${e.message}")
            // Notification access not yet granted; UI will show the permission screen
        }
    }

    fun stop() {
        runCatching {
            mediaSessionManager.removeOnActiveSessionsChangedListener(sessionsChangedListener)
        }
        activeController?.unregisterCallback(controllerCallback)
        stopPositionPolling()
    }

    fun destroy() {
        stop()
        scope.cancel()
    }

    private fun updateActiveController(controllers: List<MediaController>?) {
        Log.d("MediaSessionTracker", "Updating active controller. Total controllers: ${controllers?.size ?: 0}")
        activeController?.unregisterCallback(controllerCallback)
        activeController = controllers
            ?.firstOrNull { it.playbackState?.state == PlaybackState.STATE_PLAYING }
            ?: controllers?.firstOrNull()
        
        if (activeController != null) {
            Log.d("MediaSessionTracker", "Active controller: ${activeController?.packageName}")
        } else {
            Log.d("MediaSessionTracker", "No active controller found")
        }

        activeController?.registerCallback(controllerCallback, handler)
        updateSongInfo(activeController?.metadata)
        val playing = activeController?.playbackState?.state == PlaybackState.STATE_PLAYING
        _isPlaying.value = playing
        if (playing) startPositionPolling() else stopPositionPolling()
    }

    private fun updateSongInfo(metadata: MediaMetadata?) {
        if (metadata == null) {
            _songInfo.value = null
            return
        }
        val title = metadata.getString(MediaMetadata.METADATA_KEY_TITLE) ?: return
        val artist = metadata.getString(MediaMetadata.METADATA_KEY_ARTIST)
            ?: metadata.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST)
            ?: ""
        val album = metadata.getString(MediaMetadata.METADATA_KEY_ALBUM) ?: ""
        val albumArt = metadata.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
            ?: metadata.getBitmap(MediaMetadata.METADATA_KEY_ART)
        val duration = metadata.getLong(MediaMetadata.METADATA_KEY_DURATION)
        _songInfo.value = SongInfo(title, artist, album, albumArt, duration)
    }

    private fun startPositionPolling() {
        positionPollingJob?.cancel()
        positionPollingJob = scope.launch {
            while (isActive) {
                val state = activeController?.playbackState
                if (state != null) {
                    val elapsed = SystemClock.elapsedRealtime() - state.lastPositionUpdateTime
                    _playbackPositionMs.value =
                        (state.position + elapsed * state.playbackSpeed).toLong()
                }
                delay(500)
            }
        }
    }

    private fun stopPositionPolling() {
        positionPollingJob?.cancel()
    }

    fun getController(): MediaController? = activeController

    fun seekTo(positionMs: Long) {
        activeController?.transportControls?.seekTo(positionMs)
        _playbackPositionMs.value = positionMs
    }
}
