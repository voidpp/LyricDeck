package com.voidpp.lyricdeck.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.VolumeDown
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import android.content.res.Configuration
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.palette.graphics.Palette
import com.voidpp.lyricdeck.model.ProgressBarStyle
import com.voidpp.lyricdeck.model.SongInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale

@Composable
fun ControlsPanel(
    modifier: Modifier = Modifier,
    isPlaying: Boolean,
    playbackPositionMs: Long,
    durationMs: Long,
    songInfo: SongInfo?,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onPrev: () -> Unit,
    onVolumeUp: () -> Unit,
    onVolumeDown: () -> Unit,
    onSeekTo: (Long) -> Unit,
    progressStyle: ProgressBarStyle,
) {
    val defaultBgColor = Color(0xFF0D0D0D)
    val defaultAccentColor = Color(0xFF1DB954)

    // bgColor: the darkened palette color used as the gradient's left edge
    var bgColor by remember { mutableStateOf(defaultBgColor) }
    // accentColor: a bright swatch used for buttons / progress bar
    var rawAccentColor by remember { mutableStateOf(defaultAccentColor) }

    // Keys: title + artist identify the track; albumArt != null catches the common case where
    // the first emission has no art yet — re-fires once art arrives without thrashing on every
    // bitmap reference change Spotify/other players produce during playback.
    LaunchedEffect(songInfo?.title, songInfo?.artist, songInfo?.albumArt != null) {
        val bitmap = songInfo?.albumArt
        if (bitmap == null) {
            bgColor = defaultBgColor
            rawAccentColor = defaultAccentColor
            return@LaunchedEffect
        }

        val palette = withContext(Dispatchers.Default) { Palette.from(bitmap).generate() }

        // Pick the first swatch that is not too dark (luminance > 0.08).
        // Priority: Vibrant → LightVibrant → Muted → LightMuted → DarkVibrant
        val minLuminance = 0.08f
        val candidates = listOfNotNull(
            palette.vibrantSwatch,
            palette.lightVibrantSwatch,
            palette.mutedSwatch,
            palette.lightMutedSwatch,
            palette.darkVibrantSwatch,
        )
        val picked = candidates.firstOrNull { it.hsl[2] > minLuminance }

        bgColor = if (picked != null) {
            // Darken heavily so it reads as a deep background, not a garish color
            Color(picked.rgb).darken(factor = 0.28f)
        } else {
            defaultBgColor
        }

        // Accent: use vibrant if available, else the picked swatch, else default green
        rawAccentColor = palette.vibrantSwatch?.let { Color(it.rgb) }
            ?: picked?.let { Color(it.rgb) }
            ?: defaultAccentColor
    }

    val animatedBgColor by animateColorAsState(
        targetValue = bgColor,
        animationSpec = tween(1200),
        label = "BgColorTransition",
    )
    val animatedAccentColor by animateColorAsState(
        targetValue = rawAccentColor,
        animationSpec = tween(1200),
        label = "AccentColorTransition",
    )

    // Gradient direction matches the layout:
    //   landscape → horizontal (tinted left, where the lyrics panel is → dark right)
    //   portrait  → vertical   (tinted top, where the lyrics panel is → dark bottom)
    val isLandscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    val bgGradient = if (isLandscape) {
        Brush.horizontalGradient(colors = listOf(animatedBgColor, Color(0xFF080808)))
    } else {
        Brush.verticalGradient(colors = listOf(animatedBgColor, Color(0xFF080808)))
    }

    val isEnabled = songInfo != null
    // When disabled, override accent with a neutral grey so the play button doesn't glow green
    val effectiveAccentColor = if (isEnabled) animatedAccentColor else Color(0xFF3A3A3A)

    Box(modifier = modifier.background(bgGradient)) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            val buttonSize = 80.dp
            val spacing = 24.dp

            // 3x3 Grid
            Column(
                verticalArrangement = Arrangement.spacedBy(spacing),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(spacing)) {
                    Spacer(modifier = Modifier.size(buttonSize))
                    ControlButton(
                        icon = Icons.Default.VolumeUp,
                        contentDescription = "Volume up",
                        onClick = onVolumeUp,
                        size = buttonSize,
                        enabled = isEnabled,
                    )
                    Spacer(modifier = Modifier.size(buttonSize))
                }

                Row(horizontalArrangement = Arrangement.spacedBy(spacing)) {
                    ControlButton(
                        icon = Icons.Default.SkipPrevious,
                        contentDescription = "Previous",
                        onClick = onPrev,
                        size = buttonSize,
                        enabled = isEnabled,
                    )
                    ControlButton(
                        icon = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                        contentDescription = if (isPlaying) "Pause" else "Play",
                        onClick = onPlayPause,
                        size = buttonSize,
                        tint = Color.White,
                        backgroundTint = effectiveAccentColor,
                        enabled = isEnabled,
                    )
                    ControlButton(
                        icon = Icons.Default.SkipNext,
                        contentDescription = "Next",
                        onClick = onNext,
                        size = buttonSize,
                        enabled = isEnabled,
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(spacing)) {
                    Spacer(modifier = Modifier.size(buttonSize))
                    ControlButton(
                        icon = Icons.Default.VolumeDown,
                        contentDescription = "Volume down",
                        onClick = onVolumeDown,
                        size = buttonSize,
                        enabled = isEnabled,
                    )
                    Spacer(modifier = Modifier.size(buttonSize))
                }
            }

            Spacer(modifier = Modifier.height(48.dp))

            // Progress Bar Style Switcher
            if (progressStyle == ProgressBarStyle.MODERN) {
                ModernProgressBar(
                    positionMs = playbackPositionMs,
                    durationMs = durationMs,
                    accentColor = effectiveAccentColor,
                    onSeekTo = if (isEnabled) onSeekTo else { _ -> },
                )
            } else {
                SongProgressSlider(
                    positionMs = playbackPositionMs,
                    durationMs = durationMs,
                    accentColor = effectiveAccentColor,
                    onSeekTo = if (isEnabled) onSeekTo else { _ -> },
                )
            }
        }

        // Translucent scrim to visually dim all controls when no media is active
        if (!isEnabled) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.45f))
            )
        }
    }
}

@Composable
private fun ControlButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    size: Dp = 48.dp,
    tint: Color = Color.White,
    backgroundTint: Color = Color.Transparent,
    enabled: Boolean = true,
) {
    val iconAlpha = if (enabled) 1f else 0.3f
    IconButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(backgroundTint.copy(alpha = backgroundTint.alpha * iconAlpha)),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint.copy(alpha = iconAlpha),
            modifier = Modifier.size(size * 0.6f),
        )
    }
}

@Composable
private fun SongProgressSlider(
    positionMs: Long,
    durationMs: Long,
    accentColor: Color,
    onSeekTo: (Long) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Slider(
            value = if (durationMs > 0) positionMs.toFloat() else 0f,
            onValueChange = { onSeekTo(it.toLong()) },
            valueRange = 0f..(if (durationMs > 0) durationMs.toFloat() else 1f),
            colors = SliderDefaults.colors(
                thumbColor = accentColor,
                activeTrackColor = accentColor,
                inactiveTrackColor = Color.White.copy(alpha = 0.2f)
            )
        )
        
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(text = formatTime(positionMs), color = Color.White.copy(alpha = 0.5f), fontSize = 12.sp)
            Text(text = formatTime(durationMs), color = Color.White.copy(alpha = 0.5f), fontSize = 12.sp)
        }
    }
}

@Composable
private fun ModernProgressBar(
    positionMs: Long,
    durationMs: Long,
    accentColor: Color,
    onSeekTo: (Long) -> Unit
) {
    val progress = if (durationMs > 0) positionMs.toFloat() / durationMs else 0f
    
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(12.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(Color.White.copy(alpha = 0.1f))
                .pointerInput(Unit) {
                    detectTapGestures { offset ->
                        val newProgress = offset.x / size.width
                        onSeekTo((newProgress * durationMs).toLong())
                    }
                }
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(progress.coerceIn(0f, 1f))
                    .fillMaxHeight()
                    .background(accentColor)
                    .shadow(elevation = 8.dp, shape = RoundedCornerShape(6.dp), ambientColor = accentColor, spotColor = accentColor)
            )
        }
        
        Spacer(modifier = Modifier.height(12.dp))
        
        Text(
            text = "${formatTime(positionMs)} / ${formatTime(durationMs)}",
            color = Color.White,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

private fun formatTime(ms: Long): String {
    val totalSeconds = ms / 1000
    val minutes = totalSeconds / 60
    val seconds = totalSeconds % 60
    return String.format(Locale.getDefault(), "%02d:%02d", minutes, seconds)
}

/** Multiply each RGB channel by [factor] to produce a darker shade. Alpha is preserved. */
private fun Color.darken(factor: Float): Color = copy(
    red = red * factor,
    green = green * factor,
    blue = blue * factor,
)
