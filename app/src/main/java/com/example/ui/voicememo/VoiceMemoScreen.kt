package com.example.ui.voicememo

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import com.example.ui.icons.AutoDeckKiaNavGlyphs
import com.example.ui.icons.AutoDeckKiaVehicleMediaGlyphs
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.system.LocalUiSoundFeedback
import com.example.ui.theme.LocalAutoDeckTheme
import com.example.voicememo.VoiceMemoItem
import com.example.voicememo.VoiceMemoRepository
import com.example.voicememo.VoiceMemoResult
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class RecordingUiPhase { IDLE, RECORDING, PAUSED }

@Composable
fun VoiceMemoScreen(
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current
    val repo = remember(context) { VoiceMemoRepository(context.applicationContext) }

    var memos by remember { mutableStateOf(repo.listMemos()) }
    var phase by remember { mutableStateOf(RecordingUiPhase.IDLE) }
    var elapsedMs by remember { mutableLongStateOf(0L) }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var isErrorMessage by remember { mutableStateOf(false) }

    var playingId by remember { mutableStateOf<String?>(null) }
    var isPlaybackPaused by remember { mutableStateOf(false) }

    var memoToRename by remember { mutableStateOf<VoiceMemoItem?>(null) }
    var renameDraft by remember { mutableStateOf("") }
    var memoToDelete by remember { mutableStateOf<VoiceMemoItem?>(null) }

    val startRecordingInternal: () -> Unit = {
        when (val result = repo.startRecording()) {
            VoiceMemoResult.Ok -> {
                phase = RecordingUiPhase.RECORDING
                elapsedMs = 0L
                statusMessage = null
                isErrorMessage = false
            }
            is VoiceMemoResult.Error -> {
                statusMessage = result.message
                isErrorMessage = true
            }
        }
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            startRecordingInternal()
        } else {
            statusMessage = "Microphone permission is required to record voice memos."
            isErrorMessage = true
        }
    }

    LaunchedEffect(phase) {
        while (phase == RecordingUiPhase.RECORDING) {
            delay(250L)
            elapsedMs += 250L
        }
    }

    DisposableEffect(Unit) {
        onDispose { repo.release() }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(palette.backgroundTop, palette.backgroundBottom)))
            .padding(horizontal = 24.dp, vertical = 18.dp)
            .testTag("voice_memo_screen"),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            IconButton(
                onClick = {
                    playUiClick()
                    onBack()
                },
                modifier = Modifier.testTag("voice_memo_back_button")
            ) {
                Icon(
                    imageVector = AutoDeckKiaNavGlyphs.arrowBack(),
                    contentDescription = "Back",
                    tint = palette.iconPrimary
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Voice Memo",
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = palette.textPrimary
                )
                Text(
                    text = "Local offline audio notes saved on this device",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary
                )
            }
        }

        // Main Recorder Card
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            horizontalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            Surface(
                color = palette.panelMid,
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(1.dp, palette.borderSubtle),
                shadowElevation = if (palette.isLightTheme) 3.dp else 0.dp,
                modifier = Modifier
                    .weight(0.42f)
                    .fillMaxSize()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    verticalArrangement = Arrangement.SpaceBetween,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    val badgeColor by animateColorAsState(
                        targetValue = when (phase) {
                            RecordingUiPhase.RECORDING -> palette.errorCoral
                            RecordingUiPhase.PAUSED -> palette.warningAmber
                            RecordingUiPhase.IDLE -> palette.accentContainer
                        },
                        label = "rec_badge_color"
                    )

                    Text(
                        text = when (phase) {
                            RecordingUiPhase.IDLE -> "Ready to Record"
                            RecordingUiPhase.RECORDING -> "Recording..."
                            RecordingUiPhase.PAUSED -> "Paused"
                        },
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium),
                        color = palette.textPrimary
                    )

                    Box(
                        modifier = Modifier
                            .size(104.dp)
                            .clip(CircleShape)
                            .background(badgeColor.copy(alpha = if (phase == RecordingUiPhase.IDLE) 1f else 0.22f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (phase == RecordingUiPhase.RECORDING) {
                                AutoDeckKiaVehicleMediaGlyphs.equalizer()
                            } else {
                                AutoDeckKiaVehicleMediaGlyphs.mic()
                            },
                            contentDescription = "Microphone status",
                            tint = if (phase == RecordingUiPhase.IDLE) palette.accent else badgeColor,
                            modifier = Modifier.size(44.dp)
                        )
                    }

                    Text(
                        text = formatDuration(elapsedMs),
                        style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.Medium),
                        color = palette.textPrimary
                    )

                    if (statusMessage != null) {
                        Text(
                            text = statusMessage.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = if (isErrorMessage) palette.errorCoral else palette.textSecondary
                        )
                    }

                    // Action Buttons
                    if (phase == RecordingUiPhase.IDLE) {
                        Button(
                            onClick = {
                                playUiClick()
                                val granted = ContextCompat.checkSelfPermission(
                                    context,
                                    Manifest.permission.RECORD_AUDIO
                                ) == PackageManager.PERMISSION_GRANTED
                                if (granted) {
                                    startRecordingInternal()
                                } else {
                                    micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                }
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = palette.accent,
                                contentColor = palette.onAccent
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .testTag("voice_memo_record_button")
                        ) {
                            Icon(AutoDeckKiaVehicleMediaGlyphs.mic(), contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("Start Recording")
                        }
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    playUiClick()
                                    if (phase == RecordingUiPhase.RECORDING) {
                                        when (val res = repo.pauseRecording()) {
                                            VoiceMemoResult.Ok -> phase = RecordingUiPhase.PAUSED
                                            is VoiceMemoResult.Error -> {
                                                statusMessage = res.message
                                                isErrorMessage = true
                                            }
                                        }
                                    } else {
                                        when (val res = repo.resumeRecording()) {
                                            VoiceMemoResult.Ok -> phase = RecordingUiPhase.RECORDING
                                            is VoiceMemoResult.Error -> {
                                                statusMessage = res.message
                                                isErrorMessage = true
                                            }
                                        }
                                    }
                                },
                                border = BorderStroke(1.dp, palette.dividerMuted),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(52.dp)
                                    .testTag("voice_memo_pause_resume_button")
                            ) {
                                Icon(
                                    imageVector = if (phase == RecordingUiPhase.RECORDING) {
                                        AutoDeckKiaVehicleMediaGlyphs.pause()
                                    } else {
                                        AutoDeckKiaVehicleMediaGlyphs.play()
                                    },
                                    contentDescription = null,
                                    tint = palette.textPrimary
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = if (phase == RecordingUiPhase.RECORDING) "Pause" else "Resume",
                                    color = palette.textPrimary
                                )
                            }
                            Button(
                                onClick = {
                                    playUiClick()
                                    val (saved, err) = repo.stopAndSave()
                                    phase = RecordingUiPhase.IDLE
                                    elapsedMs = 0L
                                    if (saved != null) {
                                        memos = repo.listMemos()
                                        statusMessage = "Saved \"${saved.title}\""
                                        isErrorMessage = false
                                    } else {
                                        statusMessage = err ?: "Could not save memo."
                                        isErrorMessage = true
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = palette.accent,
                                    contentColor = palette.onAccent
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(52.dp)
                                    .testTag("voice_memo_stop_save_button")
                            ) {
                                Icon(AutoDeckKiaVehicleMediaGlyphs.stop(), contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text("Save")
                            }
                        }
                    }
                }
            }

            // Saved Recordings List
            Surface(
                color = palette.panelMid,
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(1.dp, palette.borderSubtle),
                shadowElevation = if (palette.isLightTheme) 3.dp else 0.dp,
                modifier = Modifier
                    .weight(0.58f)
                    .fillMaxSize()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Saved Recordings (${memos.size})",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.textPrimary
                    )
                    if (memos.isEmpty()) {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "No voice memos saved yet.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.textSecondary
                            )
                        }
                    } else {
                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            contentPadding = PaddingValues(bottom = 12.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            items(memos, key = { it.id }) { item ->
                                val isThisPlaying = playingId == item.id
                                Surface(
                                    color = if (isThisPlaying) palette.accentContainer else palette.panelElevated,
                                    shape = RoundedCornerShape(14.dp),
                                    border = BorderStroke(
                                        1.dp,
                                        if (isThisPlaying) palette.accent else palette.borderSubtle
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("voice_memo_item_${item.id}")
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 14.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        IconButton(
                                            onClick = {
                                                playUiClick()
                                                if (isThisPlaying) {
                                                    val nowPlaying = repo.togglePausePlayback()
                                                    isPlaybackPaused = !nowPlaying
                                                } else {
                                                    when (val res = repo.playMemo(item) {
                                                        playingId = null
                                                        isPlaybackPaused = false
                                                    }) {
                                                        VoiceMemoResult.Ok -> {
                                                            playingId = item.id
                                                            isPlaybackPaused = false
                                                            statusMessage = null
                                                            isErrorMessage = false
                                                        }
                                                        is VoiceMemoResult.Error -> {
                                                            statusMessage = res.message
                                                            isErrorMessage = true
                                                        }
                                                    }
                                                }
                                            },
                                            modifier = Modifier.testTag("voice_memo_play_${item.id}")
                                        ) {
                                            Icon(
                                                imageVector = if (isThisPlaying && !isPlaybackPaused) {
                                                    AutoDeckKiaVehicleMediaGlyphs.pause()
                                                } else {
                                                    AutoDeckKiaVehicleMediaGlyphs.play()
                                                },
                                                contentDescription = "Play or pause memo",
                                                tint = palette.accent
                                            )
                                        }
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = item.title,
                                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Medium),
                                                color = palette.textPrimary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = "${formatDuration(item.durationMs)} • ${formatDate(item.createdAtEpochMs)}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = palette.textSecondary,
                                                maxLines = 1
                                            )
                                        }
                                        IconButton(
                                            onClick = {
                                                playUiClick()
                                                memoToRename = item
                                                renameDraft = item.title
                                            }
                                        ) {
                                            Icon(
                                                imageVector = AutoDeckKiaNavGlyphs.edit(),
                                                contentDescription = "Rename memo",
                                                tint = palette.iconSubtle
                                            )
                                        }
                                        IconButton(
                                            onClick = {
                                                playUiClick()
                                                memoToDelete = item
                                            }
                                        ) {
                                            Icon(
                                                imageVector = AutoDeckKiaNavGlyphs.delete(),
                                                contentDescription = "Delete memo",
                                                tint = palette.errorCoral
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    memoToRename?.let { item ->
        AlertDialog(
            onDismissRequest = { memoToRename = null },
            containerColor = palette.notificationCardBg,
            title = { Text("Rename Voice Memo", color = palette.textPrimary) },
            text = {
                OutlinedTextField(
                    value = renameDraft,
                    onValueChange = { renameDraft = it.take(48) },
                    singleLine = true,
                    label = { Text("Memo title") },
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        memos = repo.renameMemo(item.id, renameDraft)
                        memoToRename = null
                    }
                ) {
                    Text("Save", color = palette.accent)
                }
            },
            dismissButton = {
                TextButton(onClick = { memoToRename = null }) {
                    Text("Cancel", color = palette.textSecondary)
                }
            }
        )
    }

    memoToDelete?.let { item ->
        AlertDialog(
            onDismissRequest = { memoToDelete = null },
            containerColor = palette.notificationCardBg,
            title = { Text("Delete Voice Memo?", color = palette.textPrimary) },
            text = {
                Text(
                    "Remove \"${item.title}\" permanently from local storage?",
                    color = palette.textSecondary
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        memos = repo.deleteMemo(item.id)
                        if (playingId == item.id) playingId = null
                        memoToDelete = null
                    }
                ) {
                    Text("Delete", color = palette.errorCoral)
                }
            },
            dismissButton = {
                TextButton(onClick = { memoToDelete = null }) {
                    Text("Cancel", color = palette.textSecondary)
                }
            }
        )
    }
}

private fun formatDuration(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val mins = totalSec / 60L
    val secs = totalSec % 60L
    return String.format(Locale.US, "%02d:%02d", mins, secs)
}

private fun formatDate(epochMs: Long): String {
    if (epochMs <= 0L) return ""
    return SimpleDateFormat("dd MMM, HH:mm", Locale.getDefault()).format(Date(epochMs))
}
