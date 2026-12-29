package com.auramusic.app

import android.app.*
import android.content.*
import android.os.*
import androidx.core.app.NotificationCompat
import androidx.media.app.NotificationCompat.MediaStyle
import android.support.v4.media.session.MediaSessionCompat
import android.support.v4.media.session.PlaybackStateCompat

class PlaybackService : Service() {
    private var session: MediaSessionCompat? = null
    private val handler = Handler(Looper.getMainLooper())
    private val ticker = object : Runnable {
        override fun run() {
            PlayerController.tick()
            updateNotification()
            handler.postDelayed(this, 1000)
        }
    }
    override fun onCreate() {
        super.onCreate()
        createChannel()
        session = MediaSessionCompat(this, "AuraMusicSession").apply {
            setCallback(object : MediaSessionCompat.Callback() {
                override fun onPlay() = PlayerController.toggle()
                override fun onPause() = PlayerController.pause()
                override fun onSkipToNext() = PlayerController.next()
                override fun onSkipToPrevious() = PlayerController.previous()
            })
            isActive = true
        }
        startForeground(NOTIFICATION_ID, buildNotification())
        handler.post(ticker)
    }
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        updateNotification()
        return START_STICKY
    }
    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= 26) {
            val channel = NotificationChannel(CHANNEL_ID, "Music playback", NotificationManager.IMPORTANCE_LOW)
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }
    private fun buildNotification(): android.app.Notification {
        val track = PlayerController.current.value
        val playing = PlayerController.playing.value
        val playIntent = PendingIntent.getBroadcast(this, 1, Intent(this, PlaybackActionReceiver::class.java).setAction("com.auramusic.PLAY_PAUSE"), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val nextIntent = PendingIntent.getBroadcast(this, 2, Intent(this, PlaybackActionReceiver::class.java).setAction("com.auramusic.NEXT"), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val state = if (playing) PlaybackStateCompat.STATE_PLAYING else PlaybackStateCompat.STATE_PAUSED
        session?.setMetadata(android.support.v4.media.MediaMetadataCompat.Builder()
            .putString(android.support.v4.media.MediaMetadataCompat.METADATA_KEY_TITLE, track?.title ?: "AuraMusic")
            .putString(android.support.v4.media.MediaMetadataCompat.METADATA_KEY_ARTIST, track?.artist ?: "Ready to play")
            .build())
        session?.setPlaybackState(PlaybackStateCompat.Builder().setState(state, PlayerController.position.value, if (playing) 1f else 0f)
            .setActions(PlaybackStateCompat.ACTION_PLAY or PlaybackStateCompat.ACTION_PAUSE or PlaybackStateCompat.ACTION_SKIP_TO_NEXT or PlaybackStateCompat.ACTION_SKIP_TO_PREVIOUS).build())
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_aura).setContentTitle(track?.title ?: "AuraMusic")
            .setContentText(track?.artist ?: "Your music, your moment")
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC).setOnlyAlertOnce(true)
            .addAction(android.R.drawable.ic_media_previous, "Previous", actionPending("PREVIOUS"))
            .addAction(if (playing) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play, if (playing) "Pause" else "Play", playIntent)
            .addAction(android.R.drawable.ic_media_next, "Next", nextIntent)
            .setStyle(MediaStyle().setMediaSession(session?.sessionToken).setShowActionsInCompactView(0, 1, 2))
            .build()
    }
    private fun actionPending(action: String) = PendingIntent.getBroadcast(this, 3, Intent(this, PlaybackActionReceiver::class.java).setAction("com.auramusic.$action"), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    private fun updateNotification() {
        val manager = getSystemService(NotificationManager::class.java)
        manager.notify(NOTIFICATION_ID, buildNotification())
    }
    override fun onDestroy() { handler.removeCallbacks(ticker); session?.release(); super.onDestroy() }
    override fun onBind(intent: Intent?): IBinder? = null
    companion object { const val CHANNEL_ID = "auramusic_playback"; const val NOTIFICATION_ID = 41 }
}

class PlaybackActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            "com.auramusic.PLAY_PAUSE" -> PlayerController.toggle()
            "com.auramusic.NEXT" -> PlayerController.next()
            "com.auramusic.PREVIOUS" -> PlayerController.previous()
        }
    }
}
