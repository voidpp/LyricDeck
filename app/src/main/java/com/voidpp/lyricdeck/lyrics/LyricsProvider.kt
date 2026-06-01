package com.voidpp.lyricdeck.lyrics

import com.voidpp.lyricdeck.model.LyricLine

/**
 * Swap implementations here to change the lyrics source (e.g. LRCLIB → Musixmatch).
 * Return null when no synced lyrics are found for the given track.
 */
interface LyricsProvider {
    suspend fun getLyrics(title: String, artist: String, durationMs: Long?): List<LyricLine>?
}
