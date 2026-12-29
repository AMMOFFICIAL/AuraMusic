# Feature implementation matrix

| Feature | Implementation |
|---|---|
| Home / library / search | Compose screens; MediaStore-backed |
| App icon / splash | Vector icon + AndroidX splash screen |
| Music playback | Media3 ExoPlayer |
| Mini player / full player | Implemented |
| Queue | Display and select queued tracks |
| Shuffle / repeat | ExoPlayer modes |
| Background playback | Foreground service |
| Notification / lock screen | Notification actions + MediaSessionCompat |
| Playlist | Room persistence; create, delete, add tracks, play |
| Lyrics | Local LRC/text import with timestamp sync |
| Equalizer | Android Equalizer per-band controls |
| Visualizer | Android Visualizer FFT capture |
| Sleep timer | In-app countdown that pauses playback |
| Statistics | Local play history, unique tracks, most played |
| Theme | Dark/light mode persisted by DataStore |
| Cloud/streaming | Not included; requires external licensing/provider |
| Online lyrics | Not included; local import supported |
| Embedded cover art | Not included |
