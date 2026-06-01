package com.voidpp.lyricdeck.lyrics

import android.content.Context
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import com.voidpp.lyricdeck.model.LyricLine
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

class LyricsRepository(private val provider: LyricsProvider, context: Context) {
    private val memCache = mutableMapOf<String, List<LyricLine>?>()
    private val diskCacheDir = File(context.cacheDir, "lyrics").also { it.mkdirs() }
    private val gson = Gson()

    suspend fun getLyrics(title: String, artist: String, durationMs: Long?): List<LyricLine>? {
        val key = "$artist::$title"

        // 1. Memory — instant
        if (memCache.containsKey(key)) return memCache[key]

        // 2. Disk — survives app restarts
        val fromDisk = withContext(Dispatchers.IO) { readFromDisk(key) }
        if (fromDisk != null) {
            memCache[key] = fromDisk
            return fromDisk
        }

        // 3. Network — use explicit try/catch so CancellationException is never swallowed.
        // runCatching() catches everything including CancellationException, which would break
        // coroutine cancellation and prevent collectLatest from working correctly.
        val lyrics = try {
            provider.getLyrics(title, artist, durationMs)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            null
        }

        memCache[key] = lyrics
        if (lyrics != null) {
            withContext(Dispatchers.IO) { writeToDisk(key, lyrics) }
        }
        return lyrics
    }

    fun clearCache() {
        memCache.clear()
        diskCacheDir.listFiles()?.forEach { it.delete() }
    }

    // Replace anything that isn't a letter/digit with '_', cap at 120 chars to stay safe on all FSes
    private fun cacheFile(key: String): File {
        val safeName = key.replace(Regex("[^a-zA-Z0-9]"), "_").take(120)
        return File(diskCacheDir, "$safeName.json")
    }

    private fun readFromDisk(key: String): List<LyricLine>? = runCatching {
        val file = cacheFile(key)
        if (!file.exists()) return null
        val type = object : TypeToken<List<LyricLine>>() {}.type
        gson.fromJson<List<LyricLine>>(file.readText(), type)
    }.getOrNull()

    private fun writeToDisk(key: String, lyrics: List<LyricLine>) = runCatching {
        cacheFile(key).writeText(gson.toJson(lyrics))
    }
}
