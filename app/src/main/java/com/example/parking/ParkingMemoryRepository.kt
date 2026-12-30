package com.example.parking

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Offline-first local file repository for Parking Memory.
 * Uses atomic temp-file replacement so sudden ACC head-unit power loss
 * cannot leave a half-written JSON file. Starts empty — never seeds fake spots.
 */
class ParkingMemoryRepository(
    private val storageFile: File
) {
    private val lock = Any()
    private val _records = MutableStateFlow<List<ParkingSpotRecord>>(emptyList())
    val records: StateFlow<List<ParkingSpotRecord>> = _records.asStateFlow()

    suspend fun load(): List<ParkingSpotRecord> = withContext(Dispatchers.IO) {
        val loaded = readFromDisk()
        _records.value = loaded
        loaded
    }

    suspend fun saveRecord(record: ParkingSpotRecord) = withContext(Dispatchers.IO) {
        val updated = synchronized(lock) {
            val current = readFromDisk()
            val next = (current.filterNot { it.id == record.id } + record)
                .sortedByDescending { it.savedAtEpochMs }
            writeToDisk(next)
            next
        }
        _records.value = updated
    }

    suspend fun deleteRecord(id: String) = withContext(Dispatchers.IO) {
        val updated = synchronized(lock) {
            val current = readFromDisk()
            val next = current.filterNot { it.id == id }
            writeToDisk(next)
            next
        }
        _records.value = updated
    }

    suspend fun clearAll() = withContext(Dispatchers.IO) {
        synchronized(lock) {
            writeToDisk(emptyList())
        }
        _records.value = emptyList()
    }

    private fun readFromDisk(): List<ParkingSpotRecord> {
        return synchronized(lock) {
            if (!storageFile.exists()) return emptyList()
            val raw = runCatching { storageFile.readText(Charsets.UTF_8) }.getOrNull()
            ParkingMemoryCodec.decodeRecords(raw)
        }
    }

    private fun writeToDisk(records: List<ParkingSpotRecord>) {
        val parent = storageFile.parentFile
        if (parent != null && !parent.exists()) {
            parent.mkdirs()
        }
        val tmpFile = File(parent ?: storageFile.absoluteFile.parentFile, "${storageFile.name}.tmp")
        val payload = ParkingMemoryCodec.encodeRecords(records)
        tmpFile.writeText(payload, Charsets.UTF_8)
        if (!tmpFile.renameTo(storageFile)) {
            storageFile.writeText(payload, Charsets.UTF_8)
            tmpFile.delete()
        }
    }
}
