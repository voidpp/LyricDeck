package com.voidpp.lyricdeck.model

import android.graphics.Bitmap

data class SongInfo(
    val title: String,
    val artist: String,
    val album: String,
    val albumArt: Bitmap?,
    val durationMs: Long,
)
