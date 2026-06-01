package com.voidpp.lyricdeck.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.voidpp.lyricdeck.model.LyricLine
import com.voidpp.lyricdeck.model.SongInfo
import kotlinx.coroutines.delay

@Composable
fun LyricsPanel(
    modifier: Modifier = Modifier,
    songInfo: SongInfo?,
    lyrics: List<LyricLine>,
    currentLyricIndex: Int,
    isLoadingLyrics: Boolean,
    fontSize: Float,
) {
    val listState = rememberLazyListState()
    val density = LocalDensity.current
    var containerHeightPx by remember { mutableIntStateOf(0) }

    // Track item heights to calculate centering offset
    val itemHeights = remember { mutableStateMapOf<Int, Int>() }
    LaunchedEffect(listState) {
        snapshotFlow { listState.layoutInfo.visibleItemsInfo }
            .collect { items -> items.forEach { itemHeights[it.index] = it.size } }
    }

    val isDragged by listState.interactionSource.collectIsDraggedAsState()
    var userIsScrollingManually by remember { mutableStateOf(false) }

    LaunchedEffect(isDragged) {
        if (isDragged) userIsScrollingManually = true
    }
    LaunchedEffect(userIsScrollingManually) {
        if (userIsScrollingManually) {
            delay(10_000)
            userIsScrollingManually = false
        }
    }

    // Reset scroll and stale height cache when the song actually changes (fix 3)
    var lastSongId by remember { mutableStateOf("") }
    LaunchedEffect(songInfo) {
        val songId = "${songInfo?.title}-${songInfo?.artist}"
        if (songInfo != null && songId != lastSongId) {
            lastSongId = songId
            itemHeights.clear()
            listState.scrollToItem(0)
            userIsScrollingManually = false
        }
    }

    // Centering Logic
    LaunchedEffect(currentLyricIndex, containerHeightPx, userIsScrollingManually) {
        if (currentLyricIndex >= 0 && containerHeightPx > 0 && !userIsScrollingManually) {
            // MEASURED item height
            val itemHeight = itemHeights[currentLyricIndex] ?: with(density) { (fontSize * 2.8f).dp.roundToPx() }
            
            // MATH:
            // 1. We want item center at: containerHeightPx / 2
            // 2. animateScrollToItem with offset 0 puts item top at viewport start.
            // 3. Our viewport start IS AT containerHeightPx / 2 because of the top padding.
            // 4. So with offset 0, the item TOP is already at screen center.
            // 5. To put item CENTER at screen center, we need to scroll UP by half item height.
            // 6. Scrolling UP means a POSITIVE scrollOffset.
            
            listState.animateScrollToItem(
                index = currentLyricIndex,
                scrollOffset = itemHeight / 2
            )
        }
    }

    Box(modifier = modifier) {
        if (songInfo?.albumArt != null) {
            Image(
                bitmap = songInfo.albumArt.asImageBitmap(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Box(modifier = Modifier.fillMaxSize().background(Color(0xFF1A1A2E)))
        }

        Box(
            modifier = Modifier.fillMaxSize()
                .background(Brush.verticalGradient(listOf(Color(0xCC000000), Color(0xBB000000)))),
        )

        if (songInfo == null) {
            // No media — centered idle placeholder
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = Icons.Default.MusicNote,
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.15f),
                        modifier = Modifier.size(96.dp),
                    )
                    Spacer(modifier = Modifier.height(20.dp))
                    Text(
                        text = "No media playing",
                        color = Color.White.copy(alpha = 0.4f),
                        fontSize = 20.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Start playing music in any app",
                        color = Color.White.copy(alpha = 0.22f),
                        fontSize = 14.sp,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        } else {
            Column(modifier = Modifier.fillMaxSize()) {
                // Header Info
                Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 16.dp)) {
                    Text(
                        text = songInfo.title,
                        color = Color.White,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (songInfo.artist.isNotBlank()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = songInfo.artist,
                            color = Color.White.copy(alpha = 0.7f),
                            fontSize = 15.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                // Lyrics List
                Box(
                    modifier = Modifier.weight(1f).fillMaxWidth()
                        .onGloballyPositioned { containerHeightPx = it.size.height },
                    contentAlignment = Alignment.Center,
                ) {
                    AnimatedContent(
                        targetState = Pair(isLoadingLyrics, lyrics.isEmpty()),
                        transitionSpec = { fadeIn().togetherWith(fadeOut()) },
                        label = "LyricsTransition"
                    ) { (loading, empty) ->
                        when {
                            loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                CircularProgressIndicator(color = Color.White)
                            }

                            empty -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Text("Lyrics not found", color = Color.White.copy(alpha = 0.5f), fontSize = 14.sp)
                            }

                            else -> {
                                val isSynced = lyrics.any { it.timestampMs > 0 }

                                LazyColumn(
                                    state = listState,
                                    modifier = Modifier.fillMaxSize(),
                                    contentPadding = PaddingValues(vertical = with(density) { (containerHeightPx / 2).toDp() }),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    itemsIndexed(lyrics) { index, line ->
                                        val isCurrent = isSynced && index == currentLyricIndex
                                        val textColor by animateColorAsState(
                                            targetValue = if (isCurrent || !isSynced) Color.White else Color.White.copy(alpha = 0.35f),
                                            animationSpec = tween(600),
                                            label = "LyricColor"
                                        )

                                        Text(
                                            text = line.text,
                                            color = textColor,
                                            fontSize = fontSize.sp,
                                            fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Normal,
                                            textAlign = TextAlign.Center,
                                            modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = (fontSize * 0.5f).dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
