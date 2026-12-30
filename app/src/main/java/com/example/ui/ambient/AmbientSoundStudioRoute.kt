package com.example.ui.ambient

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ambient.AmbientSoundEngine

@Composable
fun AmbientSoundStudioRoute(
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val engine = remember(context) { AmbientSoundEngine(context.applicationContext) }
    val uiState by engine.uiState.collectAsStateWithLifecycle()

    val usbAudioPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            val displayName = resolveDocumentDisplayName(context, uri)
            engine.importCustomTrack(uri, displayName)
        }
    }

    DisposableEffect(engine) {
        onDispose { engine.release() }
    }

    AmbientSoundStudioContent(
        uiState = uiState,
        onToggleTrack = engine::toggleTrack,
        onTrackVolumeChange = engine::setTrackVolume,
        onMasterVolumeChange = engine::setMasterVolume,
        onToggleMasterPlayPause = engine::toggleMasterPlayPause,
        onStopAll = engine::stopAll,
        onSelectSleepTimer = engine::setSleepTimer,
        onImportUsbAudio = {
            runCatching { usbAudioPicker.launch(arrayOf("audio/*")) }
        },
        onRemoveImportedTrack = engine::removeImportedTrack,
        onDismissError = engine::dismissError,
        onBack = onBack,
        modifier = modifier
    )
}

private fun resolveDocumentDisplayName(context: Context, uri: Uri): String? {
    return runCatching {
        context.contentResolver.query(
            uri,
            arrayOf(OpenableColumns.DISPLAY_NAME),
            null,
            null,
            null
        )?.use { cursor ->
            if (cursor.moveToFirst()) {
                val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (index >= 0) cursor.getString(index) else null
            } else {
                null
            }
        }
    }.getOrNull() ?: uri.lastPathSegment
}
