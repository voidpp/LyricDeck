package com.voidpp.lyricdeck.ui

import android.content.res.Configuration
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.voidpp.lyricdeck.MainViewModel
import com.voidpp.lyricdeck.UiState

@Composable
fun MainScreen(
    uiState: UiState,
    hasPermission: Boolean,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onPrev: () -> Unit,
    onRequestPermission: () -> Unit,
) {
    if (!hasPermission) {
        PermissionScreen(onRequestPermission = onRequestPermission)
        return
    }

    val viewModel: MainViewModel = viewModel()
    val configuration = LocalConfiguration.current
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE

    // Collect settings as Compose state so recomposition triggers on changes (fix 5)
    val fontSize by viewModel.settingsManager.lyricsFontSize.collectAsState()
    val progressBarStyle by viewModel.settingsManager.progressBarStyle.collectAsState()

    var showSettings by remember { mutableStateOf(false) }

    if (showSettings) {
        SettingsScreen(
            fontSize = fontSize,
            onFontSizeChange = viewModel.settingsManager::setLyricsFontSize,
            progressStyle = progressBarStyle,
            onProgressStyleChange = viewModel.settingsManager::setProgressBarStyle,
            onBack = { showSettings = false },
        )
    } else {
        Box(modifier = Modifier.fillMaxSize()) {
            if (isLandscape) {
                Row(modifier = Modifier.fillMaxSize()) {
                    LyricsPanel(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                        songInfo = uiState.songInfo,
                        lyrics = uiState.lyrics,
                        currentLyricIndex = uiState.currentLyricIndex,
                        isLoadingLyrics = uiState.isLoadingLyrics,
                        fontSize = fontSize,
                    )
                    ControlsPanel(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                        isPlaying = uiState.isPlaying,
                        playbackPositionMs = uiState.playbackPositionMs,
                        durationMs = uiState.durationMs,
                        songInfo = uiState.songInfo,
                        onPlayPause = onPlayPause,
                        onNext = onNext,
                        onPrev = onPrev,
                        onVolumeUp = viewModel::volumeUp,
                        onVolumeDown = viewModel::volumeDown,
                        onSeekTo = viewModel::seekTo,
                        progressStyle = progressBarStyle,
                    )
                }
            } else {
                Column(modifier = Modifier.fillMaxSize()) {
                    LyricsPanel(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        songInfo = uiState.songInfo,
                        lyrics = uiState.lyrics,
                        currentLyricIndex = uiState.currentLyricIndex,
                        isLoadingLyrics = uiState.isLoadingLyrics,
                        fontSize = fontSize,
                    )
                    ControlsPanel(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        isPlaying = uiState.isPlaying,
                        playbackPositionMs = uiState.playbackPositionMs,
                        durationMs = uiState.durationMs,
                        songInfo = uiState.songInfo,
                        onPlayPause = onPlayPause,
                        onNext = onNext,
                        onPrev = onPrev,
                        onVolumeUp = viewModel::volumeUp,
                        onVolumeDown = viewModel::volumeDown,
                        onSeekTo = viewModel::seekTo,
                        progressStyle = progressBarStyle,
                    )
                }
            }

            // Settings Button - Fixed at the absolute top-right of the screen
            IconButton(
                onClick = { showSettings = true },
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Settings,
                    contentDescription = "Settings",
                    tint = Color.White.copy(alpha = 0.5f)
                )
            }
        }
    }
}

@Composable
private fun PermissionScreen(onRequestPermission: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF000000))
            .padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = "Notification Access Required",
            color = Color.White,
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = "LyricDeck needs Notification Access so it can read the currently playing song from other apps.\n\nTap the button below, find \"LyricDeck\" in the list, and enable it.",
            color = Color.White.copy(alpha = 0.7f),
            fontSize = 15.sp,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(32.dp))
        Button(onClick = onRequestPermission) {
            Text("Open Notification Settings")
        }
    }
}
