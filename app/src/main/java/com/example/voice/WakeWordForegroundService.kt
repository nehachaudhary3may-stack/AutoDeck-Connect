package com.example.voice

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow

/**
 * Process-wide coordinator owning the single [VoskWakeWordEngine] instance so AutoDeck
 * strictly enforces one microphone session at a time and never spawns duplicate listeners.
 */
object WakeWordServiceCoordinator {

    @Volatile
    private var engineInstance: VoskWakeWordEngine? = null

    private val _userDisabledFromNotification = MutableSharedFlow<Unit>(extraBufferCapacity = 2)
    val userDisabledFromNotification: SharedFlow<Unit> = _userDisabledFromNotification.asSharedFlow()

    fun engine(context: Context): VoskWakeWordEngine {
        return engineInstance ?: synchronized(this) {
            engineInstance ?: VoskWakeWordEngine(context.applicationContext).also {
                engineInstance = it
            }
        }
    }

    internal fun notifyDisabledFromNotification() {
        _userDisabledFromNotification.tryEmit(Unit)
    }

    fun startForegroundWakeWord(
        context: Context,
        modelDirPath: String,
        languageTag: String
    ): Boolean {
        val appContext = context.applicationContext
        if (ContextCompat.checkSelfPermission(
                appContext,
                Manifest.permission.RECORD_AUDIO
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            return false
        }

        val intent = Intent(appContext, WakeWordForegroundService::class.java).apply {
            action = WakeWordForegroundService.ACTION_START_WAKE_WORD
            putExtra(WakeWordForegroundService.EXTRA_MODEL_DIR_PATH, modelDirPath)
            putExtra(WakeWordForegroundService.EXTRA_LANGUAGE_TAG, languageTag)
        }

        return runCatching {
            ContextCompat.startForegroundService(appContext, intent)
            true
        }.onFailure { ex ->
            // Android 14+ blocks starting microphone FGS from background states; fail safely without crashing.
            Log.w(TAG, "Unable to start WakeWordForegroundService: ${ex.message}")
        }.getOrDefault(false)
    }

    fun stopForegroundWakeWord(context: Context, releaseModel: Boolean = true) {
        val appContext = context.applicationContext
        engineInstance?.stopCompletely(releaseModel = releaseModel)
        runCatching {
            appContext.stopService(Intent(appContext, WakeWordForegroundService::class.java))
        }
    }

    private const val TAG = "WakeWordCoordinator"
}

/**
 * Android 14+ compliant Microphone Foreground Service for AutoDeck's opt-in local "Creta"
 * wake-word listener.
 *
 * Compliance & privacy rules:
 * - Declared with android:foregroundServiceType="microphone" and android:exported="false".
 * - Started ONLY when the user has enabled Wake Word, granted RECORD_AUDIO, imported a local
 *   Vosk model, and AutoDeck is in the foreground.
 * - Shows a clear, silent, low-importance status notification with a one-tap Turn Off action.
 * - Immediately releases AudioRecord & Vosk native resources when stopped or disabled.
 */
class WakeWordForegroundService : Service() {

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        ensureNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP_FROM_NOTIFICATION -> {
                WakeWordServiceCoordinator.engine(this).stopCompletely(releaseModel = true)
                WakeWordServiceCoordinator.notifyDisabledFromNotification()
                stopForegroundCompat()
                stopSelf()
                return START_NOT_STICKY
            }

            ACTION_STOP -> {
                WakeWordServiceCoordinator.engine(this).stopCompletely(releaseModel = true)
                stopForegroundCompat()
                stopSelf()
                return START_NOT_STICKY
            }

            ACTION_START_WAKE_WORD -> {
                val modelPath = intent.getStringExtra(EXTRA_MODEL_DIR_PATH).orEmpty()
                val languageTag = intent.getStringExtra(EXTRA_LANGUAGE_TAG)
                    ?: VoiceLanguageRegistry.DEFAULT_LANGUAGE_TAG

                if (!hasRecordAudioPermission() || modelPath.isBlank()) {
                    stopForegroundCompat()
                    stopSelf()
                    return START_NOT_STICKY
                }

                val promoted = promoteToMicrophoneForeground()
                if (!promoted) {
                    stopSelf()
                    return START_NOT_STICKY
                }

                WakeWordServiceCoordinator.engine(this).startWakeWordListening(
                    modelDirPath = modelPath,
                    languageTag = languageTag
                )
                return START_NOT_STICKY
            }

            else -> {
                stopSelf()
                return START_NOT_STICKY
            }
        }
    }

    override fun onDestroy() {
        WakeWordServiceCoordinator.engine(this).stopCompletely(releaseModel = false)
        super.onDestroy()
    }

    private fun hasRecordAudioPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
    }

    private fun promoteToMicrophoneForeground(): Boolean {
        return runCatching {
            val notification = buildNotification()
            val serviceType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
            } else {
                0
            }
            ServiceCompat.startForeground(this, NOTIFICATION_ID, notification, serviceType)
            true
        }.onFailure { ex ->
            Log.e(TAG, "startForeground(microphone) rejected by Android: ${ex.message}")
        }.getOrDefault(false)
    }

    private fun stopForegroundCompat() {
        runCatching {
            ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        }
    }

    private fun ensureNotificationChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = getSystemService(NotificationManager::class.java) ?: return
        val channel = NotificationChannel(
            CHANNEL_ID,
            getString(R.string.wake_word_notification_channel_name),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = getString(R.string.wake_word_notification_channel_desc)
            setShowBadge(false)
            setSound(null, null)
            enableVibration(false)
        }
        manager.createNotificationChannel(channel)
    }

    private fun buildNotification(): Notification {
        val openHomeIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPendingIntent = PendingIntent.getActivity(
            this,
            101,
            openHomeIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = Intent(this, WakeWordForegroundService::class.java).apply {
            action = ACTION_STOP_FROM_NOTIFICATION
        }
        val stopPendingIntent = PendingIntent.getService(
            this,
            102,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(getString(R.string.wake_word_notification_title))
            .setContentText(getString(R.string.wake_word_notification_text))
            .setOngoing(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setContentIntent(contentPendingIntent)
            .addAction(
                0,
                getString(R.string.wake_word_notification_stop),
                stopPendingIntent
            )
            .build()
    }

    companion object {
        private const val TAG = "WakeWordFGS"
        private const val CHANNEL_ID = "autodeck_wake_word_channel"
        private const val NOTIFICATION_ID = 4208

        const val ACTION_START_WAKE_WORD = "com.example.voice.ACTION_START_WAKE_WORD"
        const val ACTION_STOP = "com.example.voice.ACTION_STOP"
        const val ACTION_STOP_FROM_NOTIFICATION = "com.example.voice.ACTION_STOP_FROM_NOTIFICATION"
        const val EXTRA_MODEL_DIR_PATH = "extra_model_dir_path"
        const val EXTRA_LANGUAGE_TAG = "extra_language_tag"
    }
}
