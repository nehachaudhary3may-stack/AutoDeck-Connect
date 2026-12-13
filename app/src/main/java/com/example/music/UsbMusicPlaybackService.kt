package com.example.music

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R

/**
 * Android 9–16 compatible Foreground Service (`mediaPlayback`) that keeps AutoDeck's native
 * USB Music Player running smoothly in the background when returning to the Home Screen or
 * opening another app, with rich Android [Notification.MediaStyle] transport controls.
 */
class UsbMusicPlaybackService : Service() {

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        ensureNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val engine = UsbMusicEngine.getInstance(applicationContext)
        when (intent?.action) {
            ACTION_PLAY_PAUSE -> engine.togglePlayPause()
            ACTION_NEXT -> engine.skipNext(userInitiated = true)
            ACTION_PREV -> engine.skipPrevious()
            ACTION_STOP -> {
                engine.stopPlayback()
                stopForegroundCompat()
                stopSelf()
                return START_NOT_STICKY
            }
        }

        val pb = engine.uiState.value.playback
        if (pb.currentTrack == null) {
            stopForegroundCompat()
            stopSelf()
            return START_NOT_STICKY
        }

        val notification = buildMediaNotification(pb, engine.mediaSessionToken)
        if (pb.isPlaying || intent?.action == ACTION_START_OR_UPDATE) {
            startForegroundCompat(notification)
        } else {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            nm?.notify(NOTIFICATION_ID, notification)
        }
        isRunning = true
        return START_STICKY
    }

    override fun onDestroy() {
        isRunning = false
        super.onDestroy()
    }

    private fun startForegroundCompat(notification: Notification) {
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(
                    NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
                )
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }
        }
    }

    private fun stopForegroundCompat() {
        isRunning = false
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                stopForeground(STOP_FOREGROUND_REMOVE)
            } else {
                @Suppress("DEPRECATION")
                stopForeground(true)
            }
        }
    }

    private fun buildMediaNotification(
        pb: UsbMusicPlaybackState,
        sessionToken: android.media.session.MediaSession.Token?
    ): Notification {
        val track = pb.currentTrack
        val openAppIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_OPEN_USB_MUSIC, true)
        }
        val contentPi = PendingIntent.getActivity(
            this,
            REQ_OPEN,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val prevAction = Notification.Action.Builder(
            android.R.drawable.ic_media_previous,
            getString(R.string.cd_previous_track),
            serviceActionPendingIntent(ACTION_PREV, REQ_PREV)
        ).build()

        val playPauseAction = Notification.Action.Builder(
            if (pb.isPlaying) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play,
            getString(R.string.cd_play_pause),
            serviceActionPendingIntent(ACTION_PLAY_PAUSE, REQ_PLAY_PAUSE)
        ).build()

        val nextAction = Notification.Action.Builder(
            android.R.drawable.ic_media_next,
            getString(R.string.cd_next_track),
            serviceActionPendingIntent(ACTION_NEXT, REQ_NEXT)
        ).build()

        val stopAction = Notification.Action.Builder(
            android.R.drawable.ic_menu_close_clear_cancel,
            getString(R.string.music_notif_stop),
            serviceActionPendingIntent(ACTION_STOP, REQ_STOP)
        ).build()

        val mediaStyle = Notification.MediaStyle()
            .setShowActionsInCompactView(0, 1, 2)
        if (sessionToken != null) {
            mediaStyle.setMediaSession(sessionToken)
        }

        val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Notification.Builder(this, CHANNEL_ID)
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(this)
        }

        return builder
            .setSmallIcon(android.R.drawable.ic_media_play)
            .setContentTitle(track?.title ?: getString(R.string.music_screen_title))
            .setContentText(track?.artist ?: getString(R.string.music_usb_badge))
            .setSubText(track?.album?.takeIf { it.isNotBlank() })
            .setLargeIcon(pb.currentArtwork)
            .setContentIntent(contentPi)
            .setOngoing(pb.isPlaying)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .addAction(prevAction)
            .addAction(playPauseAction)
            .addAction(nextAction)
            .addAction(stopAction)
            .setStyle(mediaStyle)
            .build()
    }

    private fun serviceActionPendingIntent(action: String, requestCode: Int): PendingIntent {
        val intent = Intent(this, UsbMusicPlaybackService::class.java).apply {
            this.action = action
        }
        return PendingIntent.getService(
            this,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun ensureNotificationChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        if (nm.getNotificationChannel(CHANNEL_ID) != null) return
        val channel = NotificationChannel(
            CHANNEL_ID,
            getString(R.string.music_notif_channel_name),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = getString(R.string.music_notif_channel_desc)
            setShowBadge(false)
        }
        nm.createNotificationChannel(channel)
    }

    companion object {
        const val EXTRA_OPEN_USB_MUSIC = "com.example.music.OPEN_USB_MUSIC"
        private const val CHANNEL_ID = "autodeck_usb_music_playback"
        private const val NOTIFICATION_ID = 4208

        private const val ACTION_START_OR_UPDATE = "com.example.music.ACTION_START_OR_UPDATE"
        private const val ACTION_PLAY_PAUSE = "com.example.music.ACTION_PLAY_PAUSE"
        private const val ACTION_NEXT = "com.example.music.ACTION_NEXT"
        private const val ACTION_PREV = "com.example.music.ACTION_PREV"
        private const val ACTION_STOP = "com.example.music.ACTION_STOP"

        private const val REQ_OPEN = 100
        private const val REQ_PREV = 101
        private const val REQ_PLAY_PAUSE = 102
        private const val REQ_NEXT = 103
        private const val REQ_STOP = 104

        @Volatile
        var isRunning: Boolean = false
            private set

        fun startOrUpdate(context: Context) {
            val intent = Intent(context, UsbMusicPlaybackService::class.java).apply {
                action = ACTION_START_OR_UPDATE
            }
            runCatching {
                ContextCompat.startForegroundService(context, intent)
            }
        }

        fun updateNotificationIfRunning(context: Context) {
            if (!isRunning) return
            val intent = Intent(context, UsbMusicPlaybackService::class.java).apply {
                action = ACTION_START_OR_UPDATE
            }
            runCatching { context.startService(intent) }
        }

        fun stop(context: Context) {
            if (!isRunning) return
            runCatching {
                context.stopService(Intent(context, UsbMusicPlaybackService::class.java))
            }
            isRunning = false
        }
    }
}
