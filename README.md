# LyricDeck

An Android app that turns your phone into a fullscreen karaoke-style display for whatever music is currently playing. Designed to stay on while you work out.

## Features

- **Fullscreen landscape layout** — screen never times out (`FLAG_KEEP_SCREEN_ON`)
- **Left panel:** album art background with dark overlay, song title + artist, auto-scrolling synced lyrics
- **Right panel:** play/pause, previous/next track, volume up/down
- **Synced lyrics** fetched from [LRCLIB](https://lrclib.net) — free, no API key required
- **Works with any app** that publishes a media session (Spotify, YouTube Music, local players, etc.)

## Requirements

- Android 8.0+ (API 26)
- A music app that exposes a media session (most do)
- **Notification Access** granted to LyricDeck (one-time setup, prompted on first launch)

## Getting Started

1. Open the project root (`workout screen/`) in Android Studio
2. Let Gradle sync complete
3. Run on a device or emulator
4. On first launch, tap **Open Notification Settings**, enable **LyricDeck**, then go back

## Project Structure

```
app/src/main/java/com/voidpp/lyricdeck/
├── MainActivity.kt           # Entry point; handles permission check and screen-on flag
├── MainViewModel.kt          # Combines media session + lyrics + audio into UiState
├── model/
│   ├── SongInfo.kt           # Title, artist, album art, duration
│   └── LyricLine.kt          # Timestamp (ms) + text for one lyric line
├── lyrics/
│   ├── LyricsProvider.kt     # Interface — swap this to change the lyrics source
│   ├── LrcLibProvider.kt     # LRCLIB implementation (exact-match → search fallback)
│   ├── LrcParser.kt          # Parses [mm:ss.xxx] LRC format into LyricLine list
│   └── LyricsRepository.kt   # In-memory cache on top of any LyricsProvider
├── media/
│   ├── MediaSessionTracker.kt        # Wraps MediaSessionManager; exposes StateFlows
│   └── WorkoutNotificationListener.kt # Required so getActiveSessions() can read other apps
└── ui/
    ├── MainScreen.kt          # Root composable: permission gate or 50/50 Row layout
    ├── LyricsPanel.kt         # Left half: album art bg, title/artist, scrolling lyrics
    ├── ControlsPanel.kt       # Right half: volume and playback buttons
    └── theme/Theme.kt         # Dark Material3 color scheme
```

## Swapping the Lyrics Provider

`LyricsProvider` is a single-method interface:

```kotlin
interface LyricsProvider {
    suspend fun getLyrics(title: String, artist: String, durationMs: Long?): List<LyricLine>?
}
```

To use a different source (e.g. Musixmatch, Genius), implement this interface and pass your class to `LyricsRepository` in `MainViewModel`:

```kotlin
private val lyricsRepository = LyricsRepository(YourCustomProvider())
```

## Tech Stack

| Library | Version | Purpose |
|---|---|---|
| Kotlin | 2.0.0 | Language |
| Jetpack Compose + BOM | 2024.09.00 | UI |
| Material3 | via BOM | Design system |
| Retrofit + Gson | 2.11.0 | LRCLIB HTTP calls |
| Coil | 2.7.0 | Album art loading |
| Coroutines + Flow | 1.8.1 | Async + reactive state |
| Lifecycle ViewModel | 2.8.4 | State management |
