package com.example.ui.weather

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.system.LocalUiSoundFeedback
import com.example.ui.theme.LocalAutoDeckTheme
import com.example.weather.ManualWeatherReading
import com.example.weather.SavedOfflineForecast
import com.example.weather.WeatherCentreCodec
import com.example.weather.WeatherCentreStore
import com.example.widgets.WeatherWidgetRepository
import kotlinx.coroutines.launch

@Composable
fun WeatherCentreScreen(
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current
    val scope = rememberCoroutineScope()

    val localStore = remember(context) { WeatherCentreStore(context.applicationContext) }
    val liveRepo = remember(context) { WeatherWidgetRepository(context.applicationContext) }

    var localData by remember { mutableStateOf(localStore.load()) }
    var cachedSnapshot by remember { mutableStateOf(liveRepo.readCachedSnapshot()) }
    var isRefreshing by remember { mutableStateOf(false) }

    var showManualDialog by remember { mutableStateOf(false) }
    var showForecastDialog by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(palette.backgroundTop, palette.backgroundBottom)))
            .padding(horizontal = 24.dp, vertical = 18.dp)
            .testTag("weather_centre_screen"),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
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
                modifier = Modifier.testTag("weather_back_button")
            ) {
                Icon(
                    imageVector = AutoDeckKiaNavGlyphs.arrowBack(),
                    contentDescription = "Back",
                    tint = palette.iconPrimary
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Weather Centre",
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = palette.textPrimary
                )
                Text(
                    text = "Cached live updates, manual local readings & offline saved forecasts",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary
                )
            }
            OutlinedButton(
                onClick = {
                    playUiClick()
                    if (!isRefreshing) {
                        isRefreshing = true
                        scope.launch {
                            cachedSnapshot = liveRepo.refreshWeather()
                            isRefreshing = false
                        }
                    }
                },
                border = BorderStroke(1.dp, palette.dividerMuted),
                modifier = Modifier.testTag("weather_refresh_button")
            ) {
                Icon(AutoDeckKiaNavGlyphs.refresh(), contentDescription = null, tint = palette.textPrimary, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(if (isRefreshing) "Checking..." else "Refresh Online", color = palette.textPrimary)
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Left: Live/Cached snapshot + Manual Reading card
            Column(
                modifier = Modifier.weight(0.46f),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Live / Cached Open-Meteo snapshot
                Surface(
                    color = palette.panelMid,
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, palette.borderSubtle),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val badge = WeatherCentreCodec.freshnessLabel(
                            isLiveSource = cachedSnapshot.temperatureC != null && cachedSnapshot.isOnline && !cachedSnapshot.isCachedOffline,
                            isManual = false,
                            updatedAtEpochMs = cachedSnapshot.updatedAtEpochMs
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Last Online Reading",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = palette.textPrimary
                            )
                            Text(
                                text = badge,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (badge.startsWith("Live")) palette.statusGreen else palette.warningAmber
                            )
                        }
                        val cachedTemp = cachedSnapshot.temperatureC
                        if (cachedTemp != null) {
                            Text(
                                text = "${cachedTemp.toInt()}°C",
                                style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.SemiBold),
                                color = palette.textPrimary
                            )
                            Text(
                                text = listOf(cachedSnapshot.conditionLabel, cachedSnapshot.locationLabel)
                                    .filter { it.isNotBlank() }
                                    .joinToString(" • "),
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.textSecondary
                            )
                        } else {
                            Text(
                                text = "No cached online reading",
                                style = MaterialTheme.typography.titleMedium,
                                color = palette.textSecondary
                            )
                            Text(
                                text = cachedSnapshot.statusDetail.ifBlank {
                                    "Connect to the internet and tap Refresh Online, or enter a manual reading below."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textSecondary
                            )
                        }
                    }
                }

                // Manual offline reading card
                Surface(
                    color = palette.panelMid,
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, palette.borderSubtle),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val manual = localData.manualReading
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Manual Local Reading",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = palette.textPrimary
                            )
                            IconButton(
                                onClick = {
                                    playUiClick()
                                    showManualDialog = true
                                },
                                modifier = Modifier.testTag("weather_edit_manual_button")
                            ) {
                                Icon(AutoDeckKiaNavGlyphs.edit(), contentDescription = "Edit manual reading", tint = palette.accent)
                            }
                        }
                        if (manual != null && manual.hasData) {
                            Text(
                                text = WeatherCentreCodec.freshnessLabel(
                                    isLiveSource = false,
                                    isManual = true,
                                    updatedAtEpochMs = manual.recordedAtEpochMs
                                ),
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.accent
                            )
                            Text(
                                text = manual.temperatureC?.let { "${it.toInt()}°C" } ?: "—",
                                style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = palette.textPrimary
                            )
                            val meta = listOfNotNull(
                                manual.conditionLabel.takeIf { it.isNotBlank() },
                                manual.locationLabel.takeIf { it.isNotBlank() },
                                manual.humidityPercent?.let { "Humidity $it%" },
                                manual.windKmh?.let { "Wind ${it.toInt()} km/h" }
                            ).joinToString(" • ")
                            Text(meta, style = MaterialTheme.typography.bodySmall, color = palette.textSecondary)
                        } else {
                            Text(
                                text = "No manual reading saved. Tap edit to log offline weather notes.",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textSecondary
                            )
                        }
                    }
                }
            }

            // Right: Saved Offline Forecasts
            Surface(
                color = palette.panelMid,
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, palette.borderSubtle),
                modifier = Modifier
                    .weight(0.54f)
                    .fillMaxSize()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Saved Offline Forecasts (${localData.savedForecasts.size})",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = palette.textPrimary
                        )
                        Button(
                            onClick = {
                                playUiClick()
                                showForecastDialog = true
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = palette.accent,
                                contentColor = palette.onAccent
                            ),
                            modifier = Modifier.testTag("weather_add_forecast_button")
                        ) {
                            Icon(AutoDeckKiaNavGlyphs.add(), contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Add")
                        }
                    }
                    if (localData.savedForecasts.isEmpty()) {
                        Column(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(AutoDeckKiaVehicleMediaGlyphs.cloud(), contentDescription = null, tint = palette.iconSubtle, modifier = Modifier.size(40.dp))
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = "No offline forecast entries saved.",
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
                            items(localData.savedForecasts, key = { it.id }) { fc ->
                                Surface(
                                    color = palette.panelElevated,
                                    shape = RoundedCornerShape(14.dp),
                                    border = BorderStroke(1.dp, palette.borderSubtle),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "${fc.dayLabel} • ${fc.minTempC.toInt()}° / ${fc.maxTempC.toInt()}°C",
                                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                                color = palette.textPrimary
                                            )
                                            Text(
                                                text = listOf(fc.condition, fc.notes).filter { it.isNotBlank() }.joinToString(" — "),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = palette.textSecondary
                                            )
                                        }
                                        IconButton(
                                            onClick = {
                                                playUiClick()
                                                localData = localStore.deleteForecast(fc.id)
                                            }
                                        ) {
                                            Icon(AutoDeckKiaNavGlyphs.delete(), contentDescription = "Delete forecast", tint = palette.errorCoral)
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

    if (showManualDialog) {
        ManualWeatherDialog(
            initial = localData.manualReading,
            onDismiss = { showManualDialog = false },
            onSave = { reading ->
                localData = localStore.saveManualReading(reading)
                showManualDialog = false
            }
        )
    }

    if (showForecastDialog) {
        AddOfflineForecastDialog(
            onDismiss = { showForecastDialog = false },
            onSave = { fc ->
                localData = localStore.addForecast(fc)
                showForecastDialog = false
            }
        )
    }
}

@Composable
private fun ManualWeatherDialog(
    initial: ManualWeatherReading?,
    onDismiss: () -> Unit,
    onSave: (ManualWeatherReading) -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    var location by remember { mutableStateOf(initial?.locationLabel.orEmpty()) }
    var tempText by remember { mutableStateOf(initial?.temperatureC?.toInt()?.toString().orEmpty()) }
    var condition by remember { mutableStateOf(initial?.conditionLabel.orEmpty()) }
    var humidityText by remember { mutableStateOf(initial?.humidityPercent?.toString().orEmpty()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.notificationCardBg,
        title = { Text("Manual Local Reading", color = palette.textPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = location, onValueChange = { location = it }, label = { Text("City / Area") }, singleLine = true)
                OutlinedTextField(
                    value = tempText,
                    onValueChange = { tempText = it },
                    label = { Text("Temperature (°C)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true
                )
                OutlinedTextField(value = condition, onValueChange = { condition = it }, label = { Text("Condition (e.g. Clear, Rain)") }, singleLine = true)
                OutlinedTextField(
                    value = humidityText,
                    onValueChange = { humidityText = it },
                    label = { Text("Humidity (%)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onSave(
                        ManualWeatherReading(
                            locationLabel = location.trim(),
                            temperatureC = tempText.toDoubleOrNull(),
                            conditionLabel = condition.trim(),
                            humidityPercent = humidityText.toIntOrNull()?.coerceIn(0, 100),
                            recordedAtEpochMs = System.currentTimeMillis()
                        )
                    )
                }
            ) {
                Text("Save", color = palette.accent)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = palette.textSecondary) }
        }
    )
}

@Composable
private fun AddOfflineForecastDialog(
    onDismiss: () -> Unit,
    onSave: (SavedOfflineForecast) -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    var dayLabel by remember { mutableStateOf("") }
    var minText by remember { mutableStateOf("") }
    var maxText by remember { mutableStateOf("") }
    var condition by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.notificationCardBg,
        title = { Text("Add Offline Forecast", color = palette.textPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = dayLabel, onValueChange = { dayLabel = it }, label = { Text("Day (e.g. Mon, 21 Dec)") }, singleLine = true)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = minText,
                        onValueChange = { minText = it },
                        label = { Text("Min °C") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = maxText,
                        onValueChange = { maxText = it },
                        label = { Text("Max °C") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(value = condition, onValueChange = { condition = it }, label = { Text("Condition") }, singleLine = true)
                OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Route / travel note") }, singleLine = true)
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val day = dayLabel.trim().ifBlank { return@TextButton }
                    onSave(
                        SavedOfflineForecast(
                            dayLabel = day,
                            minTempC = minText.toDoubleOrNull() ?: 0.0,
                            maxTempC = maxText.toDoubleOrNull() ?: 0.0,
                            condition = condition.trim().ifBlank { "Offline note" },
                            notes = notes.trim(),
                            savedAtEpochMs = System.currentTimeMillis()
                        )
                    )
                }
            ) {
                Text("Save", color = palette.accent)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = palette.textSecondary) }
        }
    )
}
