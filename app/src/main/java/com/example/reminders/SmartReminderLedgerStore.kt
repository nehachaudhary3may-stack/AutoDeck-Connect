package com.example.reminders

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate

/**
 * Persistent offline deduplication ledger and scheduled-document tracker.
 * Ensures AutoDeck never posts duplicate notifications across repeated app launches,
 * vehicle connection events, background checks, or device reboots.
 */
class SmartReminderLedgerStore(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    @Synchronized
    fun readLedger(): Map<String, ReminderLedgerRecord> {
        val raw = prefs.getString(KEY_LEDGER_JSON, null) ?: return emptyMap()
        return runCatching {
            val arr = JSONArray(raw)
            val result = linkedMapOf<String, ReminderLedgerRecord>()
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val key = obj.optString(F_DEDUPE_KEY, "")
                if (key.isBlank()) continue
                result[key] = ReminderLedgerRecord(
                    dedupeKey = key,
                    documentId = obj.optString(F_DOC_ID, ""),
                    expiryIso = obj.optString(F_EXPIRY_ISO, ""),
                    stageName = obj.optString(F_STAGE, ""),
                    lastDispatchedLocalDateIso = obj.optString(F_LAST_DATE, ""),
                    lastDispatchedEpochMs = obj.optLong(F_LAST_EPOCH, 0L)
                )
            }
            result
        }.getOrDefault(emptyMap())
    }

    @Synchronized
    fun recordDispatched(
        notifications: List<DueDocumentReminderNotification>,
        todayLocalDate: LocalDate,
        nowEpochMillis: Long
    ) {
        if (notifications.isEmpty()) return
        val mutable = readLedger().toMutableMap()
        val todayIso = todayLocalDate.toString()
        notifications.forEach { item ->
            mutable[item.dedupeKey] = ReminderLedgerRecord(
                dedupeKey = item.dedupeKey,
                documentId = item.documentId,
                expiryIso = item.expiryIso,
                stageName = item.stage.name,
                lastDispatchedLocalDateIso = todayIso,
                lastDispatchedEpochMs = nowEpochMillis
            )
        }
        writeLedgerLocked(mutable)
    }

    @Synchronized
    fun clearForDocument(documentId: String) {
        if (documentId.isBlank()) return
        val current = readLedger()
        val filtered = current.filterValues { it.documentId != documentId }
        if (filtered.size != current.size) {
            writeLedgerLocked(filtered)
        }
        clearSnoozeForDocument(documentId)
    }

    @Synchronized
    fun retainActiveDocumentsAndExpiries(activeDocExpiries: Map<String, String>): Set<String> {
        val current = readLedger()
        val changedExpiryDocIds = mutableSetOf<String>()
        current.values.forEach { rec ->
            val currentExpiry = activeDocExpiries[rec.documentId]
            if (currentExpiry != null && currentExpiry != rec.expiryIso) {
                changedExpiryDocIds.add(rec.documentId)
            }
        }
        val filtered = current.filterValues { rec ->
            val currentExpiry = activeDocExpiries[rec.documentId]
            currentExpiry != null && currentExpiry == rec.expiryIso
        }
        if (filtered.size != current.size) {
            writeLedgerLocked(filtered)
        }
        retainSnoozesForDocuments(activeDocExpiries.keys, changedExpiryDocIds)
        return changedExpiryDocIds
    }

    @Synchronized
    fun readAllSnoozes(): Map<String, Long> {
        val raw = prefs.getString(KEY_SNOOZES_JSON, null) ?: return emptyMap()
        return runCatching {
            val obj = JSONObject(raw)
            val result = linkedMapOf<String, Long>()
            val keys = obj.keys()
            while (keys.hasNext()) {
                val docId = keys.next()
                val untilMs = obj.optLong(docId, 0L)
                if (docId.isNotBlank() && untilMs > 0L) {
                    result[docId] = untilMs
                }
            }
            result
        }.getOrDefault(emptyMap())
    }

    @Synchronized
    fun readActiveSnoozedDocumentIds(nowEpochMillis: Long = System.currentTimeMillis()): Set<String> {
        val all = readAllSnoozes()
        if (all.isEmpty()) return emptySet()
        val active = all.filterValues { it > nowEpochMillis }
        if (active.size != all.size) {
            writeSnoozesLocked(active)
        }
        return active.keys.toSet()
    }

    @Synchronized
    fun snoozeDocument(
        documentId: String,
        untilEpochMillis: Long,
        synchronous: Boolean = false
    ) {
        if (documentId.isBlank()) return
        val mutable = readAllSnoozes().toMutableMap()
        mutable[documentId] = untilEpochMillis
        writeSnoozesLocked(mutable, synchronous = synchronous)
    }

    @Synchronized
    fun clearSnoozeForDocument(documentId: String) {
        if (documentId.isBlank()) return
        val current = readAllSnoozes()
        if (current.containsKey(documentId)) {
            val next = current.toMutableMap().apply { remove(documentId) }
            writeSnoozesLocked(next)
        }
    }

    @Synchronized
    private fun retainSnoozesForDocuments(activeDocIds: Set<String>, changedExpiryDocIds: Set<String>) {
        val current = readAllSnoozes()
        if (current.isEmpty()) return
        val filtered = current.filterKeys { docId ->
            docId in activeDocIds && docId !in changedExpiryDocIds
        }
        if (filtered.size != current.size) {
            writeSnoozesLocked(filtered)
        }
    }

    private fun writeSnoozesLocked(map: Map<String, Long>, synchronous: Boolean = false) {
        val obj = JSONObject()
        map.forEach { (docId, untilMs) ->
            obj.put(docId, untilMs)
        }
        val editor = prefs.edit().putString(KEY_SNOOZES_JSON, obj.toString())
        if (synchronous) editor.commit() else editor.apply()
    }

    @Synchronized
    fun clearAll() {
        prefs.edit()
            .remove(KEY_LEDGER_JSON)
            .remove(KEY_KNOWN_DOC_IDS)
            .remove(KEY_LAST_CHECK_EPOCH)
            .remove(KEY_LAST_TRIGGER)
            .remove(KEY_LAST_HEADLINES)
            .remove(KEY_SNOOZES_JSON)
            .apply()
    }

    @Synchronized
    fun readKnownDocumentIds(): Set<String> =
        prefs.getStringSet(KEY_KNOWN_DOC_IDS, emptySet())?.toSet() ?: emptySet()

    @Synchronized
    fun writeKnownDocumentIds(ids: Set<String>) {
        prefs.edit().putStringSet(KEY_KNOWN_DOC_IDS, ids.toSet()).apply()
    }

    @Synchronized
    fun saveLastCheckMetadata(
        epochMs: Long,
        triggerName: String,
        headlines: List<String>
    ) {
        prefs.edit()
            .putLong(KEY_LAST_CHECK_EPOCH, epochMs)
            .putString(KEY_LAST_TRIGGER, triggerName)
            .putString(KEY_LAST_HEADLINES, JSONArray(headlines).toString())
            .apply()
    }

    @Synchronized
    fun readLastCheckEpoch(): Long = prefs.getLong(KEY_LAST_CHECK_EPOCH, 0L)

    @Synchronized
    fun readLastTriggerName(): String = prefs.getString(KEY_LAST_TRIGGER, "") ?: ""

    private fun writeLedgerLocked(map: Map<String, ReminderLedgerRecord>) {
        val arr = JSONArray()
        map.values.take(120).forEach { rec ->
            arr.put(
                JSONObject().apply {
                    put(F_DEDUPE_KEY, rec.dedupeKey)
                    put(F_DOC_ID, rec.documentId)
                    put(F_EXPIRY_ISO, rec.expiryIso)
                    put(F_STAGE, rec.stageName)
                    put(F_LAST_DATE, rec.lastDispatchedLocalDateIso)
                    put(F_LAST_EPOCH, rec.lastDispatchedEpochMs)
                }
            )
        }
        prefs.edit().putString(KEY_LEDGER_JSON, arr.toString()).apply()
    }

    companion object {
        private const val PREFS_NAME = "autodeck_smart_reminder_ledger"
        private const val KEY_LEDGER_JSON = "ledger_entries_json"
        private const val KEY_KNOWN_DOC_IDS = "known_document_ids"
        private const val KEY_LAST_CHECK_EPOCH = "last_check_epoch_ms"
        private const val KEY_LAST_TRIGGER = "last_trigger_name"
        private const val KEY_LAST_HEADLINES = "last_headlines_json"
        private const val KEY_SNOOZES_JSON = "temporary_snoozes_json"

        private const val F_DEDUPE_KEY = "k"
        private const val F_DOC_ID = "d"
        private const val F_EXPIRY_ISO = "e"
        private const val F_STAGE = "s"
        private const val F_LAST_DATE = "ld"
        private const val F_LAST_EPOCH = "le"
    }
}
