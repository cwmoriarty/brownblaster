package com.cwmoriarty.brownblaster.audio

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.support.v4.media.MediaMetadataCompat
import android.support.v4.media.session.MediaSessionCompat
import android.support.v4.media.session.PlaybackStateCompat
import androidx.core.app.NotificationCompat
import androidx.media.app.NotificationCompat.MediaStyle
import com.cwmoriarty.brownblaster.BrownBlasterApplication
import com.cwmoriarty.brownblaster.MainActivity
import com.cwmoriarty.brownblaster.R

class BrownNoisePlaybackService : Service() {
    companion object {
        const val ACTION_START_OR_UPDATE = "com.cwmoriarty.brownblaster.action.START_OR_UPDATE"
        const val ACTION_TOGGLE = "com.cwmoriarty.brownblaster.action.TOGGLE"
        const val ACTION_STOP = "com.cwmoriarty.brownblaster.action.STOP"

        private const val CHANNEL_ID = "brownblaster_playback"
        private const val NOTIFICATION_ID = 3201
    }

    private var mediaSession: MediaSessionCompat? = null

    private val engine: BrownNoiseEngine
        get() = (application as BrownBlasterApplication).engine

    override fun onCreate() {
        super.onCreate()
        ensureNotificationChannel()

        mediaSession = MediaSessionCompat(this, "BrownBlasterSession").apply {
            setCallback(
                object : MediaSessionCompat.Callback() {
                    override fun onPlay() {
                        if (!engine.uiState.value.isPlaying) engine.start()
                    }

                    override fun onPause() {
                        if (engine.uiState.value.isPlaying) engine.stop()
                    }

                    override fun onStop() {
                        if (engine.uiState.value.isPlaying) engine.stop()
                    }
                },
            )
            setMetadata(
                MediaMetadataCompat.Builder()
                    .putString(MediaMetadataCompat.METADATA_KEY_TITLE, "Brown Noise")
                    .putString(MediaMetadataCompat.METADATA_KEY_ARTIST, "BrownBlaster")
                    .build(),
            )
            isActive = true
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_TOGGLE -> {
                engine.togglePlayback()
            }
            ACTION_STOP -> {
                updatePlaybackState(isPlaying = false)
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_START_OR_UPDATE, null -> {
                val state = engine.uiState.value
                val isPlaying = state.isPlaying
                val title = if (state.isKerfMode) "BraunPflaster Synth" else "Brown Noise"
                val artist = if (state.isKerfMode) "BraunPflaster" else "BrownBlaster"
                updateMetadata(title = title, artist = artist)
                updatePlaybackState(isPlaying = isPlaying)
                val notification = buildNotification(isPlaying = isPlaying, title = title, artist = artist)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    startForeground(
                        NOTIFICATION_ID,
                        notification,
                        ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK,
                    )
                } else {
                    startForeground(NOTIFICATION_ID, notification)
                }
            }
        }
        return START_STICKY
    }

    override fun onDestroy() {
        mediaSession?.isActive = false
        mediaSession?.release()
        mediaSession = null
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun updateMetadata(title: String, artist: String) {
        mediaSession?.setMetadata(
            MediaMetadataCompat.Builder()
                .putString(MediaMetadataCompat.METADATA_KEY_TITLE, title)
                .putString(MediaMetadataCompat.METADATA_KEY_ARTIST, artist)
                .build(),
        )
    }

    private fun updatePlaybackState(isPlaying: Boolean) {
        val state = if (isPlaying) PlaybackStateCompat.STATE_PLAYING else PlaybackStateCompat.STATE_PAUSED
        mediaSession?.setPlaybackState(
            PlaybackStateCompat.Builder()
                .setActions(
                    PlaybackStateCompat.ACTION_PLAY or
                        PlaybackStateCompat.ACTION_PAUSE or
                        PlaybackStateCompat.ACTION_PLAY_PAUSE or
                        PlaybackStateCompat.ACTION_STOP,
                )
                .setState(state, PlaybackStateCompat.PLAYBACK_POSITION_UNKNOWN, if (isPlaying) 1.0f else 0.0f)
                .build(),
        )
    }

    private fun buildNotification(isPlaying: Boolean, title: String, artist: String): Notification {
        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val toggleIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, BrownNoisePlaybackService::class.java).setAction(ACTION_TOGGLE),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val actionIcon = if (isPlaying) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play
        val actionTitle = if (isPlaying) "Pause" else "Play"

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_brownblaster)
            .setContentTitle(title)
            .setContentText(artist)
            .setContentIntent(openIntent)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(isPlaying)
            .setSilent(true)
            .addAction(actionIcon, actionTitle, toggleIntent)
            .setStyle(
                MediaStyle()
                    .setMediaSession(mediaSession?.sessionToken)
                    .setShowActionsInCompactView(0),
            )
            .build()
    }

    private fun ensureNotificationChannel() {
        val nm = getSystemService(NotificationManager::class.java) ?: return
        val existing = nm.getNotificationChannel(CHANNEL_ID)
        if (existing != null) return
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Playback",
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = "BrownBlaster playback controls"
            setShowBadge(false)
        }
        nm.createNotificationChannel(channel)
    }
}
