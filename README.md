# VibeMusic (mp3Play)

VibeMusic is a modern, feature-rich Android Music Player built with Jetpack Compose. It seamlessly integrates local music playback with high-quality YouTube streaming and downloading capabilities.

## 🚀 Features

- **Hybrid Playback**: Play your local MP3 files alongside millions of tracks from YouTube.
- **YouTube Streaming**: High-quality audio streaming directly from YouTube with search functionality.
- **MP3 Downloader**: Save your favorite YouTube tracks for offline listening.
- **Smart Persistence**: Your "Recently Played", "Favorites", and "Play Next" queue are saved permanently, even for streaming content.
- **Advanced Audio Engine**:
  - Integrated 5-band Equalizer.
  - Bass Boost, Virtualizer, and Reverb effects.
  - Media3 (ExoPlayer) backend for stable playback.
- **Modern UI/UX**:
  - Material 3 Design with dynamic colors.
  - Auto-hiding Mini Player with swipe gestures.
  - Intelligent search with top results and artist discovery.
  - Network speed monitor for streaming.
- **Customizable**: Sleep timer, audio quality settings, and music folder selection.

## 🛠 Tech Stack

- **UI**: Jetpack Compose, Material 3
- **Playback**: AndroidX Media3 (ExoPlayer)
- **Networking**: OkHttp, Jsoup (for YouTube metadata)
- **Streaming Engine**: youtube-dl-android (FFmpeg)
- **Image Loading**: Coil
- **Concurrency**: Kotlin Coroutines & Flow
- **Data**: SharedPreferences with Gson for JSON persistence

## 📦 Build Instructions

1. Clone the repository.
2. Open with **Android Studio Ladybug** or newer.
3. Ensure you have the Android SDK for API 36 (or 34+) installed.
4. Add your signing credentials to `local.properties` if you plan to build a release APK.
5. Build and run on an ARM-based device (armeabi-v7a or arm64-v8a).

---
*Developed with ❤️ for the ultimate music experience.*
