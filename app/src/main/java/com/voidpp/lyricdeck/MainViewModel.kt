package com.voidpp.lyricdeck

import android.app.Application
import android.content.Context
import android.media.AudioManager
import android.media.session.PlaybackState
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.voidpp.lyricdeck.lyrics.LrcLibProvider
import kotlinx.coroutines.CancellationException
import com.voidpp.lyricdeck.lyrics.LyricsRepository
import com.voidpp.lyricdeck.media.MediaSessionTracker
import com.voidpp.lyricdeck.model.LyricLine
import com.voidpp.lyricdeck.model.SongInfo
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

data class UiState(
    val songInfo: SongInfo? = null,
    val lyrics: List<LyricLine> = emptyList(),
    val currentLyricIndex: Int = -1,
    val isPlaying: Boolean = false,
    val playbackPositionMs: Long = 0,
    val durationMs: Long = 0,
    val volume: Int = 0,
    val maxVolume: Int = 15,
    val isLoadingLyrics: Boolean = false,
)

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val mediaSessionTracker = MediaSessionTracker(application)
    private val lyricsRepository = LyricsRepository(LrcLibProvider(), application)
    private val audioManager =
        application.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    val settingsManager = SettingsManager(application)

    private val _uiState = MutableStateFlow(UiState())
    val uiState: StateFlow<UiState> = _uiState

    // Kept separate from UiState so it's writable without triggering a full state copy on
    // every position tick; the lyric index is the only field derived from it.
    private var currentLyrics: List<LyricLine> = emptyList()

    // Key of the track for which lyrics were SUCCESSFULLY fetched (or are being fetched).
    // Updated only after a complete, non-cancelled fetch. This makes isSameSong() correct
    // even when collectLatest cancels a fetch mid-way and re-emits the same song — we still
    // need to retry the fetch in that case, so we can't compare against _uiState.songInfo
    // (which is already updated to the new song before the fetch starts).
    private var lyricsTrackKey = ""

    private fun songKey(info: SongInfo) = "${info.title}::${info.artist}"

    init {
        mediaSessionTracker.start()
        observeSongChanges()
        observePlaybackState()
        observePlaybackPosition()
        refreshVolume()
    }

    fun restartTracking() {
        mediaSessionTracker.stop()
        mediaSessionTracker.start()
    }

    // --- Song change handling (fix 2: collectLatest, fix 4: split into helpers) ----------

    private fun observeSongChanges() {
        viewModelScope.launch {
            // collectLatest cancels an in-flight lyrics fetch when a newer song arrives,
            // preventing stale lyrics from appearing after rapid track skipping.
            mediaSessionTracker.songInfo.collectLatest { songInfo ->
                Log.d("MainViewModel", "Song info collected: ${songInfo?.title}")
                if (songInfo == null) {
                    handleNoMedia()
                    return@collectLatest
                }
                if (isSameSong(songInfo)) {
                    Log.d("MainViewModel", "Same song detected, skipping fetch")
                    handleSameTrackUpdate(songInfo)
                } else {
                    Log.d("MainViewModel", "New song detected: ${songInfo.title}")
                    handleTrackChanged(songInfo)
                }
            }
        }
    }

    private fun isSameSong(songInfo: SongInfo) = songKey(songInfo) == lyricsTrackKey

    private fun handleNoMedia() {
        lyricsTrackKey = ""
        currentLyrics = emptyList()
        _uiState.value = _uiState.value.copy(
            songInfo = null,
            lyrics = emptyList(),
            currentLyricIndex = -1,
            isLoadingLyrics = false,
            durationMs = 0,
        )
    }

    /** Metadata refreshed for the same track (e.g. album art update, duration correction). */
    private fun handleSameTrackUpdate(songInfo: SongInfo) {
        _uiState.value = _uiState.value.copy(
            songInfo = songInfo,
            durationMs = songInfo.durationMs,
        )
    }

    /** New track — clear state immediately, then fetch lyrics. Cancellable by collectLatest. */
    private suspend fun handleTrackChanged(songInfo: SongInfo) {
        currentLyrics = emptyList()
        _uiState.value = _uiState.value.copy(
            songInfo = songInfo,
            lyrics = emptyList(),
            currentLyricIndex = -1,
            isLoadingLyrics = true,
            durationMs = songInfo.durationMs,
        )

        Log.d("MainViewModel", "Fetching lyrics for: ${songInfo.title} by ${songInfo.artist}")
        val lyrics = try {
            lyricsRepository.getLyrics(
                title = songInfo.title,
                artist = songInfo.artist,
                durationMs = songInfo.durationMs.takeIf { it > 0 },
            )
        } catch (e: CancellationException) {
            throw e  // never swallow cancellation — let collectLatest do its job
        } catch (e: Exception) {
            Log.e("MainViewModel", "Error fetching lyrics: ${e.message}", e)
            null
        } ?: emptyList()

        // Only reached if the coroutine was NOT cancelled (i.e. this is the winning fetch).
        // Mark this track as successfully handled so isSameSong() can skip duplicate emissions.
        lyricsTrackKey = songKey(songInfo)
        Log.d("MainViewModel", "Fetched ${lyrics.size} lines for: ${songInfo.title}")
        currentLyrics = lyrics
        _uiState.value = _uiState.value.copy(
            lyrics = lyrics,
            isLoadingLyrics = false,
        )
    }

    // --- Playback state / position ----------------------------------------------------------

    private fun observePlaybackState() {
        viewModelScope.launch {
            mediaSessionTracker.isPlaying.collect { isPlaying ->
                _uiState.value = _uiState.value.copy(isPlaying = isPlaying)
            }
        }
    }

    private fun observePlaybackPosition() {
        viewModelScope.launch {
            mediaSessionTracker.playbackPositionMs.collect { positionMs ->
                _uiState.value = _uiState.value.copy(
                    playbackPositionMs = positionMs,
                    currentLyricIndex = findCurrentLyricIndex(positionMs),
                )
            }
        }
    }

    /**
     * Returns the index of the lyric line active at [positionMs].
     * Returns -1 for plain (unsynced) lyrics — no auto-scroll should occur. (fix 1)
     */
    private fun findCurrentLyricIndex(positionMs: Long): Int {
        if (currentLyrics.isEmpty()) return -1
        if (currentLyrics.none { it.timestampMs > 0 }) return -1  // plain lyrics — all timestamps are 0
        var result = -1
        for (i in currentLyrics.indices) {
            if (currentLyrics[i].timestampMs <= positionMs) result = i else break
        }
        return result
    }

    // --- Audio / controls -------------------------------------------------------------------

    private fun refreshVolume() {
        _uiState.value = _uiState.value.copy(
            volume = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC),
            maxVolume = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC),
        )
    }

    fun playPause() {
        val controller = mediaSessionTracker.getController() ?: return
        if (controller.playbackState?.state == PlaybackState.STATE_PLAYING) {
            controller.transportControls.pause()
        } else {
            controller.transportControls.play()
        }
    }

    fun next() = mediaSessionTracker.getController()?.transportControls?.skipToNext()
    fun prev() = mediaSessionTracker.getController()?.transportControls?.skipToPrevious()

    fun seekTo(positionMs: Long) = mediaSessionTracker.seekTo(positionMs)

    fun volumeUp() {
        audioManager.adjustStreamVolume(
            AudioManager.STREAM_MUSIC, AudioManager.ADJUST_RAISE, AudioManager.FLAG_SHOW_UI,
        )
        refreshVolume()
    }

    fun volumeDown() {
        audioManager.adjustStreamVolume(
            AudioManager.STREAM_MUSIC, AudioManager.ADJUST_LOWER, AudioManager.FLAG_SHOW_UI,
        )
        refreshVolume()
    }

    override fun onCleared() {
        super.onCleared()
        mediaSessionTracker.destroy()
    }
}
