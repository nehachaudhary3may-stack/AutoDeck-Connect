package com.example.ui.emergency

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.emergency.EmergencyConfig
import com.example.emergency.EmergencyContact
import com.example.emergency.EmergencyRegion
import com.example.emergency.EmergencySanitizer
import com.example.ui.icons.AutoDeckKiaNavGlyphs
import com.example.ui.icons.AutoDeckKiaVehicleMediaGlyphs
import com.example.ui.theme.LocalAutoDeckTheme
import java.util.UUID

/**
 * Refined, high-contrast automotive SOS trigger with subtle pulsing halo and specular rim.
 * Pressing ALWAYS opens the safety confirmation countdown — never initiates a call directly.
 */
@Composable
internal fun SosHeroButton(
    primaryNumber: String,
    primaryLabel: String,
    demoMode: Boolean,
    countdownSeconds: Int,
    onTriggerSos: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    val accentTop = if (demoMode) palette.warningAmber else Color(0xFFE53935)
    val accentBottom = if (demoMode) Color(0xFFB4690E) else Color(0xFFA61C19)
    val transition = rememberInfiniteTransition(label = "sos_pulse")
    val pulseScale by transition.animateFloat(
        initialValue = 0.94f,
        targetValue = 1.06f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "sos_pulse_scale"
    )
    val pulseAlpha by transition.animateFloat(
        initialValue = 0.30f,
        targetValue = 0.08f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "sos_pulse_alpha"
    )

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.size(158.dp)
        ) {
            Canvas(modifier = Modifier.size(156.dp)) {
                val outerRadius = (size.minDimension / 2f) * (pulseScale / 1.06f)
                drawCircle(
                    color = accentTop.copy(alpha = pulseAlpha),
                    radius = outerRadius
                )
                drawCircle(
                    color = accentTop.copy(alpha = 0.24f),
                    radius = size.minDimension * 0.44f,
                    style = Stroke(width = 2.5f)
                )
            }
            Surface(
                onClick = onTriggerSos,
                shape = CircleShape,
                color = Color.Transparent,
                border = BorderStroke(
                    2.dp,
                    Color.White.copy(alpha = if (palette.isLightTheme) 0.65f else 0.42f)
                ),
                modifier = Modifier
                    .size(120.dp)
                    .minimumInteractiveComponentSize()
                    .shadow(
                        elevation = 12.dp,
                        shape = CircleShape,
                        ambientColor = accentTop.copy(alpha = 0.42f),
                        spotColor = accentBottom.copy(alpha = 0.55f),
                        clip = false
                    )
                    .background(Brush.verticalGradient(listOf(accentTop, accentBottom)), CircleShape)
                    .testTag("emergency_sos_button")
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                    modifier = Modifier.padding(8.dp)
                ) {
                    Icon(
                        imageVector = if (demoMode) {
                            AutoDeckKiaNavGlyphs.warning(filled = true)
                        } else {
                            AutoDeckKiaNavGlyphs.emergencySiren(filled = true)
                        },
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(24.dp)
                    )
                    Text(
                        text = if (demoMode) "TEST SOS" else stringResource(R.string.emergency_sos_label),
                        fontSize = if (demoMode) 18.sp else 26.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White,
                        letterSpacing = 1.2.sp
                    )
                    Text(
                        text = primaryNumber,
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontWeight = FontWeight.Bold,
                            fontFeatureSettings = "tnum"
                        ),
                        color = Color.White.copy(alpha = 0.94f),
                        maxLines = 1
                    )
                }
            }
        }

        Text(
            text = primaryLabel,
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
            color = palette.textPrimary,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = if (demoMode) {
                "Demo Mode: ${countdownSeconds}s countdown only • No real call"
            } else {
                "Tap for ${countdownSeconds}s confirmation countdown before calling"
            },
            style = MaterialTheme.typography.labelSmall,
            color = if (demoMode) palette.warningAmber else palette.textSecondary,
            textAlign = TextAlign.Center
        )
    }
}

/**
 * Mandatory confirmation countdown dialog preventing accidental SOS calls.
 */
@Composable
internal fun SosCountdownDialog(
    primaryNumber: String,
    primaryLabel: String,
    remainingSeconds: Int,
    totalSeconds: Int,
    demoMode: Boolean,
    onConfirmNow: () -> Unit,
    onCancel: () -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    val accentColor = if (demoMode) palette.warningAmber else Color(0xFFE53935)
    val progress = (remainingSeconds.toFloat() / totalSeconds.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)

    AlertDialog(
        onDismissRequest = onCancel,
        containerColor = palette.panelMid,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                if (demoMode) {
                    Surface(
                        color = palette.warningAmber.copy(alpha = 0.18f),
                        border = BorderStroke(1.dp, palette.warningAmber),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = stringResource(R.string.emergency_demo_warning_banner),
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = palette.warningAmber,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }
                Text(
                    text = stringResource(
                        if (demoMode) R.string.emergency_countdown_title_demo else R.string.emergency_countdown_title
                    ),
                    color = palette.textPrimary,
                    fontWeight = FontWeight.Bold
                )
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.size(116.dp)
                ) {
                    Canvas(modifier = Modifier.size(112.dp)) {
                        drawCircle(
                            color = palette.panelElevated,
                            style = Stroke(width = 11f)
                        )
                        drawArc(
                            color = accentColor,
                            startAngle = -90f,
                            sweepAngle = 360f * progress,
                            useCenter = false,
                            style = Stroke(width = 11f, cap = StrokeCap.Round)
                        )
                    }
                    Text(
                        text = remainingSeconds.toString(),
                        fontSize = 40.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = accentColor,
                        modifier = Modifier.testTag("emergency_countdown_value")
                    )
                }

                Text(
                    text = if (demoMode) {
                        "Simulating SOS call to $primaryNumber ($primaryLabel)"
                    } else {
                        "Preparing emergency call to $primaryNumber ($primaryLabel)"
                    },
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = palette.textPrimary,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = if (demoMode) {
                        "No real telephone call or system dialer action will occur."
                    } else {
                        "Tap Cancel SOS below to abort immediately. On Android 10+, emergency numbers may open the system dialer for final confirmation."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary,
                    textAlign = TextAlign.Center
                )

                Button(
                    onClick = onCancel,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.panelElevated,
                        contentColor = palette.textPrimary
                    ),
                    border = BorderStroke(1.5.dp, palette.borderSubtle),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .minimumInteractiveComponentSize()
                        .testTag("emergency_cancel_sos_button")
                ) {
                    Icon(AutoDeckKiaNavGlyphs.close(), contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.emergency_countdown_cancel),
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = onConfirmNow,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("emergency_confirm_now_button")
            ) {
                Text(
                    text = stringResource(
                        if (demoMode) R.string.emergency_countdown_sim_now else R.string.emergency_countdown_call_now
                    ),
                    color = accentColor,
                    fontWeight = FontWeight.Bold
                )
            }
        },
        dismissButton = {},
        modifier = Modifier.testTag("emergency_countdown_dialog")
    )
}

@Composable
internal fun EmergencyInfoEditorDialog(
    initial: EmergencyConfig,
    onSave: (EmergencyConfig) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    var selectedRegion by remember { mutableStateOf(initial.region) }
    var numberText by remember { mutableStateOf(initial.primaryEmergencyNumber) }
    var labelText by remember { mutableStateOf(initial.primaryEmergencyLabel) }
    var countdown by remember { mutableIntStateOf(initial.countdownSeconds) }
    var bloodGroup by remember { mutableStateOf(initial.bloodGroup) }
    var medicalNotes by remember { mutableStateOf(initial.medicalNotes) }
    var insuranceHelpline by remember { mutableStateOf(initial.insuranceHelpline) }
    var roadsideNumber by remember { mutableStateOf(initial.roadsideAssistanceNumber) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.panelMid,
        title = {
            Text(
                text = "Edit Emergency Information",
                color = palette.textPrimary,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = stringResource(R.string.emergency_region_label),
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textSecondary
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    EmergencyRegion.entries.forEach { region ->
                        val active = selectedRegion == region
                        Surface(
                            onClick = {
                                selectedRegion = region
                                if (region != EmergencyRegion.CUSTOM) {
                                    numberText = region.defaultNumber
                                    labelText = region.defaultLabel
                                }
                                errorMsg = null
                            },
                            shape = RoundedCornerShape(50),
                            color = if (active) palette.accentContainer else palette.panelElevated,
                            border = BorderStroke(1.dp, if (active) palette.accent else palette.borderSubtle),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("emergency_region_opt_${region.key}")
                        ) {
                            Text(
                                text = region.displayName,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = if (active) palette.accent else palette.textPrimary,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                            )
                        }
                    }
                }

                Text(
                    text = "${selectedRegion.displayName} Emergency Suggestions",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textSecondary
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    selectedRegion.suggestions.forEach { item ->
                        val selected = EmergencySanitizer.sanitizePhoneNumber(numberText) == item.number
                        Surface(
                            onClick = {
                                numberText = item.number
                                labelText = "${item.title} (${item.number})"
                                errorMsg = null
                            },
                            shape = RoundedCornerShape(50),
                            color = if (selected) palette.errorCoral.copy(alpha = 0.2f) else palette.panelElevated,
                            border = BorderStroke(1.dp, if (selected) palette.errorCoral else palette.borderSubtle),
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Text(
                                text = "${item.number} • ${item.title}",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = if (selected) palette.errorCoral else palette.textPrimary,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                            )
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = numberText,
                        onValueChange = { numberText = it.take(18); errorMsg = null },
                        label = { Text("Primary SOS Number *") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("emergency_primary_number_input")
                    )
                    OutlinedTextField(
                        value = bloodGroup,
                        onValueChange = { bloodGroup = it.take(12) },
                        label = { Text("Blood Group") },
                        singleLine = true,
                        modifier = Modifier.weight(0.7f).testTag("emergency_blood_group_input")
                    )
                }

                OutlinedTextField(
                    value = labelText,
                    onValueChange = { labelText = it.take(64) },
                    label = { Text("SOS Destination Label") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("emergency_primary_label_input")
                )

                Text(
                    text = "SOS Confirmation Countdown",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textSecondary
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    EmergencyConfig.SUPPORTED_COUNTDOWNS.forEach { sec ->
                        val active = countdown == sec
                        Surface(
                            onClick = { countdown = sec },
                            shape = RoundedCornerShape(50),
                            color = if (active) palette.accentContainer else palette.panelElevated,
                            border = BorderStroke(1.dp, if (active) palette.accent else palette.borderSubtle),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("emergency_countdown_opt_$sec")
                        ) {
                            Text(
                                text = "${sec}s",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = if (active) palette.accent else palette.textPrimary,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                            )
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = roadsideNumber,
                        onValueChange = { roadsideNumber = it.take(18) },
                        label = { Text("Roadside Helpline") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = insuranceHelpline,
                        onValueChange = { insuranceHelpline = it.take(18) },
                        label = { Text("Insurance Helpline") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                OutlinedTextField(
                    value = medicalNotes,
                    onValueChange = { medicalNotes = it.take(240) },
                    label = { Text("Medical Notes / Allergies (optional)") },
                    modifier = Modifier.fillMaxWidth().testTag("emergency_medical_notes_input")
                )

                errorMsg?.let { msg ->
                    Text(msg, style = MaterialTheme.typography.bodySmall, color = palette.errorCoral)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val cleaned = EmergencySanitizer.sanitizePhoneNumber(numberText)
                    if (!EmergencySanitizer.isValidPhoneNumber(cleaned)) {
                        errorMsg = "Enter a valid telephone number (at least 3 digits, e.g. 112)."
                        return@Button
                    }
                    onSave(
                        initial.copy(
                            region = selectedRegion,
                            primaryEmergencyNumber = cleaned,
                            primaryEmergencyLabel = labelText.trim().ifBlank { "Emergency Helpline ($cleaned)" },
                            countdownSeconds = countdown,
                            bloodGroup = bloodGroup.trim(),
                            medicalNotes = medicalNotes.trim(),
                            insuranceHelpline = EmergencySanitizer.sanitizePhoneNumber(insuranceHelpline),
                            roadsideAssistanceNumber = EmergencySanitizer.sanitizePhoneNumber(roadsideNumber)
                        )
                    )
                },
                colors = ButtonDefaults.buttonColors(containerColor = palette.accent, contentColor = palette.onAccent),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("emergency_info_save_button")
            ) {
                Text(stringResource(R.string.emergency_save))
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Text(stringResource(R.string.emergency_cancel), color = palette.textSecondary)
            }
        },
        modifier = Modifier.testTag("emergency_info_editor_dialog")
    )
}

@Composable
internal fun EmergencyContactEditorDialog(
    initial: EmergencyContact?,
    onSave: (EmergencyContact) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    var name by remember { mutableStateOf(initial?.name.orEmpty()) }
    var relationship by remember { mutableStateOf(initial?.relationship.orEmpty()) }
    var phone by remember { mutableStateOf(initial?.phoneNumber.orEmpty()) }
    var notes by remember { mutableStateOf(initial?.notes.orEmpty()) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.panelMid,
        title = {
            Text(
                text = if (initial == null) "Add Emergency Contact" else "Edit Emergency Contact",
                color = palette.textPrimary,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(60); errorMsg = null },
                    label = { Text("Contact Name *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("emergency_contact_name_input")
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = phone,
                        onValueChange = { phone = it.take(18); errorMsg = null },
                        label = { Text("Telephone Number *") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("emergency_contact_phone_input")
                    )
                    OutlinedTextField(
                        value = relationship,
                        onValueChange = { relationship = it.take(40) },
                        label = { Text("Relation / Role") },
                        singleLine = true,
                        modifier = Modifier.weight(0.9f).testTag("emergency_contact_relation_input")
                    )
                }
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it.take(160) },
                    label = { Text("Notes (optional)") },
                    modifier = Modifier.fillMaxWidth()
                )
                errorMsg?.let { msg ->
                    Text(msg, style = MaterialTheme.typography.bodySmall, color = palette.errorCoral)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val cleanName = name.trim()
                    val cleanPhone = EmergencySanitizer.sanitizePhoneNumber(phone)
                    if (cleanName.isBlank()) {
                        errorMsg = "Please enter a contact name."
                        return@Button
                    }
                    if (!EmergencySanitizer.isValidPhoneNumber(cleanPhone)) {
                        errorMsg = "Please enter a valid telephone number."
                        return@Button
                    }
                    onSave(
                        EmergencyContact(
                            id = initial?.id ?: UUID.randomUUID().toString(),
                            name = cleanName,
                            relationship = relationship.trim(),
                            phoneNumber = cleanPhone,
                            notes = notes.trim(),
                            createdAtEpochMs = initial?.createdAtEpochMs ?: System.currentTimeMillis()
                        )
                    )
                },
                colors = ButtonDefaults.buttonColors(containerColor = palette.accent, contentColor = palette.onAccent),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("emergency_contact_save_button")
            ) {
                Text(stringResource(R.string.emergency_save))
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Text(stringResource(R.string.emergency_cancel), color = palette.textSecondary)
            }
        },
        modifier = Modifier.testTag("emergency_contact_editor_dialog")
    )
}

@Composable
internal fun ContactCallConfirmDialog(
    contactName: String,
    phoneNumber: String,
    primaryEmergencyNumber: String,
    demoMode: Boolean,
    onConfirmCall: () -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.panelMid,
        title = {
            Text(
                text = if (demoMode) "Demo Mode — Simulate Contact Call?" else stringResource(R.string.emergency_contact_call_title),
                color = palette.textPrimary,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "$contactName  •  $phoneNumber",
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.SemiBold,
                        fontFeatureSettings = "tnum"
                    ),
                    color = palette.accent
                )
                Text(
                    text = if (demoMode) {
                        "Demo / Test Mode is enabled. Confirming simulates the action without placing a real call."
                    } else {
                        "This is a normal contact shortcut call, separate from Emergency SOS ($primaryEmergencyNumber)."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary
                )
            }
        },
        confirmButton = {
            Button(
                onClick = onConfirmCall,
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (demoMode) palette.warningAmber else palette.accent,
                    contentColor = palette.onAccent
                ),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("emergency_contact_call_confirm_button")
            ) {
                Icon(AutoDeckKiaVehicleMediaGlyphs.phone(), contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(if (demoMode) "Simulate Call" else "Call Contact")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Text(stringResource(R.string.emergency_cancel), color = palette.textSecondary)
            }
        },
        modifier = Modifier.testTag("emergency_contact_call_dialog")
    )
}

@Composable
internal fun LocationShareConfirmDialog(
    recipientLabel: String,
    previewMessage: String,
    hasFreshCoordinates: Boolean,
    demoMode: Boolean,
    onConfirmShare: () -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.panelMid,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                if (demoMode) {
                    Surface(
                        color = palette.warningAmber.copy(alpha = 0.18f),
                        border = BorderStroke(1.dp, palette.warningAmber),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "DEMO MODE — NO SMS OR EXTERNAL APP WILL OPEN",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = palette.warningAmber,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }
                Text(
                    text = stringResource(
                        if (demoMode) R.string.emergency_location_confirm_title_demo else R.string.emergency_location_confirm_title
                    ),
                    color = palette.textPrimary,
                    fontWeight = FontWeight.Bold
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Recipient: $recipientLabel",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = palette.accent
                )
                if (!hasFreshCoordinates) {
                    Surface(
                        color = palette.warningAmber.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, palette.warningAmber.copy(alpha = 0.6f)),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "No current GPS fix is available. The message will explicitly state that location is unavailable.",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.warningAmber,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }
                Surface(
                    color = palette.panelElevated,
                    border = BorderStroke(1.dp, palette.borderSubtle),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = previewMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textPrimary,
                        modifier = Modifier.padding(10.dp)
                    )
                }
                Text(
                    text = stringResource(R.string.emergency_location_confirm_note),
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textSecondary
                )
            }
        },
        confirmButton = {
            Button(
                onClick = onConfirmShare,
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (demoMode) palette.warningAmber else palette.accent,
                    contentColor = palette.onAccent
                ),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("emergency_location_confirm_share_button")
            ) {
                Text(if (demoMode) "Preview Only" else "Open App to Send")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Text(stringResource(R.string.emergency_cancel), color = palette.textSecondary)
            }
        },
        modifier = Modifier.testTag("emergency_location_confirm_dialog")
    )
}

@Composable
internal fun DeleteEmergencyContactDialog(
    contact: EmergencyContact,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.panelMid,
        title = {
            Text(
                text = stringResource(R.string.emergency_contact_delete_title),
                color = palette.textPrimary
            )
        },
        text = {
            Text(
                text = stringResource(
                    R.string.emergency_contact_delete_body,
                    contact.name,
                    contact.phoneNumber
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = palette.textSecondary
            )
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.errorCoral,
                    contentColor = Color.White
                ),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("emergency_contact_confirm_delete_button")
            ) {
                Text(stringResource(R.string.emergency_delete))
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Text(stringResource(R.string.emergency_cancel), color = palette.textSecondary)
            }
        }
    )
}
