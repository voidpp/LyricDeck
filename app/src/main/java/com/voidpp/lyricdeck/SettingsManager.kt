package com.voidpp.lyricdeck

import android.content.Context
import com.voidpp.lyricdeck.model.ProgressBarStyle
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

class SettingsManager(context: Context) {
    private val prefs = context.getSharedPreferences("lyricdeck_settings", Context.MODE_PRIVATE)

    private val _lyricsFontSize = MutableStateFlow(prefs.getFloat("lyrics_font_size", 20f))
    val lyricsFontSize: StateFlow<Float> = _lyricsFontSize

    private val _progressBarStyle = MutableStateFlow(
        ProgressBarStyle.fromName(prefs.getString("progress_bar_style", null))
    )
    val progressBarStyle: StateFlow<ProgressBarStyle> = _progressBarStyle

    fun setLyricsFontSize(size: Float) {
        _lyricsFontSize.value = size
        prefs.edit().putFloat("lyrics_font_size", size).apply()
    }

    fun setProgressBarStyle(style: ProgressBarStyle) {
        _progressBarStyle.value = style
        prefs.edit().putString("progress_bar_style", style.name).apply()
    }
}
