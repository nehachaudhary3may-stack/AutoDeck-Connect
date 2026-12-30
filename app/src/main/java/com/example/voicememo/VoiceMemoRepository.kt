package com.example.voicememo

import android.content.Context
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.os.Build
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

data class VoiceMemoItem(
    val id: String,
    val title: String,
    val filePath: String,
    val durationMs: Long,
    val createdAtEpochMs: Long
) {
    val fileExists: Boolean get() = File(filePath).let { it.exists() && it.length() > 0L }
}

sealed interface VoiceMemoResult {
    data object Ok : VoiceMemoResult
    data class Error(val message: String) : VoiceMemoResult
}

object VoiceMemoCodec {
    fun encode(items: List<VoiceMemoItem>): String {
        val arr = JSONArray()
        items.forEach { item ->
            arr.put(
                JSONObject().apply {
                    put("id", item.id)
                    put("title", item.title)
                    put("path", item.filePath)
                    put("dur", item.durationMs)
                    put("ts", item.createdAtEpochMs)
                }
            )
        }
        return arr.toString()
    }

    fun decode(rawJson: String?): List<VoiceMemoItem> {
        if (rawJson.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(rawJson)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val id = obj.optString("id").trim()
                    val path = obj.optString("path").trim()
                    if (id.isNotEmpty() && path.isNotEmpty()) {
                        add(
                            VoiceMemoItem(
                                id = id,
                                title = obj.optString("title").trim().ifBlank { "Voice Memo" },
                                filePath = path,
                                durationMs = obj.optLong("dur", 0L).coerceAtLeast(0L),
                                createdAtEpochMs = obj.optLong("ts", 0L)
                            )
                        )
                    }
                }
            }
        }.getOrDefault(emptyList())
    }
}

/**
 * Local on-device Voice Memo recorder & player backed by app-private storage.
 * Uses Android MediaRecorder (AAC/M4A) with API 24+ pause/resume and MediaPlayer playback.
 */
class VoiceMemoRepository(private val context: Context) {

    private val memoDir: File = File(context.filesDir, "voice_memos").apply { mkdirs() }
    private val metadataFile: File = File(memoDir, "memos_index.json")

    private var recorder: MediaRecorder? = null
    private var activeRecordingFile: File? = null
    private var activeRecordingId: String? = null
    private var recordingStartMs: Long = 0L
    private var accumulatedDurationMs: Long = 0L
    private var isPaused: Boolean = false

    private var player: MediaPlayer? = null
    private var playingMemoId: String? = null

    fun listMemos(): List<VoiceMemoItem> {
        val raw = runCatching {
            if (metadataFile.exists()) metadataFile.readText(Charsets.UTF_8) else ""
        }.getOrDefault("")
        return VoiceMemoCodec.decode(raw)
            .sortedByDescending { it.createdAtEpochMs }
    }

    fun startRecording(): VoiceMemoResult {
        if (recorder != null) return VoiceMemoResult.Error("A recording is already active.")
        stopPlayback()
        memoDir.mkdirs()
        val id = UUID.randomUUID().toString().take(8)
        val file = File(memoDir, "memo_$id.m4a")
        return try {
            val instance = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(context)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }
            instance.apply {
                setAudioSource(MediaRecorder.AudioSource.MIC)
                setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                setAudioSamplingRate(44100)
                setAudioEncodingBitRate(96000)
                setOutputFile(file.absolutePath)
                prepare()
                start()
            }
            recorder = instance
            activeRecordingFile = file
            activeRecordingId = id
            recordingStartMs = System.currentTimeMillis()
            accumulatedDurationMs = 0L
            isPaused = false
            VoiceMemoResult.Ok
        } catch (ex: Throwable) {
            runCatching { file.delete() }
            recorder = null
            activeRecordingFile = null
            activeRecordingId = null
            VoiceMemoResult.Error(
                ex.message?.takeIf { it.isNotBlank() }
                    ?: "Microphone unavailable on this device."
            )
        }
    }

    fun pauseRecording(): VoiceMemoResult {
        val active = recorder ?: return VoiceMemoResult.Error("No active recording.")
        if (isPaused) return VoiceMemoResult.Ok
        return try {
            active.pause()
            accumulatedDurationMs += (System.currentTimeMillis() - recordingStartMs).coerceAtLeast(0L)
            isPaused = true
            VoiceMemoResult.Ok
        } catch (_: Throwable) {
            VoiceMemoResult.Error("Pause is not supported by this microphone hardware.")
        }
    }

    fun resumeRecording(): VoiceMemoResult {
        val active = recorder ?: return VoiceMemoResult.Error("No active recording.")
        if (!isPaused) return VoiceMemoResult.Ok
        return try {
            active.resume()
            recordingStartMs = System.currentTimeMillis()
            isPaused = false
            VoiceMemoResult.Ok
        } catch (_: Throwable) {
            VoiceMemoResult.Error("Unable to resume recording.")
        }
    }

    fun stopAndSave(customTitle: String = ""): Pair<VoiceMemoItem?, String?> {
        val active = recorder ?: return null to "No active recording."
        val file = activeRecordingFile
        val id = activeRecordingId
        val totalDuration = accumulatedDurationMs +
            if (!isPaused) (System.currentTimeMillis() - recordingStartMs).coerceAtLeast(0L) else 0L
        recorder = null
        activeRecordingFile = null
        activeRecordingId = null
        isPaused = false
        accumulatedDurationMs = 0L

        return try {
            active.stop()
            active.release()
            if (file == null || id == null || !file.exists() || file.length() == 0L) {
                return null to "Recording was empty and was discarded."
            }
            val current = listMemos()
            val title = customTitle.trim().ifBlank { "Memo ${current.size + 1}" }
            val created = VoiceMemoItem(
                id = id,
                title = title,
                filePath = file.absolutePath,
                durationMs = totalDuration,
                createdAtEpochMs = System.currentTimeMillis()
            )
            saveIndex(listOf(created) + current)
            created to null
        } catch (ex: Throwable) {
            runCatching { active.release() }
            runCatching { file?.delete() }
            null to (ex.message?.takeIf { it.isNotBlank() } ?: "Could not save recording.")
        }
    }

    fun discardRecording() {
        val active = recorder
        val file = activeRecordingFile
        recorder = null
        activeRecordingFile = null
        activeRecordingId = null
        isPaused = false
        accumulatedDurationMs = 0L
        runCatching { active?.stop() }
        runCatching { active?.release() }
        runCatching { file?.delete() }
    }

    fun renameMemo(id: String, newTitle: String): List<VoiceMemoItem> {
        val clean = newTitle.trim().take(48)
        if (clean.isEmpty()) return listMemos()
        val updated = listMemos().map { item ->
            if (item.id == id) item.copy(title = clean) else item
        }
        saveIndex(updated)
        return updated
    }

    fun deleteMemo(id: String): List<VoiceMemoItem> {
        if (playingMemoId == id) stopPlayback()
        val existing = listMemos()
        val target = existing.firstOrNull { it.id == id }
        if (target != null) {
            runCatching { File(target.filePath).delete() }
        }
        val updated = existing.filterNot { it.id == id }
        saveIndex(updated)
        return updated
    }

    fun playMemo(item: VoiceMemoItem, onCompleted: () -> Unit): VoiceMemoResult {
        if (!item.fileExists) return VoiceMemoResult.Error("Audio file is missing from local storage.")
        stopPlayback()
        return try {
            val mp = MediaPlayer().apply {
                setDataSource(item.filePath)
                setOnCompletionListener {
                    playingMemoId = null
                    runCatching { release() }
                    player = null
                    onCompleted()
                }
                prepare()
                start()
            }
            player = mp
            playingMemoId = item.id
            VoiceMemoResult.Ok
        } catch (ex: Throwable) {
            stopPlayback()
            VoiceMemoResult.Error(ex.message?.takeIf { it.isNotBlank() } ?: "Playback failed.")
        }
    }

    fun togglePausePlayback(): Boolean {
        val mp = player ?: return false
        return if (mp.isPlaying) {
            mp.pause()
            false
        } else {
            mp.start()
            true
        }
    }

    fun currentPlaybackPositionMs(): Int = runCatching { player?.currentPosition ?: 0 }.getOrDefault(0)

    fun currentPlaybackDurationMs(): Int = runCatching { player?.duration ?: 0 }.getOrDefault(0)

    fun stopPlayback() {
        playingMemoId = null
        val mp = player
        player = null
        runCatching {
            if (mp?.isPlaying == true) mp.stop()
            mp?.release()
        }
    }

    fun release() {
        discardRecording()
        stopPlayback()
    }

    fun saveIndexForTest(items: List<VoiceMemoItem>) {
        saveIndex(items)
    }

    private fun saveIndex(items: List<VoiceMemoItem>) {
        memoDir.mkdirs()
        runCatching {
            metadataFile.writeText(VoiceMemoCodec.encode(items), Charsets.UTF_8)
        }
    }
}
