package com.example.ui.parking

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.maps.AutoDeckMapsUiState
import com.example.maps.CameraCommand
import com.example.maps.MapsGpsTelemetry
import com.example.maps.OfflineMapStyleResolver
import com.example.maps.OfflinePlaceResult
import com.example.maps.PlaceCategory
import com.example.parking.ParkingMemoryMath
import com.example.parking.ParkingRecordSource
import com.example.parking.ParkingSpotRecord
import com.example.system.LocalUiSoundFeedback
import com.example.ui.components.OemHorizontalAccentDivider
import com.example.ui.components.OemPanelCard
import com.example.ui.icons.AutoDeckKiaNavGlyphs
import com.example.ui.maps.MapLibreCanvasView
import com.example.ui.theme.AutoDeckThemeId
import com.example.ui.theme.LocalAutoDeckTheme
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun ParkingMemoryMapCard(
    record: ParkingSpotRecord,
    gpsTelemetry: MapsGpsTelemetry,
    mapsState: AutoDeckMapsUiState,
    isOnline: Boolean,
    hasExternalNavApp: Boolean,
    onNavigateBack: (ParkingSpotRecord) -> Unit,
    onEditNotes: (ParkingSpotRecord) -> Unit,
    onDeleteRecord: (ParkingSpotRecord) -> Unit,
    onOpenOfflineMaps: () -> Unit,
    onUpdateLocation: ((ParkingSpotRecord) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current

    val hasValidPackage = mapsState.activePackage?.integrity?.isValid == true
    val effectiveTheme = remember(mapsState.themePreference, palette.isLightTheme, palette.id) {
        OfflineMapStyleResolver.resolveEffectiveTheme(
            preference = mapsState.themePreference,
            isLauncherLightTheme = palette.isLightTheme,
            isBeigeLauncherTheme = palette.id == AutoDeckThemeId.BEIGE
        )
    }
    val styleJson = remember(
        effectiveTheme,
        mapsState.activePackage?.manifest?.packageId,
        mapsState.styleRevision,
        mapsState.localTileUrlTemplate
    ) {
        OfflineMapStyleResolver.buildStyleJson(
            theme = effectiveTheme,
            activePackage = mapsState.activePackage,
            localTileUrlTemplate = mapsState.localTileUrlTemplate,
            mbtilesMetadata = mapsState.mbtilesMetadata
        )
    }

    var recenterCounter by remember(record.id) { mutableStateOf(1L) }

    val destinationPin = remember(record.id, record.latitude, record.longitude, record.displayTitle) {
        if (record.hasValidCoordinates) {
            OfflinePlaceResult(
                id = "parking_${record.id}",
                name = record.displayTitle,
                category = PlaceCategory.ALL,
                categoryLabel = "Parked Vehicle",
                addressLine = record.summaryLocationLine.ifBlank { record.notes },
                cityOrTown = "",
                district = "",
                state = "",
                latitude = record.latitude!!,
                longitude = record.longitude!!,
                isSaved = true,
                savedLabel = record.displayTitle
            )
        } else null
    }

    val distanceAndBearing = remember(
        record.latitude,
        record.longitude,
        gpsTelemetry.hasLocationFix,
        gpsTelemetry.latitude,
        gpsTelemetry.longitude
    ) {
        if (record.hasValidCoordinates &&
            gpsTelemetry.hasLocationFix &&
            ParkingMemoryMath.areValidCoordinates(gpsTelemetry.latitude, gpsTelemetry.longitude)
        ) {
            val d = ParkingMemoryMath.distanceMeters(
                gpsTelemetry.latitude!!,
                gpsTelemetry.longitude!!,
                record.latitude!!,
                record.longitude!!
            )
            val b = ParkingMemoryMath.bearingDegrees(
                gpsTelemetry.latitude,
                gpsTelemetry.longitude,
                record.latitude,
                record.longitude
            )
            d to b
        } else {
            null
        }
    }

    val (sourceLabel, sourceColor) = when (record.source) {
        ParkingRecordSource.GPS_FIX -> stringResource(R.string.parking_memory_source_gps) to palette.statusGreen
        ParkingRecordSource.GPS_LAST_KNOWN -> stringResource(R.string.parking_memory_source_last_known) to palette.warningAmber
        ParkingRecordSource.MANUAL_NOTES -> stringResource(R.string.parking_memory_source_manual) to palette.accent
    }

    OemPanelCard(
        cornerRadius = 18.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag("parking_memory_detail_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Title & source pill
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = AutoDeckKiaNavGlyphs.parking(filled = true),
                    contentDescription = null,
                    tint = palette.accent,
                    modifier = Modifier.size(22.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = record.displayTitle,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = palette.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${ParkingMemoryMath.formatDateTime(record.savedAtEpochMs)} • ${ParkingMemoryMath.formatRelativeAge(record.savedAtEpochMs)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(sourceColor.copy(alpha = 0.16f))
                        .border(BorderStroke(1.dp, sourceColor.copy(alpha = 0.45f)), RoundedCornerShape(8.dp))
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = if (record.isManuallyEntered && record.hasValidCoordinates) {
                            "$sourceLabel • Coords"
                        } else {
                            sourceLabel
                        },
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = sourceColor,
                        maxLines = 1
                    )
                }
            }

            OemHorizontalAccentDivider()

            // Map viewport (real MapLibre when offline map package is ready, otherwise honest offline radar)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(210.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(palette.backgroundBottom.copy(alpha = 0.85f))
                    .border(BorderStroke(1.dp, palette.borderSubtle), RoundedCornerShape(14.dp))
                    .testTag("parking_memory_map_container")
            ) {
                when {
                    record.hasValidCoordinates && hasValidPackage && destinationPin != null -> {
                        val cameraCommand = remember(record.id, recenterCounter) {
                            CameraCommand(
                                id = recenterCounter,
                                latitude = record.latitude!!,
                                longitude = record.longitude!!,
                                zoom = 16.0,
                                animate = recenterCounter > 1L
                            )
                        }
                        MapLibreCanvasView(
                            styleJson = styleJson,
                            effectiveTheme = effectiveTheme,
                            gps = gpsTelemetry,
                            routeOptions = emptyList(),
                            selectedRouteIndex = 0,
                            selectedDestination = destinationPin,
                            cameraCommand = cameraCommand,
                            onMapMovedManually = { _, _, _, _ -> },
                            modifier = Modifier.fillMaxSize()
                        )
                        Surface(
                            color = palette.panelMid.copy(alpha = 0.88f),
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, palette.borderSubtle),
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(8.dp)
                        ) {
                            Text(
                                text = mapsState.activePackage?.manifest?.regionName?.let {
                                    "Offline Map • $it"
                                } ?: stringResource(R.string.parking_memory_offline_map_active),
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = palette.textPrimary,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                        OutlinedButton(
                            onClick = {
                                playUiClick()
                                recenterCounter += 1L
                            },
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = palette.panelMid.copy(alpha = 0.9f),
                                contentColor = palette.textPrimary
                            ),
                            border = BorderStroke(1.dp, palette.borderSubtle),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(8.dp)
                                .minimumInteractiveComponentSize()
                                .testTag("parking_map_recenter_button")
                        ) {
                            Text(stringResource(R.string.parking_memory_recenter), maxLines = 1)
                        }
                    }

                    record.hasValidCoordinates -> {
                        OfflineCoordinateRadarFallback(
                            record = record,
                            distanceAndBearing = distanceAndBearing,
                            isOnline = isOnline,
                            onOpenOfflineMaps = onOpenOfflineMaps
                        )
                    }

                    else -> {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(18.dp)
                                .testTag("parking_memory_no_coords_placeholder"),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = AutoDeckKiaNavGlyphs.edit(),
                                contentDescription = null,
                                tint = palette.accent,
                                modifier = Modifier.size(30.dp)
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = stringResource(R.string.parking_memory_manual_only_title),
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = palette.textPrimary,
                                textAlign = TextAlign.Center
                            )
                            Text(
                                text = stringResource(R.string.parking_memory_manual_only_desc),
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textSecondary,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }

            // Location details
            if (record.hasValidCoordinates) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = buildString {
                            append(ParkingMemoryMath.formatCoordinatePair(record.latitude!!, record.longitude!!))
                            record.accuracyMeters?.let { append(" • ±${it.toInt()} m") }
                        },
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFeatureSettings = "tnum",
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = palette.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    distanceAndBearing?.let { (meters, bearing) ->
                        Text(
                            text = "${ParkingMemoryMath.formatDistance(meters)} • ${ParkingMemoryMath.cardinalDirection(bearing)}",
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontFeatureSettings = "tnum",
                                fontWeight = FontWeight.Bold
                            ),
                            color = palette.accent,
                            maxLines = 1
                        )
                    }
                }
            }

            if (record.address.isNotBlank()) {
                Text(
                    text = record.address,
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                    color = palette.textPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.testTag("parking_memory_address_text")
                )
            }

            if (record.summaryLocationLine.isNotBlank()) {
                Text(
                    text = record.summaryLocationLine,
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                    color = palette.accent
                )
            }

            if (record.notes.isNotBlank()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(palette.panelElevated.copy(alpha = 0.55f))
                        .padding(horizontal = 10.dp, vertical = 8.dp)
                ) {
                    Text(
                        text = record.notes,
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textPrimary
                    )
                }
            }

            if (record.canNavigate && !hasExternalNavApp) {
                Text(
                    text = stringResource(R.string.parking_memory_no_nav_app_notice),
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.warningAmber,
                    modifier = Modifier.testTag("parking_no_nav_app_notice")
                )
            }

            // Primary action buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = {
                        playUiClick()
                        onNavigateBack(record)
                    },
                    enabled = record.canNavigate && hasExternalNavApp,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.accent,
                        contentColor = palette.onAccent
                    ),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("parking_navigate_back_button")
                ) {
                    Icon(
                        imageVector = AutoDeckKiaNavGlyphs.navigation(filled = true),
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.parking_memory_navigate_back),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (onUpdateLocation != null) {
                    OutlinedButton(
                        onClick = {
                            playUiClick()
                            onUpdateLocation(record)
                        },
                        border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.6f)),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("parking_update_location_button")
                    ) {
                        Icon(
                            imageVector = AutoDeckKiaNavGlyphs.refresh(),
                            contentDescription = stringResource(R.string.parking_memory_update_location),
                            tint = palette.accent,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(text = stringResource(R.string.parking_memory_update_location), maxLines = 1)
                    }
                }

                OutlinedButton(
                    onClick = {
                        playUiClick()
                        onEditNotes(record)
                    },
                    border = BorderStroke(1.dp, palette.borderSubtle),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("parking_edit_notes_button")
                ) {
                    Icon(
                        imageVector = AutoDeckKiaNavGlyphs.edit(),
                        contentDescription = stringResource(R.string.parking_memory_edit_notes),
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(text = stringResource(R.string.parking_memory_edit_notes), maxLines = 1)
                }

                OutlinedButton(
                    onClick = {
                        playUiClick()
                        onDeleteRecord(record)
                    },
                    border = BorderStroke(1.dp, palette.errorCoral.copy(alpha = 0.6f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.errorCoral),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("parking_delete_record_button")
                ) {
                    Icon(
                        imageVector = AutoDeckKiaNavGlyphs.delete(),
                        contentDescription = stringResource(R.string.parking_memory_delete_cta),
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun OfflineCoordinateRadarFallback(
    record: ParkingSpotRecord,
    distanceAndBearing: Pair<Double, Double>?,
    isOnline: Boolean,
    onOpenOfflineMaps: () -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current

    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(12.dp)
            .testTag("parking_memory_offline_radar")
    ) {
        Canvas(
            modifier = Modifier
                .size(120.dp)
                .align(Alignment.CenterStart)
        ) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val maxR = size.minDimension * 0.45f
            drawCircle(
                color = palette.borderSubtle.copy(alpha = 0.7f),
                radius = maxR,
                center = center,
                style = Stroke(width = 1.5.dp.toPx())
            )
            drawCircle(
                color = palette.borderSubtle.copy(alpha = 0.45f),
                radius = maxR * 0.58f,
                center = center,
                style = Stroke(width = 1.dp.toPx())
            )
            drawLine(
                color = palette.borderSubtle.copy(alpha = 0.4f),
                start = Offset(center.x - maxR, center.y),
                end = Offset(center.x + maxR, center.y),
                strokeWidth = 1.dp.toPx()
            )
            drawLine(
                color = palette.borderSubtle.copy(alpha = 0.4f),
                start = Offset(center.x, center.y - maxR),
                end = Offset(center.x, center.y + maxR),
                strokeWidth = 1.dp.toPx()
            )
            // Center marker (current device or pin)
            drawCircle(
                color = palette.accent,
                radius = 5.dp.toPx(),
                center = center
            )
            // Saved spot relative bearing vector when live GPS fix is present
            if (distanceAndBearing != null) {
                val rad = Math.toRadians(distanceAndBearing.second - 90.0)
                val target = Offset(
                    x = center.x + (cos(rad) * maxR * 0.78f).toFloat(),
                    y = center.y + (sin(rad) * maxR * 0.78f).toFloat()
                )
                drawLine(
                    color = palette.statusGreen,
                    start = center,
                    end = target,
                    strokeWidth = 2.5.dp.toPx()
                )
                drawCircle(
                    color = palette.statusGreen,
                    radius = 7.dp.toPx(),
                    center = target
                )
            }
        }

        Column(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .fillMaxWidth(0.62f),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = stringResource(R.string.parking_memory_map_unavailable_title),
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = palette.textPrimary
            )
            Text(
                text = if (isOnline) {
                    stringResource(R.string.parking_memory_map_no_offline_pkg)
                } else {
                    stringResource(R.string.parking_memory_map_offline_notice)
                },
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary
            )
            distanceAndBearing?.let { (meters, bearing) ->
                Text(
                    text = "Straight-line: ${ParkingMemoryMath.formatDistance(meters)} ${ParkingMemoryMath.cardinalDirection(bearing)} (${bearing.toInt()}°)",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.Bold,
                        fontFeatureSettings = "tnum"
                    ),
                    color = palette.statusGreen
                )
            } ?: Text(
                text = ParkingMemoryMath.formatCoordinatePair(record.latitude!!, record.longitude!!),
                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                color = palette.accent
            )
            OutlinedButton(
                onClick = {
                    playUiClick()
                    onOpenOfflineMaps()
                },
                border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.55f)),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("parking_open_offline_maps_button")
            ) {
                Text(stringResource(R.string.parking_memory_open_maps_setup), maxLines = 1)
            }
        }
    }
}
