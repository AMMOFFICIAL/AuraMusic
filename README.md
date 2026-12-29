# AURAMUSIC — Android Local Music Player

AuraMusic is a native Android music player with a polished, iPhone-inspired interface. It plays audio files indexed by Android MediaStore and stores playlists, listening history, and appearance preferences locally.

## Implemented features

- Home dashboard and recently added tracks
- Local music library scanner with Android audio permission handling
- Search across song title, artist, and album
- ExoPlayer playback engine with seek, previous/next, shuffle, repeat, and queue selection
- Mini-player and full-screen player
- Foreground playback service, notification actions, and lock-screen media session controls
- Device audio equalizer with per-band controls when supported by the device
- Live FFT audio visualizer using Android's Visualizer effect (device/session permission dependent)
- Sleep timer
- Import and time-sync local `.lrc` lyrics or plain text lyrics
- Persistent playlists stored in Room; create, delete, add songs, and play a playlist
- Listening statistics: playback history, unique tracks, and most played tracks
- Dark/light appearance persisted using DataStore
- Animated Android 12+ splash screen, vector app icon, Android manifest, Gradle build configuration, and setup documentation

## Requirements

- Android Studio with Android SDK Platform 35
- JDK 17 or newer
- Internet access for the first Gradle dependency download
- Android 6.0 (API 23) or newer

## Open and build

1. Extract `AURAMUSIC_FULL_PROJECT.zip`.
2. Open the extracted `AURAMUSIC` folder in Android Studio.
3. Allow Gradle sync and install Android SDK 35 if Android Studio requests it.
4. Select **Build > Build Bundle(s) / APK(s) > Build APK(s)**.

On Linux/macOS or Termux with a JDK, curl/wget, and unzip:

```bash
chmod +x gradlew
./gradlew assembleDebug
./gradlew assembleRelease
```

The included launcher downloads Gradle 8.9 on first use. APK output locations after a successful build:

- Debug: `app/build/outputs/apk/debug/app-debug.apk`
- Release: `app/build/outputs/apk/release/app-release-unsigned.apk`

The release APK is unsigned. Configure a signing key in Android Studio before distribution.

## First run

1. Install the debug APK.
2. Grant audio access so AuraMusic can scan local songs.
3. Grant notification permission on Android 13+ for visible playback notifications.
4. When opening the visualizer, optionally grant Android audio-capture permission; it is used for playback visualization, not for saving microphone recordings.
5. Tap the refresh icon to rescan the library when you add music.
6. Start a track, then open the mini-player to access playback, lyrics, and queue.
7. In Settings, enable the device equalizer, select a sleep timer, and switch appearance.
8. In Playlists, create a playlist, add local songs, and use Play to play its contents.

## Feature limitations

- AuraMusic is a local-file player. It does not include a licensed streaming catalogue, cloud sync, or online music downloads.
- Lyrics are imported from a local `.lrc` or text file; no third-party lyrics search service is bundled.
- Album artwork is currently represented by generated in-app artwork rather than embedded cover extraction.
- Equalizer and visualizer effects depend on the Android device's audio effect implementation and may be unavailable for some audio sessions. The visualizer asks for Android audio-capture permission because the platform protects audio-effect capture with that permission; it does not save microphone recordings.
- Playback statistics are recorded when the active track changes in the app; they are local and do not sync between devices.
- Sleep timer runs while the app process is alive; Android process termination can end an active countdown.
- Build and runtime validation must be completed on a machine with Android SDK 35 and a physical/emulated Android device.

## Project layout

- `app/src/main/java/com/auramusic/app/MainActivity.kt` — Compose UI and screen interactions
- `PlayerController.kt` — ExoPlayer engine, queue, shuffle/repeat, equalizer
- `PlaybackService.kt` — foreground playback notification and media session controls
- `MusicRepository.kt` — MediaStore audio scanner
- `PlaylistDatabase.kt` — Room playlists and play history
- `AuraPreferences.kt` — persistent theme preference
- `AudioVisualizer.kt` — Android FFT visualizer
- `MusicTrack.kt` — track model
