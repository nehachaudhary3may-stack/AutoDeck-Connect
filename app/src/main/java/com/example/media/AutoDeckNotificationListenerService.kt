package com.example.media

import android.app.Notification
import android.content.pm.PackageManager
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.example.notifications.SmartNotificationItem
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.lang.ref.WeakReference
import java.util.concurrent.ConcurrentHashMap

/**
 * Unified NotificationListenerService serving BOTH:
 * 1. AutoDeck's MediaSessionBridge (live third-party track metadata, album art, progress)
 * 2. AutoDeck's local Smart Notification Panel (real device notifications, kept 100% on-device)
 *
 * No extra background service is introduced.
 */
class AutoDeckNotificationListenerService : NotificationListenerService() {

    private val appLabelCache = ConcurrentHashMap<String, String>()

    override fun onListenerConnected() {
        super.onListenerConnected()
        activeInstance = WeakReference(this)
        _isConnected.value = true
        publishCurrentNotifications()
        onListenerConnectedCallback?.invoke()
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        if (activeInstance?.get() === this) {
            activeInstance = null
        }
        _isConnected.value = false
        _activeNotifications.value = emptyList()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        super.onNotificationPosted(sbn)
        publishCurrentNotifications()
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        super.onNotificationRemoved(sbn)
        publishCurrentNotifications()
    }

    private fun publishCurrentNotifications() {
        val snapshot = runCatching { activeNotifications }.getOrNull() ?: emptyArray()
        val mapped = snapshot.mapNotNull { sbn -> mapStatusBarNotification(sbn) }
        _activeNotifications.value = mapped
    }

    private fun mapStatusBarNotification(sbn: StatusBarNotification): SmartNotificationItem? {
        val notification = sbn.notification ?: return null
        // Skip group summary shells when child notifications already carry actual messages
        if ((notification.flags and Notification.FLAG_GROUP_SUMMARY) != 0) {
            return null
        }
        val extras = notification.extras
        val rawTitle = extras?.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
        val rawBigText = extras?.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()?.trim().orEmpty()
        val rawText = extras?.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.trim().orEmpty()
        val messageBody = rawBigText.ifBlank { rawText }

        val pkg = sbn.packageName ?: return null
        val appName = resolveAppLabel(pkg)

        return SmartNotificationItem(
            key = sbn.key,
            packageName = pkg,
            appName = appName,
            title = rawTitle.ifBlank { appName },
            text = messageBody,
            postTimeMs = sbn.postTime,
            isClearable = sbn.isClearable,
            isOngoing = sbn.isOngoing,
            category = notification.category
        )
    }

    private fun resolveAppLabel(packageName: String): String {
        appLabelCache[packageName]?.let { return it }
        val resolved = runCatching {
            val appInfo = packageManager.getApplicationInfo(packageName, 0)
            packageManager.getApplicationLabel(appInfo)?.toString()?.trim()
        }.getOrNull().orEmpty().ifBlank {
            packageName.substringAfterLast('.')
                .replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() }
        }
        appLabelCache[packageName] = resolved
        return resolved
    }

    companion object {
        @Volatile
        private var activeInstance: WeakReference<AutoDeckNotificationListenerService>? = null

        private val _isConnected = MutableStateFlow(false)
        val isConnected: StateFlow<Boolean> = _isConnected.asStateFlow()

        private val _activeNotifications = MutableStateFlow<List<SmartNotificationItem>>(emptyList())
        val activeNotificationsFlow: StateFlow<List<SmartNotificationItem>> = _activeNotifications.asStateFlow()

        fun refreshFromSystem() {
            activeInstance?.get()?.publishCurrentNotifications()
        }

        fun dismissNotification(key: String): Boolean {
            val service = activeInstance?.get() ?: return false
            return runCatching {
                service.cancelNotification(key)
                service.publishCurrentNotifications()
                true
            }.getOrDefault(false)
        }

        fun dismissAllClearable(): Boolean {
            val service = activeInstance?.get() ?: return false
            return runCatching {
                val current = service.activeNotifications ?: emptyArray()
                current.filter { it.isClearable }.forEach { sbn ->
                    runCatching { service.cancelNotification(sbn.key) }
                }
                service.publishCurrentNotifications()
                true
            }.getOrDefault(false)
        }

        data class MediaNotificationFallback(
            val title: String,
            val artist: String,
            val album: String = ""
        )

        @Volatile
        var onListenerConnectedCallback: (() -> Unit)? = null

        fun findMediaNotificationFallback(packageName: String): MediaNotificationFallback? {
            if (packageName.isBlank()) return null
            val item = _activeNotifications.value.firstOrNull {
                it.packageName == packageName &&
                    (it.category == Notification.CATEGORY_TRANSPORT || it.isOngoing)
            } ?: return null
            val title = item.title.trim()
            val artist = item.text.trim()
            if (title.isBlank() && artist.isBlank()) return null
            return MediaNotificationFallback(title = title, artist = artist)
        }
    }
}
