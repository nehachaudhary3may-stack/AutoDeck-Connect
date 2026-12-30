package com.example.ui.onboarding

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import com.example.ui.icons.AutoDeckKiaNavGlyphs
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.DocumentExpiryStatus
import com.example.data.VehicleDateHelper
import com.example.system.LocalUiSoundFeedback
import com.example.ui.components.OemHorizontalAccentDivider
import com.example.ui.components.OemPanelCard
import com.example.ui.theme.LocalAutoDeckTheme

@Composable
internal fun OnboardingTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    placeholder: String,
    leadingIcon: ImageVector? = null,
    capitalization: KeyboardCapitalization = KeyboardCapitalization.Words,
    keyboardType: KeyboardType = KeyboardType.Text,
    imeAction: ImeAction = ImeAction.Next,
    testTag: String,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(text = label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        placeholder = {
            Text(
                text = placeholder,
                color = palette.textSecondary.copy(alpha = 0.65f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        },
        leadingIcon = if (leadingIcon != null) {
            {
                Icon(
                    imageVector = leadingIcon,
                    contentDescription = null,
                    tint = palette.accent,
                    modifier = Modifier.size(20.dp)
                )
            }
        } else {
            null
        },
        singleLine = true,
        keyboardOptions = KeyboardOptions(
            capitalization = capitalization,
            keyboardType = keyboardType,
            imeAction = imeAction
        ),
        shape = RoundedCornerShape(12.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = palette.textPrimary,
            unfocusedTextColor = palette.textPrimary,
            cursorColor = palette.accent,
            focusedBorderColor = palette.accent,
            unfocusedBorderColor = palette.borderSubtle,
            focusedContainerColor = palette.panelElevated.copy(alpha = 0.62f),
            unfocusedContainerColor = palette.panelElevated.copy(alpha = 0.42f),
            focusedLabelColor = palette.accent,
            unfocusedLabelColor = palette.textSecondary
        ),
        modifier = modifier
            .fillMaxWidth()
            .testTag(testTag)
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun OnboardingDateField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    showExpiryBadge: Boolean = false,
    testTag: String,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current
    var showDatePicker by remember { mutableStateOf(false) }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        OutlinedTextField(
            value = value,
            onValueChange = { raw ->
                onValueChange(raw.replace("\n", "").take(20))
            },
            label = { Text(text = label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
            placeholder = {
                Text(
                    text = stringResource(R.string.onboarding_date_hint),
                    color = palette.textSecondary.copy(alpha = 0.65f)
                )
            },
            leadingIcon = {
                IconButton(
                    onClick = {
                        playUiClick()
                        showDatePicker = true
                    },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("${testTag}_picker_button")
                ) {
                    Icon(
                        imageVector = AutoDeckKiaNavGlyphs.calendar(),
                        contentDescription = stringResource(R.string.onboarding_cd_pick_date),
                        tint = palette.accent,
                        modifier = Modifier.size(20.dp)
                    )
                }
            },
            trailingIcon = if (value.isNotBlank()) {
                {
                    IconButton(
                        onClick = {
                            playUiClick()
                            onValueChange("")
                        },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("${testTag}_clear_button")
                    ) {
                        Icon(
                            imageVector = AutoDeckKiaNavGlyphs.close(),
                            contentDescription = stringResource(R.string.onboarding_cd_clear_date),
                            tint = palette.textSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            } else {
                null
            },
            singleLine = true,
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Number,
                imeAction = ImeAction.Next
            ),
            shape = RoundedCornerShape(12.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = palette.textPrimary,
                unfocusedTextColor = palette.textPrimary,
                cursorColor = palette.accent,
                focusedBorderColor = palette.accent,
                unfocusedBorderColor = palette.borderSubtle,
                focusedContainerColor = palette.panelElevated.copy(alpha = 0.62f),
                unfocusedContainerColor = palette.panelElevated.copy(alpha = 0.42f),
                focusedLabelColor = palette.accent,
                unfocusedLabelColor = palette.textSecondary
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag(testTag)
        )

        if (showExpiryBadge && value.isNotBlank()) {
            DocumentExpiryStatusBadge(dateText = value)
        }
    }

    if (showDatePicker) {
        val initialMillis = remember(value) {
            VehicleDateHelper.parseToUtcMillis(value)
        }
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = initialMillis
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        playUiClick()
                        datePickerState.selectedDateMillis?.let { millis ->
                            onValueChange(VehicleDateHelper.formatUtcMillis(millis))
                        }
                        showDatePicker = false
                    },
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Text(text = stringResource(R.string.onboarding_date_picker_confirm))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        playUiClick()
                        showDatePicker = false
                    },
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Text(text = stringResource(R.string.onboarding_date_picker_cancel))
                }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }
}

@Composable
internal fun DocumentExpiryStatusBadge(
    dateText: String,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    val status = remember(dateText) {
        VehicleDateHelper.classifyExpiryStatus(dateText)
    }
    if (status == DocumentExpiryStatus.NONE) return

    val (labelRes, badgeColor) = when (status) {
        DocumentExpiryStatus.VALID -> R.string.doc_status_valid to palette.statusGreen
        DocumentExpiryStatus.EXPIRING_SOON -> R.string.doc_status_expiring_soon to palette.warningAmber
        DocumentExpiryStatus.EXPIRES_TODAY -> R.string.doc_status_expires_today to palette.errorCoral
        DocumentExpiryStatus.EXPIRED -> R.string.doc_status_expired to palette.errorCoral
        DocumentExpiryStatus.NONE -> return
    }

    Surface(
        color = badgeColor.copy(alpha = 0.16f),
        shape = RoundedCornerShape(6.dp),
        border = BorderStroke(1.dp, badgeColor.copy(alpha = 0.55f)),
        modifier = modifier
    ) {
        Text(
            text = stringResource(labelRes),
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            color = badgeColor,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun QuickSuggestionChipsRow(
    options: List<String>,
    selectedValue: String,
    onSelect: (String) -> Unit,
    tagPrefix: String,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current
    FlowRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        options.forEach { option ->
            val isSelected = selectedValue.equals(option, ignoreCase = true)
            FilterChip(
                selected = isSelected,
                onClick = {
                    playUiClick()
                    onSelect(option)
                },
                label = { Text(text = option, maxLines = 1) },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = palette.accentContainer,
                    selectedLabelColor = palette.textPrimary,
                    containerColor = palette.panelElevated.copy(alpha = 0.5f),
                    labelColor = palette.textSecondary
                ),
                border = FilterChipDefaults.filterChipBorder(
                    enabled = true,
                    selected = isSelected,
                    borderColor = palette.borderSubtle,
                    selectedBorderColor = palette.accent
                ),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("${tagPrefix}_${option.lowercase().replace(" ", "_")}")
            )
        }
    }
}

@Composable
internal fun ReviewSummaryCard(
    title: String,
    icon: ImageVector,
    rows: List<Pair<String, String>>,
    editButtonTestTag: String,
    onEditClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current
    val notProvided = stringResource(R.string.onboarding_not_provided)

    OemPanelCard(
        cornerRadius = 16.dp,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = palette.accent,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                OutlinedButton(
                    onClick = {
                        playUiClick()
                        onEditClick()
                    },
                    border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.7f)),
                    colors = androidx.compose.material3.ButtonDefaults.outlinedButtonColors(
                        contentColor = palette.textPrimary
                    ),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag(editButtonTestTag)
                ) {
                    Icon(
                        imageVector = AutoDeckKiaNavGlyphs.edit(),
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(text = stringResource(R.string.onboarding_btn_edit_section))
                }
            }

            OemHorizontalAccentDivider()

            rows.forEach { (label, rawValue) ->
                val displayValue = rawValue.trim().ifEmpty { notProvided }
                val isEmpty = rawValue.trim().isEmpty()
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textSecondary,
                        modifier = Modifier.weight(0.45f)
                    )
                    Text(
                        text = displayValue,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontWeight = if (isEmpty) FontWeight.Normal else FontWeight.SemiBold
                        ),
                        color = if (isEmpty) palette.textSecondary.copy(alpha = 0.65f) else palette.textPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(0.55f)
                    )
                }
            }
        }
    }
}
