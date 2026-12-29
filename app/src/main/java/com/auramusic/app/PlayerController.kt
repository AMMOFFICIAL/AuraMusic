package com.auramusic.app

import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import android.media.audiofx.Equalizer
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.exoplayer.ExoPlayer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

object PlayerController {
    private var player: ExoPlayer? = null
    private val _current = MutableStateFlow<MusicTrack?>(null)
    val current = _current.asStateFlow()
    private val _playing = MutableStateFlow(false)
    val playing = _playing.asStateFlow()
    private val _position = MutableStateFlow(0L)
    val position = _position.asStateFlow()
    private val _duration = MutableStateFlow(0L)
    val duration = _duration.asStateFlow()
    private val _queue = MutableStateFlow<List<MusicTrack>>(emptyList())
    val queue = _queue.asStateFlow()
    private var index = 0
    private var shuffleEnabled = false
    private var repeatSetting = androidx.media3.common.Player.REPEAT_MODE_OFF
    var equalizer: Equalizer? = null
        private set

    fun initialize(context: Context): ExoPlayer {
        if (player == null) {
            player = ExoPlayer.Builder(context.applicationContext).build().also { exo ->
                exo.addListener(object : androidx.media3.common.Player.Listener {
                    override fun onIsPlayingChanged(isPlaying: Boolean) { _playing.value = isPlaying }
                    override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                        _current.value = _queue.value.getOrNull(exo.currentMediaItemIndex)
                        _duration.value = exo.duration.coerceAtLeast(0)
                    }
                    override fun onPlaybackStateChanged(playbackState: Int) {
                        _duration.value = exo.duration.coerceAtLeast(0)
                    }
                })
            }
        }
        return player!!
    }

    fun play(context: Context, tracks: List<MusicTrack>, start: Int = 0) {
        if (tracks.isEmpty()) return
        val exo = initialize(context)
        _queue.value = tracks
        index = start.coerceIn(0, tracks.lastIndex)
        exo.shuffleModeEnabled = shuffleEnabled
        exo.repeatMode = repeatSetting
        exo.setMediaItems(tracks.map { track ->
            MediaItem.Builder().setUri(track.uri).setMediaMetadata(
                MediaMetadata.Builder().setTitle(track.title).setArtist(track.artist).setAlbumTitle(track.album).build()
            ).build()
        }, index, 0L)
        exo.prepare()
        exo.play()
        _current.value = tracks[index]
        ContextCompat.startForegroundService(context, Intent(context, PlaybackService::class.java))
    }

    fun toggle() { player?.let { if (it.isPlaying) it.pause() else it.play() } }
    fun pause() { player?.pause() }
    fun next() { player?.seekToNextMediaItem() }
    fun playQueueItem(context: Context, itemIndex: Int) { val items = _queue.value; if (items.isNotEmpty()) play(context, items, itemIndex) }
    fun audioSessionId(): Int = player?.audioSessionId ?: 0
    fun previous() {
        player?.let { if (it.currentPosition > 3000) it.seekTo(0) else it.seekToPreviousMediaItem() }
    }
    fun seekTo(ms: Long) { player?.seekTo(ms) }
    fun tick() {
        player?.let {
            _position.value = it.currentPosition.coerceAtLeast(0)
            _duration.value = it.duration.coerceAtLeast(0)
        }
    }
    fun setVolume(value: Float) { player?.volume = value.coerceIn(0f, 1f) }
    fun toggleShuffle(): Boolean { shuffleEnabled = !shuffleEnabled; player?.shuffleModeEnabled = shuffleEnabled; return shuffleEnabled }
    fun cycleRepeat(): Int { repeatSetting = when (repeatSetting) { androidx.media3.common.Player.REPEAT_MODE_OFF -> androidx.media3.common.Player.REPEAT_MODE_ALL; androidx.media3.common.Player.REPEAT_MODE_ALL -> androidx.media3.common.Player.REPEAT_MODE_ONE; else -> androidx.media3.common.Player.REPEAT_MODE_OFF }; player?.repeatMode = repeatSetting; return repeatSetting }
    fun equalizerBandCount(): Int = runCatching { equalizer?.numberOfBands?.toInt() ?: 0 }.getOrDefault(0)
    fun equalizerRange(): ShortArray = runCatching { equalizer?.bandLevelRange ?: shortArrayOf(-1500, 1500) }.getOrDefault(shortArrayOf(-1500, 1500))
    fun equalizerBandLevel(index: Int): Short = runCatching { equalizer?.getBandLevel(index.toShort()) ?: 0 }.getOrDefault(0)
    fun setEqualizerBandLevel(index: Int, level: Short) { runCatching { equalizer?.setBandLevel(index.toShort(), level) } }
    fun equalizerBandFrequency(index: Int): Int = runCatching { (equalizer?.getCenterFreq(index.toShort()) ?: 0) / 1000 }.getOrDefault(0)
    fun attachEqualizer() {
        val session = player?.audioSessionId ?: return
        runCatching {
            equalizer?.release()
            equalizer = Equalizer(0, session).apply { enabled = true }
        }
    }
    fun release() { equalizer?.release(); equalizer = null; player?.release(); player = null }
}
