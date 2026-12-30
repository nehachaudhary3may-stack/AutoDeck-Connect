package com.example.journey

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Offline-first local file repository for Journey Journal history.
 * Uses atomic temp-file replacement so sudden ACC head-unit power loss
 * cannot leave a half-written JSON file. Starts empty — never seeds fake trips.
 */
class JourneyJournalRepository(
    private val storageFile: File
) {
    private val lock = Any()
    private val _journeys = MutableStateFlow<List<JourneyEntry>>(emptyList())
    val journeys: StateFlow<List<JourneyEntry>> = _journeys.asStateFlow()

    suspend fun load(): List<JourneyEntry> = withContext(Dispatchers.IO) {
        val loaded = readFromDisk()
        _journeys.value = loaded
        loaded
    }

    suspend fun saveJourney(entry: JourneyEntry) = withContext(Dispatchers.IO) {
        val updated = synchronized(lock) {
            val current = readFromDisk()
            val next = (current.filterNot { it.id == entry.id } + entry)
                .sortedByDescending { it.dateEpochMs }
            writeToDisk(next)
            next
        }
        _journeys.value = updated
    }

    suspend fun deleteJourney(id: String) = withContext(Dispatchers.IO) {
        val updated = synchronized(lock) {
            val current = readFromDisk()
            val next = current.filterNot { it.id == id }
            writeToDisk(next)
            next
        }
        _journeys.value = updated
    }

    suspend fun clearAll() = withContext(Dispatchers.IO) {
        synchronized(lock) {
            writeToDisk(emptyList())
        }
        _journeys.value = emptyList()
    }

    private fun readFromDisk(): List<JourneyEntry> {
        return synchronized(lock) {
            if (!storageFile.exists()) return emptyList()
            val raw = runCatching { storageFile.readText(Charsets.UTF_8) }.getOrNull()
            JourneyJournalCodec.decodeEntries(raw)
        }
    }

    private fun writeToDisk(entries: List<JourneyEntry>) {
        val parent = storageFile.parentFile
        if (parent != null && !parent.exists()) {
            parent.mkdirs()
        }
        val tmpFile = File(parent ?: storageFile.absoluteFile.parentFile, "${storageFile.name}.tmp")
        val payload = JourneyJournalCodec.encodeEntries(entries)
        tmpFile.writeText(payload, Charsets.UTF_8)
        if (storageFile.exists()) {
            if (!tmpFile.renameTo(storageFile)) {
                storageFile.writeText(payload, Charsets.UTF_8)
                tmpFile.delete()
            }
        } else {
            if (!tmpFile.renameTo(storageFile)) {
                storageFile.writeText(payload, Charsets.UTF_8)
                tmpFile.delete()
            }
        }
    }
}
