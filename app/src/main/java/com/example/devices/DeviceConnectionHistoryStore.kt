package com.example.devices

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/**
 * Offline local store for real Bluetooth & USB device connection history.
 * Capped at 40 entries; never seeds fabricated past events.
 */
class DeviceConnectionHistoryStore(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    @Synchronized
    fun readHistory(): List<DeviceConnectionHistoryEntry> =
        decode(prefs.getString(KEY_HISTORY_JSON, null))

    @Synchronized
    fun appendEvents(events: List<DeviceConnectionHistoryEntry>): List<DeviceConnectionHistoryEntry> {
        if (events.isEmpty()) return readHistory()
        val combined = (events.sortedByDescending { it.timestampMs } + readHistory())
            .distinctBy { it.id }
            .take(MAX_HISTORY_ENTRIES)
        prefs.edit().putString(KEY_HISTORY_JSON, encode(combined)).apply()
        return combined
    }

    @Synchronized
    fun clearAll() {
        prefs.edit().remove(KEY_HISTORY_JSON).apply()
    }

    companion object {
        private const val PREFS_NAME = "autodeck_device_history"
        private const val KEY_HISTORY_JSON = "connection_history_json"
        private const val MAX_HISTORY_ENTRIES = 40

        fun encode(entries: List<DeviceConnectionHistoryEntry>): String {
            val arr = JSONArray()
            entries.take(MAX_HISTORY_ENTRIES).forEach { entry ->
                arr.put(
                    JSONObject().apply {
                        put("id", entry.id)
                        put("deviceKey", entry.deviceKey)
                        put("deviceName", entry.deviceName)
                        put("transport", entry.transport.key)
                        put("eventType", entry.eventType.key)
                        put("timestampMs", entry.timestampMs)
                        put("detail", entry.detail)
                    }
                )
            }
            return arr.toString()
        }

        fun decode(rawJson: String?): List<DeviceConnectionHistoryEntry> {
            if (rawJson.isNullOrBlank()) return emptyList()
            return runCatching {
                val arr = JSONArray(rawJson)
                buildList<DeviceConnectionHistoryEntry> {
                    for (i in 0 until arr.length()) {
                        val obj = arr.optJSONObject(i) ?: continue
                        val id = obj.optString("id").trim()
                        val name = obj.optString("deviceName").trim()
                        if (id.isEmpty() || name.isEmpty()) continue
                        val transportKey = obj.optString("transport")
                        val transport = ManagedDeviceTransport.entries
                            .firstOrNull { it.key.equals(transportKey, ignoreCase = true) }
                            ?: ManagedDeviceTransport.USB
                        add(
                            DeviceConnectionHistoryEntry(
                                id = id,
                                deviceKey = obj.optString("deviceKey"),
                                deviceName = name,
                                transport = transport,
                                eventType = DeviceConnectionEventType.fromKey(obj.optString("eventType")),
                                timestampMs = obj.optLong("timestampMs", 0L),
                                detail = obj.optString("detail")
                            )
                        )
                    }
                }.take(MAX_HISTORY_ENTRIES)
            }.getOrDefault(emptyList())
        }
    }
}
