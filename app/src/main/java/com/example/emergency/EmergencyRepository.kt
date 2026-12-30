package com.example.emergency

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Offline-first local JSON repository for AutoDeck Emergency Information & SOS.
 * Uses atomic temp-file replacement so sudden ACC power loss cannot corrupt saved contacts.
 */
class EmergencyRepository(
    private val storageFile: File
) {
    private val lock = Any()
    private val _config = MutableStateFlow(EmergencyConfig())
    val config: StateFlow<EmergencyConfig> = _config.asStateFlow()

    suspend fun load(): EmergencyConfig = withContext(Dispatchers.IO) {
        val loaded = readFromDisk()
        _config.value = loaded
        loaded
    }

    suspend fun saveConfig(updated: EmergencyConfig) = withContext(Dispatchers.IO) {
        val stamped = updated.copy(
            primaryEmergencyNumber = EmergencySanitizer.sanitizePhoneNumber(updated.primaryEmergencyNumber)
                .takeIf { EmergencySanitizer.isValidPhoneNumber(it) }
                ?: IndiaEmergencyNumbers.DEFAULT_PRIMARY_NUMBER,
            countdownSeconds = EmergencySanitizer.normalizeCountdown(updated.countdownSeconds),
            lastUpdatedEpochMs = System.currentTimeMillis()
        )
        synchronized(lock) {
            writeToDisk(stamped)
        }
        _config.value = stamped
    }

    suspend fun setDemoMode(enabled: Boolean) = withContext(Dispatchers.IO) {
        val updated = synchronized(lock) {
            val next = readFromDisk().copy(
                demoModeEnabled = enabled,
                lastUpdatedEpochMs = System.currentTimeMillis()
            )
            writeToDisk(next)
            next
        }
        _config.value = updated
    }

    suspend fun saveContact(contact: EmergencyContact) = withContext(Dispatchers.IO) {
        val cleanedPhone = EmergencySanitizer.sanitizePhoneNumber(contact.phoneNumber)
        if (contact.name.isBlank() || !EmergencySanitizer.isValidPhoneNumber(cleanedPhone)) {
            return@withContext
        }
        val cleanContact = contact.copy(
            name = contact.name.trim().take(60),
            relationship = contact.relationship.trim().take(40),
            phoneNumber = cleanedPhone,
            notes = contact.notes.trim().take(160),
            createdAtEpochMs = contact.createdAtEpochMs.takeIf { it > 0L } ?: System.currentTimeMillis()
        )
        val updated = synchronized(lock) {
            val current = readFromDisk()
            val nextContacts = (current.contacts.filterNot { it.id == cleanContact.id } + cleanContact)
                .sortedBy { it.createdAtEpochMs }
            val next = current.copy(
                contacts = nextContacts.take(20),
                lastUpdatedEpochMs = System.currentTimeMillis()
            )
            writeToDisk(next)
            next
        }
        _config.value = updated
    }

    suspend fun deleteContact(contactId: String) = withContext(Dispatchers.IO) {
        val updated = synchronized(lock) {
            val current = readFromDisk()
            val next = current.copy(
                contacts = current.contacts.filterNot { it.id == contactId },
                lastUpdatedEpochMs = System.currentTimeMillis()
            )
            writeToDisk(next)
            next
        }
        _config.value = updated
    }

    private fun readFromDisk(): EmergencyConfig {
        return synchronized(lock) {
            if (!storageFile.exists()) return EmergencyConfig()
            val raw = runCatching { storageFile.readText(Charsets.UTF_8) }.getOrNull()
            EmergencyStorageCodec.decode(raw)
        }
    }

    private fun writeToDisk(config: EmergencyConfig) {
        val parent = storageFile.parentFile
        if (parent != null && !parent.exists()) {
            parent.mkdirs()
        }
        val tmpFile = File(parent ?: storageFile.absoluteFile.parentFile, "${storageFile.name}.tmp")
        val payload = EmergencyStorageCodec.encode(config)
        tmpFile.writeText(payload, Charsets.UTF_8)
        if (!tmpFile.renameTo(storageFile)) {
            storageFile.writeText(payload, Charsets.UTF_8)
            tmpFile.delete()
        }
    }
}
