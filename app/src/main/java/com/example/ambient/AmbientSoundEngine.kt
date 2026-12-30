package com.example.ambient

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.net.Uri
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.UUID

/**
 * Battery-conscious multi-track ambient sound mixer for Android 10+ head units.
 *
 * Allocates looping [MediaPlayer] instances lazily only for tracks that are actively
 * playing and releases idle/paused players immediately to minimize CPU & battery usage.
 */
class AmbientSoundEngine(
    context: Context,
    private val store: AmbientSoundStore = AmbientSoundStore(context)
) {
    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val activePlayers = linkedMapOf<String, MediaPlayer>()
    private var sleepTimerJob: Job? = null

    private val _uiState = MutableStateFlow(buildInitialState(store.load()))
    val uiState: StateFlow<AmbientStudioUiState> = _uiState.asStateFlow()

    private fun buildInitialState(config: AmbientStudioConfig): AmbientStudioUiState {
        val mergedVolumes = defaultAmbientTrackVolumes.toMutableMap().apply {
            config.importedTracks.forEach { putIfAbsent(it.id, it.defaultVolume) }
            putAll(config.trackVolumes)
        }
        return AmbientStudioUiState(
            builtInTracks = builtInAmbientTracks,
            importedTracks = config.importedTracks,
            playingTrackIds = emptySet(),
            isMasterPaused = false,
            masterVolume = config.masterVolume.coerceIn(0f, 1f),
            trackVolumes = mergedVolumes,
            sleepTimerMinutes = 0,
            sleepTimerRemainingSec = 0,
            errorNotice = null
        )
    }

    private fun persistCurrentConfig() {
        val state = _uiState.value
        store.save(
            AmbientStudioConfig(
                masterVolume = state.masterVolume,
                trackVolumes = state.trackVolumes,
                importedTracks = state.importedTracks,
                lastSleepTimerMinutes = state.sleepTimerMinutes
            )
        )
    }

    fun toggleTrack(trackId: String) {
        val current = _uiState.value
        val track = current.allTracks.firstOrNull { it.id == trackId } ?: return
        val isSelected = trackId in current.playingTrackIds

        if (isSelected) {
            releasePlayer(trackId)
            val nextIds = current.playingTrackIds - trackId
            _uiState.update {
                it.copy(
                    playingTrackIds = nextIds,
                    isMasterPaused = if (nextIds.isEmpty()) false else it.isMasterPaused,
                    errorNotice = null
                )
            }
            if (nextIds.isEmpty()) {
                cancelSleepTimer(clearDuration = true)
            }
        } else {
            val shouldResumeMaster = current.isMasterPaused
            val nextIds = current.playingTrackIds + trackId
            _uiState.update {
                it.copy(
                    playingTrackIds = nextIds,
                    isMasterPaused = false,
                    errorNotice = null
                )
            }
            if (shouldResumeMaster) {
                startAllActivePlayers()
            } else {
                startPlayerFor(track)
            }
        }
    }

    fun setTrackVolume(trackId: String, volume: Float) {
        val clamped = volume.coerceIn(0f, 1f)
        _uiState.update { state ->
            state.copy(trackVolumes = state.trackVolumes + (trackId to clamped))
        }
        applyEffectiveVolume(trackId)
        persistCurrentConfig()
    }

    fun setMasterVolume(volume: Float) {
        val clamped = volume.coerceIn(0f, 1f)
        _uiState.update { it.copy(masterVolume = clamped) }
        activePlayers.keys.toList().forEach { applyEffectiveVolume(it) }
        persistCurrentConfig()
    }

    fun toggleMasterPlayPause() {
        val current = _uiState.value
        if (current.playingTrackIds.isEmpty()) {
            // Quick-start the first calm track if nothing is selected yet.
            val firstTrack = current.builtInTracks.firstOrNull() ?: return
            toggleTrack(firstTrack.id)
            return
        }

        val nextPaused = !current.isMasterPaused
        _uiState.update { it.copy(isMasterPaused = nextPaused, errorNotice = null) }
        if (nextPaused) {
            releaseAllPlayers()
        } else {
            startAllActivePlayers()
        }
    }

    fun stopAll() {
        releaseAllPlayers()
        cancelSleepTimer(clearDuration = true)
        _uiState.update {
            it.copy(
                playingTrackIds = emptySet(),
                isMasterPaused = false,
                sleepTimerMinutes = 0,
                sleepTimerRemainingSec = 0,
                errorNotice = null
            )
        }
    }

    fun setSleepTimer(minutes: Int) {
        val safeMinutes = minutes.coerceIn(0, 180)
        cancelSleepTimer(clearDuration = false)

        if (safeMinutes == 0) {
            _uiState.update {
                it.copy(sleepTimerMinutes = 0, sleepTimerRemainingSec = 0)
            }
            return
        }

        val totalSeconds = safeMinutes * 60
        _uiState.update {
            it.copy(sleepTimerMinutes = safeMinutes, sleepTimerRemainingSec = totalSeconds)
        }

        sleepTimerJob = scope.launch {
            var remaining = totalSeconds
            while (isActive && remaining > 0) {
                delay(1000L)
                if (_uiState.value.isAudiblyPlaying) {
                    remaining -= 1
                    _uiState.update { it.copy(sleepTimerRemainingSec = remaining.coerceAtLeast(0)) }
                }
            }
            if (isActive && remaining <= 0) {
                stopAll()
            }
        }
    }

    fun importCustomTrack(uri: Uri, displayName: String?): AmbientSoundTrack? {
        val uriString = uri.toString().trim()
        if (uriString.isBlank()) {
            _uiState.update { it.copy(errorNotice = "Selected audio file URI was empty.") }
            return null
        }

        val existing = _uiState.value.importedTracks.firstOrNull { it.customUri == uriString }
        if (existing != null) {
            _uiState.update { it.copy(errorNotice = null) }
            return existing
        }

        val cleanTitle = displayName
            ?.substringBeforeLast('.')
            ?.replace('_', ' ')
            ?.replace('-', ' ')
            ?.trim()
            ?.takeIf { it.isNotBlank() }
            ?: "Imported Audio"

        val newTrack = AmbientSoundTrack(
            id = "usb_${UUID.randomUUID().toString().take(8)}",
            title = cleanTitle.take(40),
            subtitle = "Imported from USB / Local storage",
            category = AmbientSoundCategory.IMPORTED,
            rawResName = null,
            customUri = uriString,
            isBuiltIn = false,
            defaultVolume = 0.75f
        )

        _uiState.update { state ->
            state.copy(
                importedTracks = state.importedTracks + newTrack,
                trackVolumes = state.trackVolumes + (newTrack.id to newTrack.defaultVolume),
                errorNotice = null
            )
        }
        persistCurrentConfig()
        return newTrack
    }

    fun removeImportedTrack(trackId: String) {
        val current = _uiState.value
        val target = current.importedTracks.firstOrNull { it.id == trackId } ?: return
        if (target.isBuiltIn) return

        releasePlayer(trackId)
        val nextIds = current.playingTrackIds - trackId
        _uiState.update { state ->
            state.copy(
                importedTracks = state.importedTracks.filterNot { it.id == trackId },
                playingTrackIds = nextIds,
                trackVolumes = state.trackVolumes - trackId,
                isMasterPaused = if (nextIds.isEmpty()) false else state.isMasterPaused,
                errorNotice = null
            )
        }
        if (nextIds.isEmpty()) {
            cancelSleepTimer(clearDuration = true)
        }
        persistCurrentConfig()
    }

    fun dismissError() {
        _uiState.update { it.copy(errorNotice = null) }
    }

    fun release() {
        cancelSleepTimer(clearDuration = false)
        releaseAllPlayers()
        scope.cancel()
    }

    private fun startAllActivePlayers() {
        val state = _uiState.value
        state.allTracks
            .filter { it.id in state.playingTrackIds }
            .forEach { track ->
                if (!activePlayers.containsKey(track.id)) {
                    startPlayerFor(track)
                } else {
                    applyEffectiveVolume(track.id)
                }
            }
    }

    private fun startPlayerFor(track: AmbientSoundTrack) {
        releasePlayer(track.id)
        try {
            val player = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                isLooping = true
            }

            if (track.isBuiltIn) {
                val resId = resolveBuiltInRawResId(track.rawResName)
                    ?: error("Missing bundled audio resource for ${track.title}.")
                appContext.resources.openRawResourceFd(resId).use { afd ->
                    player.setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
                }
            } else {
                val uriStr = track.customUri ?: error("Audio file reference is missing.")
                player.setDataSource(appContext, Uri.parse(uriStr))
            }

            player.setOnErrorListener { _, what, extra ->
                releasePlayer(track.id)
                _uiState.update { state ->
                    val nextIds = state.playingTrackIds - track.id
                    state.copy(
                        playingTrackIds = nextIds,
                        isMasterPaused = if (nextIds.isEmpty()) false else state.isMasterPaused,
                        errorNotice = "Unable to play ${track.title} (code $what/$extra)."
                    )
                }
                true
            }

            player.prepare()
            val eff = effectiveVolume(track.id)
            player.setVolume(eff, eff)
            player.start()
            activePlayers[track.id] = player
        } catch (t: Throwable) {
            releasePlayer(track.id)
            val reason = if (!track.isBuiltIn) {
                "Could not open ${track.title}. Reconnect USB or re-import the audio file."
            } else {
                "Audio playback unavailable for ${track.title} (${t.localizedMessage ?: "decoder limit"})."
            }
            _uiState.update { state ->
                val nextIds = state.playingTrackIds - track.id
                state.copy(
                    playingTrackIds = nextIds,
                    isMasterPaused = if (nextIds.isEmpty()) false else state.isMasterPaused,
                    errorNotice = reason
                )
            }
        }
    }

    private fun effectiveVolume(trackId: String): Float {
        val state = _uiState.value
        val track = state.allTracks.firstOrNull { it.id == trackId }
        val trackVol = if (track != null) state.volumeFor(track) else (state.trackVolumes[trackId] ?: 0.7f)
        return (trackVol * state.masterVolume).coerceIn(0f, 1f)
    }

    private fun applyEffectiveVolume(trackId: String) {
        val player = activePlayers[trackId] ?: return
        val eff = effectiveVolume(trackId)
        runCatching { player.setVolume(eff, eff) }
    }

    private fun releasePlayer(trackId: String) {
        val player = activePlayers.remove(trackId) ?: return
        runCatching {
            if (player.isPlaying) player.stop()
        }
        runCatching { player.reset() }
        runCatching { player.release() }
    }

    private fun releaseAllPlayers() {
        val ids = activePlayers.keys.toList()
        ids.forEach { releasePlayer(it) }
    }

    private fun cancelSleepTimer(clearDuration: Boolean) {
        sleepTimerJob?.cancel()
        sleepTimerJob = null
        if (clearDuration) {
            _uiState.update { it.copy(sleepTimerMinutes = 0, sleepTimerRemainingSec = 0) }
        }
    }
}
