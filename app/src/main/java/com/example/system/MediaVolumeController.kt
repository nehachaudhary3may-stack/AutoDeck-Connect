package com.example.system

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioManager
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.roundToInt

data class VolumeUiState(
    val volumePercent: Int = 50,
    val currentIndex: Int = 7,
    val maxIndex: Int = 15,
    val isMuted: Boolean = false,
    val isVolumeFixed: Boolean = false
)

/**
 * Controls real Android STREAM_MUSIC media volume via AudioManager and stays synchronized
 * with physical head-unit volume knobs and steering wheel controls.
 */
class MediaVolumeController(private val context: Context) {

    private val audioManager =
        context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager

    private var lastNonZeroIndex: Int = 5
    private var receiverRegistered = false

    private val _state = MutableStateFlow(readCurrentState())
    val state: StateFlow<VolumeUiState> = _state.asStateFlow()

    private val volumeReceiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context?, intent: Intent?) {
            refresh()
        }
    }

    fun start() {
        refresh()
        if (!receiverRegistered) {
            val filter = IntentFilter().apply {
                addAction("android.media.VOLUME_CHANGED_ACTION")
                addAction("android.media.STREAM_MUTE_CHANGED_ACTION")
            }
            ContextCompat.registerReceiver(
                context,
                volumeReceiver,
                filter,
                ContextCompat.RECEIVER_NOT_EXPORTED
            )
            receiverRegistered = true
        }
    }

    fun stop() {
        if (receiverRegistered) {
            runCatching { context.unregisterReceiver(volumeReceiver) }
            receiverRegistered = false
        }
    }

    fun refresh() {
        val snapshot = readCurrentState()
        if (!snapshot.isMuted && snapshot.currentIndex > 0) {
            lastNonZeroIndex = snapshot.currentIndex
        }
        _state.value = snapshot
    }

    fun setVolumePercent(percent: Int) {
        val manager = audioManager ?: return
        val clampedPercent = percent.coerceIn(0, 100)
        val max = manager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val targetIndex = ((clampedPercent / 100f) * max).roundToInt().coerceIn(0, max)

        runCatching {
            if (targetIndex > 0 && manager.isStreamMute(AudioManager.STREAM_MUSIC)) {
                manager.adjustStreamVolume(
                    AudioManager.STREAM_MUSIC,
                    AudioManager.ADJUST_UNMUTE,
                    0
                )
            }
            manager.setStreamVolume(AudioManager.STREAM_MUSIC, targetIndex, 0)
        }

        if (targetIndex > 0) {
            lastNonZeroIndex = targetIndex
        }
        _state.value = VolumeUiState(
            volumePercent = if (targetIndex == 0) 0 else ((targetIndex * 100f) / max).roundToInt(),
            currentIndex = targetIndex,
            maxIndex = max,
            isMuted = targetIndex == 0
        )
    }

    fun stepVolumeUp(): VolumeUiState {
        val manager = audioManager ?: return _state.value
        val max = manager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val step = (max / 10).coerceAtLeast(1)
        val currentlyMuted = isCurrentlyMuted(manager)
        val currentIdx = if (currentlyMuted) {
            0
        } else {
            manager.getStreamVolume(AudioManager.STREAM_MUSIC).coerceIn(0, max)
        }
        val targetIdx = (currentIdx + step).coerceIn(1, max)
        runCatching {
            if (manager.isStreamMute(AudioManager.STREAM_MUSIC)) {
                manager.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_UNMUTE, 0)
            }
            manager.setStreamVolume(AudioManager.STREAM_MUSIC, targetIdx, 0)
        }
        lastNonZeroIndex = targetIdx
        refresh()
        return _state.value
    }

    fun stepVolumeDown(): VolumeUiState {
        val manager = audioManager ?: return _state.value
        val max = manager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val step = (max / 10).coerceAtLeast(1)
        val currentIdx = manager.getStreamVolume(AudioManager.STREAM_MUSIC).coerceIn(0, max)
        val targetIdx = (currentIdx - step).coerceIn(0, max)
        runCatching {
            manager.setStreamVolume(AudioManager.STREAM_MUSIC, targetIdx, 0)
        }
        if (targetIdx > 0) {
            lastNonZeroIndex = targetIdx
        }
        refresh()
        return _state.value
    }

    fun mute(): VolumeUiState {
        val manager = audioManager ?: return _state.value
        if (!isCurrentlyMuted(manager)) {
            toggleMute()
        } else {
            refresh()
        }
        return _state.value
    }

    fun unmute(): VolumeUiState {
        val manager = audioManager ?: return _state.value
        if (isCurrentlyMuted(manager)) {
            toggleMute()
        } else {
            refresh()
        }
        return _state.value
    }

    fun toggleMute() {
        val manager = audioManager ?: return
        val max = manager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val currentlyMuted = isCurrentlyMuted(manager)

        runCatching {
            if (currentlyMuted) {
                manager.adjustStreamVolume(
                    AudioManager.STREAM_MUSIC,
                    AudioManager.ADJUST_UNMUTE,
                    0
                )
                val currentIdx = manager.getStreamVolume(AudioManager.STREAM_MUSIC)
                if (currentIdx == 0) {
                    val restoreIdx = lastNonZeroIndex.coerceIn(1, max)
                    manager.setStreamVolume(AudioManager.STREAM_MUSIC, restoreIdx, 0)
                }
            } else {
                val currentIdx = manager.getStreamVolume(AudioManager.STREAM_MUSIC)
                if (currentIdx > 0) {
                    lastNonZeroIndex = currentIdx
                }
                manager.adjustStreamVolume(
                    AudioManager.STREAM_MUSIC,
                    AudioManager.ADJUST_MUTE,
                    0
                )
                // Some aftermarket head units ignore ADJUST_MUTE; ensure volume drops to 0 if needed
                if (!manager.isStreamMute(AudioManager.STREAM_MUSIC) &&
                    manager.getStreamVolume(AudioManager.STREAM_MUSIC) > 0
                ) {
                    manager.setStreamVolume(AudioManager.STREAM_MUSIC, 0, 0)
                }
            }
        }
        refresh()
    }

    private fun readCurrentState(): VolumeUiState {
        val manager = audioManager ?: return VolumeUiState()
        return try {
            val max = manager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
            val current = manager.getStreamVolume(AudioManager.STREAM_MUSIC).coerceIn(0, max)
            val muted = isCurrentlyMuted(manager)
            val percent = if (muted || current == 0) {
                0
            } else {
                ((current * 100f) / max).roundToInt().coerceIn(0, 100)
            }
            val fixed = runCatching { manager.isVolumeFixed }.getOrDefault(false)
            VolumeUiState(
                volumePercent = percent,
                currentIndex = current,
                maxIndex = max,
                isMuted = muted,
                isVolumeFixed = fixed
            )
        } catch (_: Throwable) {
            VolumeUiState()
        }
    }

    private fun isCurrentlyMuted(manager: AudioManager): Boolean {
        return try {
            manager.isStreamMute(AudioManager.STREAM_MUSIC) ||
                manager.getStreamVolume(AudioManager.STREAM_MUSIC) == 0
        } catch (_: Throwable) {
            false
        }
    }
}
