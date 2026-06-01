package com.voidpp.lyricdeck.lyrics

import android.util.Log
import com.google.gson.annotations.SerializedName
import com.voidpp.lyricdeck.model.LyricLine
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.GET
import retrofit2.http.Query

internal interface LrcLibApiService {
    @GET("api/get")
    suspend fun getLyrics(
        @Query("artist_name") artistName: String,
        @Query("track_name") trackName: String,
        @Query("duration") duration: Int?,
    ): Response<LrcLibResponse>

    @GET("api/search")
    suspend fun searchLyrics(
        @Query("artist_name") artistName: String,
        @Query("track_name") trackName: String,
    ): Response<List<LrcLibResponse>>
}

internal data class LrcLibResponse(
    @SerializedName("id") val id: Int,
    @SerializedName("trackName") val trackName: String,
    @SerializedName("artistName") val artistName: String,
    @SerializedName("syncedLyrics") val syncedLyrics: String?,
    @SerializedName("plainLyrics") val plainLyrics: String?,
    @SerializedName("instrumental") val instrumental: Boolean,
)

class LrcLibProvider internal constructor(private val service: LrcLibApiService = defaultService) : LyricsProvider {

    companion object {
        // Single shared Retrofit + OkHttp client for the lifetime of the process.
        // Prevents multiple thread pools being created if LrcLibProvider is ever instantiated
        // more than once (e.g. in tests or after a future refactor).
        internal val defaultService: LrcLibApiService = Retrofit.Builder()
            .baseUrl("https://lrclib.net/")
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(LrcLibApiService::class.java)
    }

    override suspend fun getLyrics(
        title: String,
        artist: String,
        durationMs: Long?,
    ): List<LyricLine>? {
        val cleanTitle = cleanMetadata(title)
        val cleanArtist = cleanMetadata(artist)
        
        Log.d("LrcLibProvider", "Fetching lyrics for: $cleanTitle - $cleanArtist (Original: $title - $artist)")
        val durationSec = durationMs?.let { (it / 1000).toInt() }

        val lrc = try {
            kotlinx.coroutines.supervisorScope {
                val directDeferred = async {
                    try {
                        service.getLyrics(cleanArtist, cleanTitle, durationSec)
                    } catch (e: Exception) {
                        if (e is kotlinx.coroutines.CancellationException) throw e
                        Log.e("LrcLibProvider", "Error in direct getLyrics: ${e.message}")
                        null
                    }
                }
                
                val searchDeferred = async {
                    try {
                        service.searchLyrics(cleanArtist, cleanTitle)
                    } catch (e: Exception) {
                        if (e is kotlinx.coroutines.CancellationException) throw e
                        Log.e("LrcLibProvider", "Error in searchLyrics: ${e.message}")
                        null
                    }
                }

                val directResponse = directDeferred.await()
                
                if (directResponse != null && directResponse.isSuccessful) {
                    val body = directResponse.body()
                    Log.d("LrcLibProvider", "Direct hit! ID: ${body?.id}")
                    body?.syncedLyrics ?: body?.plainLyrics
                } else {
                    Log.d("LrcLibProvider", "Direct hit failed (code ${directResponse?.code()}). Checking search results...")
                    val searchResponse = searchDeferred.await()

                    if (searchResponse != null && searchResponse.isSuccessful) {
                        val results = searchResponse.body()
                        Log.d("LrcLibProvider", "Search found ${results?.size ?: 0} results")
                        val matched = results?.firstOrNull { it.syncedLyrics != null }
                            ?: results?.firstOrNull { it.plainLyrics != null }
                        
                        if (matched != null) {
                            Log.d("LrcLibProvider", "Matched result ID: ${matched.id} (Synced: ${matched.syncedLyrics != null})")
                        }
                        matched?.syncedLyrics ?: matched?.plainLyrics
                    } else {
                        null
                    }
                }
            }
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) {
                Log.d("LrcLibProvider", "Lyrics fetch cancelled (track skip)")
                throw e
            }
            Log.e("LrcLibProvider", "Fatal error in getLyrics: ${e.message}", e)
            null
        }

        return lrc?.let { lrcContent ->
            if (lrcContent.contains("[")) {
                LrcParser.parse(lrcContent).also { lines ->
                    Log.d("LrcLibProvider", "Parsed ${lines.size} synced lines")
                }
            } else {
                // Convert plain lyrics to a single line or simple list if needed
                Log.d("LrcLibProvider", "Returning plain lyrics as non-synced")
                lrcContent.lines().filter { line -> line.isNotBlank() }.map { line ->
                    LyricLine(0L, line)
                }
            }
        }
    }

    private fun cleanMetadata(input: String): String {
        return input
            .replace(Regex("""\(feat\..*?\)""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""\(with.*?\)""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""\[.*?]"""), "") // Remove [Remastered], etc.
            .replace(Regex("""\s+"""), " ")
            .trim()
    }
}
