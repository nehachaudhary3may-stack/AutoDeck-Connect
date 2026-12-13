package com.example.connectivity

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.CallLog
import android.provider.ContactsContract
import androidx.core.content.ContextCompat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Permission-strict repository for reading Android Contacts and Recent Call History.
 * Never queries [ContactsContract] or [CallLog] unless the corresponding runtime permission
 * has explicitly been granted by the user.
 */
class ContactsCallLogRepository(private val context: Context) {

    fun hasContactsPermission(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS) ==
            PackageManager.PERMISSION_GRANTED

    fun hasCallLogPermission(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CALL_LOG) ==
            PackageManager.PERMISSION_GRANTED

    fun loadContacts(): List<PhoneContact> {
        if (!hasContactsPermission()) return emptyList()

        val projection = arrayOf(
            ContactsContract.CommonDataKinds.Phone._ID,
            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME_PRIMARY,
            ContactsContract.CommonDataKinds.Phone.NUMBER,
            ContactsContract.CommonDataKinds.Phone.TYPE,
            ContactsContract.CommonDataKinds.Phone.LABEL,
            ContactsContract.CommonDataKinds.Phone.STARRED,
            ContactsContract.CommonDataKinds.Phone.PHOTO_THUMBNAIL_URI
        )

        val seenKeys = mutableSetOf<String>()
        val results = mutableListOf<PhoneContact>()

        runCatching {
            context.contentResolver.query(
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                projection,
                null,
                null,
                "${ContactsContract.CommonDataKinds.Phone.STARRED} DESC, ${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME_PRIMARY} COLLATE NOCASE ASC"
            )?.use { cursor ->
                val idCol = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone._ID)
                val nameCol = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME_PRIMARY)
                val numCol = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
                val typeCol = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.TYPE)
                val labelCol = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.LABEL)
                val starredCol = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.STARRED)
                val photoCol = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.PHOTO_THUMBNAIL_URI)

                while (cursor.moveToNext()) {
                    val number = if (numCol >= 0) cursor.getString(numCol).orEmpty().trim() else ""
                    if (number.isBlank()) continue
                    val name = if (nameCol >= 0) cursor.getString(nameCol).orEmpty().trim() else ""
                    val normalized = normalizePhoneDigits(number)
                    val dedupeKey = "${name.lowercase(Locale.ROOT)}|$normalized"
                    if (!seenKeys.add(dedupeKey)) continue

                    val id = if (idCol >= 0) cursor.getString(idCol).orEmpty() else dedupeKey
                    val typeInt = if (typeCol >= 0) cursor.getInt(typeCol) else ContactsContract.CommonDataKinds.Phone.TYPE_OTHER
                    val customLabel = if (labelCol >= 0) cursor.getString(labelCol) else null
                    val typeLabel = ContactsContract.CommonDataKinds.Phone
                        .getTypeLabel(context.resources, typeInt, customLabel)
                        .toString()
                    val isFav = starredCol >= 0 && cursor.getInt(starredCol) == 1
                    val photoUri = if (photoCol >= 0) cursor.getString(photoCol) else null

                    results.add(
                        PhoneContact(
                            id = id,
                            displayName = name.ifBlank { number },
                            phoneNumber = number,
                            normalizedNumber = normalized,
                            phoneTypeLabel = typeLabel,
                            isFavorite = isFav,
                            photoUri = photoUri
                        )
                    )
                }
            }
        }

        return results
    }

    fun lookupContactName(phoneNumber: String): String? {
        if (!hasContactsPermission()) return null
        val cleaned = phoneNumber.trim()
        if (cleaned.isBlank()) return null

        return runCatching {
            val uri = Uri.withAppendedPath(
                ContactsContract.PhoneLookup.CONTENT_FILTER_URI,
                Uri.encode(cleaned)
            )
            context.contentResolver.query(
                uri,
                arrayOf(ContactsContract.PhoneLookup.DISPLAY_NAME),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    cursor.getString(0)?.takeIf { it.isNotBlank() }
                } else {
                    null
                }
            }
        }.getOrNull()
    }

    fun loadRecentCalls(limit: Int = 100): List<RecentCallEntry> {
        if (!hasCallLogPermission()) return emptyList()

        val projection = arrayOf(
            CallLog.Calls._ID,
            CallLog.Calls.CACHED_NAME,
            CallLog.Calls.NUMBER,
            CallLog.Calls.TYPE,
            CallLog.Calls.DATE,
            CallLog.Calls.DURATION
        )

        val results = mutableListOf<RecentCallEntry>()
        runCatching {
            context.contentResolver.query(
                CallLog.Calls.CONTENT_URI,
                projection,
                null,
                null,
                "${CallLog.Calls.DATE} DESC"
            )?.use { cursor ->
                val idCol = cursor.getColumnIndex(CallLog.Calls._ID)
                val nameCol = cursor.getColumnIndex(CallLog.Calls.CACHED_NAME)
                val numCol = cursor.getColumnIndex(CallLog.Calls.NUMBER)
                val typeCol = cursor.getColumnIndex(CallLog.Calls.TYPE)
                val dateCol = cursor.getColumnIndex(CallLog.Calls.DATE)
                val durCol = cursor.getColumnIndex(CallLog.Calls.DURATION)

                while (cursor.moveToNext() && results.size < limit) {
                    val number = if (numCol >= 0) cursor.getString(numCol).orEmpty().trim() else ""
                    val cachedName = if (nameCol >= 0) cursor.getString(nameCol).orEmpty().trim() else ""
                    val id = if (idCol >= 0) cursor.getString(idCol).orEmpty() else "${results.size}"
                    val callType = if (typeCol >= 0) cursor.getInt(typeCol) else -1
                    val dateMs = if (dateCol >= 0) cursor.getLong(dateCol) else 0L
                    val durationSec = if (durCol >= 0) cursor.getLong(durCol).coerceAtLeast(0L) else 0L

                    results.add(
                        RecentCallEntry(
                            id = id,
                            callerName = cachedName,
                            phoneNumber = number,
                            direction = mapCallDirection(callType),
                            timestampMs = dateMs,
                            durationSeconds = durationSec
                        )
                    )
                }
            }
        }
        return results
    }

    companion object {
        fun normalizePhoneDigits(raw: String): String {
            val sb = StringBuilder(raw.length)
            raw.forEachIndexed { idx, ch ->
                if (ch.isDigit() || (idx == 0 && ch == '+') || ch == '*' || ch == '#') {
                    sb.append(ch)
                }
            }
            return sb.toString()
        }

        fun mapCallDirection(androidCallType: Int): CallDirection = when (androidCallType) {
            CallLog.Calls.INCOMING_TYPE -> CallDirection.INCOMING
            CallLog.Calls.OUTGOING_TYPE -> CallDirection.OUTGOING
            CallLog.Calls.MISSED_TYPE -> CallDirection.MISSED
            CallLog.Calls.REJECTED_TYPE,
            CallLog.Calls.BLOCKED_TYPE -> CallDirection.REJECTED
            else -> CallDirection.UNKNOWN
        }

        fun formatCallDuration(seconds: Long): String {
            val clamped = seconds.coerceAtLeast(0L)
            val hrs = clamped / 3600L
            val mins = (clamped % 3600L) / 60L
            val secs = clamped % 60L
            return if (hrs > 0L) {
                String.format(Locale.US, "%d:%02d:%02d", hrs, mins, secs)
            } else {
                String.format(Locale.US, "%02d:%02d", mins, secs)
            }
        }

        fun formatCallTimestamp(timestampMs: Long, nowMs: Long = System.currentTimeMillis()): String {
            if (timestampMs <= 0L) return ""
            val diffMs = (nowMs - timestampMs).coerceAtLeast(0L)
            val dayMs = 86_400_000L
            return when {
                diffMs < dayMs -> SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date(timestampMs))
                diffMs < dayMs * 7 -> SimpleDateFormat("EEE, h:mm a", Locale.getDefault()).format(Date(timestampMs))
                else -> SimpleDateFormat("dd MMM, h:mm a", Locale.getDefault()).format(Date(timestampMs))
            }
        }
    }
}
