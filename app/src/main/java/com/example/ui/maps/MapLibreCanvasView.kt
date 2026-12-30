package com.example.ui.maps

import android.graphics.Color as AndroidColor
import android.os.Bundle
import android.view.ViewGroup
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.maps.CameraCommand
import com.example.maps.MaharashtraRegionSpec
import com.example.maps.MapThemeMode
import com.example.maps.MapsGpsStatus
import com.example.maps.MapsGpsTelemetry
import com.example.maps.OfflinePlaceResult
import com.example.maps.OfflineRouteOption
import org.json.JSONArray
import org.json.JSONObject
import org.maplibre.android.MapLibre
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapLibreMapOptions
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import org.maplibre.android.style.layers.CircleLayer
import org.maplibre.android.style.layers.LineLayer
import org.maplibre.android.style.layers.Property
import org.maplibre.android.style.layers.PropertyFactory
import org.maplibre.android.style.sources.GeoJsonSource

private const val SRC_ALTERNATIVE_ROUTE = "autodeck-alt-route-src"
private const val SRC_ACTIVE_ROUTE = "autodeck-active-route-src"
private const val SRC_DESTINATION_PIN = "autodeck-destination-src"
private const val SRC_USER_GPS = "autodeck-user-gps-src"

private const val LAYER_ALT_ROUTE = "autodeck-alt-route-layer"
private const val LAYER_ACTIVE_ROUTE_CASING = "autodeck-active-route-casing"
private const val LAYER_ACTIVE_ROUTE = "autodeck-active-route-layer"
private const val LAYER_DESTINATION_HALO = "autodeck-dest-halo-layer"
private const val LAYER_DESTINATION_PIN = "autodeck-dest-pin-layer"
private const val LAYER_USER_ACCURACY = "autodeck-user-accuracy-layer"
private const val LAYER_USER_DOT = "autodeck-user-dot-layer"

/**
 * Full-screen MapLibre Native OpenGL ES map canvas optimized for Android 10.1 head units:
 * - Uses `textureMode(true)` for reliable compositing inside Jetpack Compose [AndroidView].
 * - Renders strictly from local `.mbtiles` / `.pmtiles` offline style JSON (or empty canvas when none installed).
 * - Overlays live GPS fix (dimmed on signal loss, hidden without a fix), destination pin, and
 *   GraphHopper primary + alternative route polylines via GeoJsonSources.
 */
@Composable
fun MapLibreCanvasView(
    styleJson: String,
    effectiveTheme: MapThemeMode,
    gps: MapsGpsTelemetry,
    routeOptions: List<OfflineRouteOption>,
    selectedRouteIndex: Int,
    selectedDestination: OfflinePlaceResult?,
    cameraCommand: CameraCommand?,
    onMapMovedManually: (lat: Double, lon: Double, zoom: Double, byUserGesture: Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val currentMoveCallback by rememberUpdatedState(onMapMovedManually)

    var mapInitError by remember { mutableStateOf<String?>(null) }
    var mapLibreMap by remember { mutableStateOf<MapLibreMap?>(null) }
    var styleReadyToken by remember { mutableStateOf(0L) }
    var appliedCameraId by remember { mutableStateOf(-1L) }

    val mapView = remember(context) {
        try {
            MapLibre.getInstance(context.applicationContext)
            val options = MapLibreMapOptions.createFromAttributes(context)
                .textureMode(true)
                .compassEnabled(false)
                .logoEnabled(false)
                .attributionEnabled(false)
            MapView(context, options).apply {
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
                onCreate(Bundle())
            }
        } catch (t: Throwable) {
            mapInitError = t.message ?: "MapLibre native OpenGL library unavailable in this runtime."
            null
        }
    }

    if (mapView == null) {
        val bg = when (effectiveTheme) {
            MapThemeMode.BEIGE -> Color(0xFFEAE0CF)
            MapThemeMode.LIGHT -> Color(0xFFEDF0F4)
            MapThemeMode.DARK, MapThemeMode.AUTO -> Color(0xFF101624)
        }
        val fg = if (effectiveTheme == MapThemeMode.BEIGE || effectiveTheme == MapThemeMode.LIGHT) {
            Color(0xFF2B2118)
        } else {
            Color(0xFFDCE6F8)
        }
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(bg)
                .testTag("maplibre_fallback_canvas"),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.padding(24.dp)
            ) {
                Text(
                    text = "Map Canvas Standby",
                    color = fg,
                    fontWeight = FontWeight.SemiBold
                )
                if (!mapInitError.isNullOrBlank()) {
                    Text(
                        text = mapInitError.orEmpty(),
                        color = fg.copy(alpha = 0.7f)
                    )
                }
            }
        }
        return
    }

    DisposableEffect(lifecycleOwner, mapView) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> runCatching { mapView.onStart() }
                Lifecycle.Event.ON_RESUME -> runCatching { mapView.onResume() }
                Lifecycle.Event.ON_PAUSE -> runCatching { mapView.onPause() }
                Lifecycle.Event.ON_STOP -> runCatching { mapView.onStop() }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) {
            runCatching { mapView.onStart() }
        }
        if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
            runCatching { mapView.onResume() }
        }

        mapView.getMapAsync { map ->
            mapLibreMap = map
            map.uiSettings.apply {
                isCompassEnabled = false
                isLogoEnabled = false
                isAttributionEnabled = false
                isRotateGesturesEnabled = true
                isTiltGesturesEnabled = true
                isZoomGesturesEnabled = true
                isScrollGesturesEnabled = true
            }
            val initialLat = gps.latitude ?: MaharashtraRegionSpec.CENTER_LAT
            val initialLon = gps.longitude ?: MaharashtraRegionSpec.CENTER_LON
            map.cameraPosition = CameraPosition.Builder()
                .target(LatLng(initialLat, initialLon))
                .zoom(MaharashtraRegionSpec.DEFAULT_ZOOM)
                .build()

            map.addOnCameraMoveStartedListener { reason ->
                val byGesture = reason == MapLibreMap.OnCameraMoveStartedListener.REASON_API_GESTURE
                if (byGesture) {
                    val cam = map.cameraPosition
                    val target = cam.target
                    if (target != null) {
                        currentMoveCallback(target.latitude, target.longitude, cam.zoom, true)
                    }
                }
            }
            map.addOnCameraIdleListener {
                val cam = map.cameraPosition
                val target = cam.target
                if (target != null) {
                    currentMoveCallback(target.latitude, target.longitude, cam.zoom, false)
                }
            }
        }

        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            runCatching {
                mapView.onPause()
                mapView.onStop()
                mapView.onDestroy()
            }
        }
    }

    // Apply offline MapLibre style JSON whenever theme or installed offline package changes
    LaunchedEffect(mapLibreMap, styleJson) {
        val map = mapLibreMap ?: return@LaunchedEffect
        map.setStyle(Style.Builder().fromJson(styleJson)) { loadedStyle ->
            ensureOverlaySourcesAndLayers(loadedStyle, effectiveTheme)
            styleReadyToken += 1L
        }
    }

    // Sync GeoJSON overlays (GPS dot, destination pin, primary & alt routes)
    LaunchedEffect(
        mapLibreMap,
        styleReadyToken,
        gps,
        routeOptions,
        selectedRouteIndex,
        selectedDestination,
        effectiveTheme
    ) {
        val map = mapLibreMap ?: return@LaunchedEffect
        val style = map.style ?: return@LaunchedEffect
        if (!style.isFullyLoaded) return@LaunchedEffect
        ensureOverlaySourcesAndLayers(style, effectiveTheme)

        val altRoute = routeOptions.firstOrNull { it.index != selectedRouteIndex }
        val activeRoute = routeOptions.getOrNull(selectedRouteIndex) ?: routeOptions.firstOrNull()

        style.getSourceAs<GeoJsonSource>(SRC_ALTERNATIVE_ROUTE)
            ?.setGeoJson(buildRouteGeoJson(altRoute))

        style.getSourceAs<GeoJsonSource>(SRC_ACTIVE_ROUTE)
            ?.setGeoJson(buildRouteGeoJson(activeRoute))

        style.getSourceAs<GeoJsonSource>(SRC_DESTINATION_PIN)
            ?.setGeoJson(buildDestinationGeoJson(selectedDestination))

        style.getSourceAs<GeoJsonSource>(SRC_USER_GPS)
            ?.setGeoJson(buildUserGpsGeoJson(gps))

        val isSignalLost = gps.status == MapsGpsStatus.SIGNAL_LOST || gps.isLastKnownFallback
        val dotColor = if (isSignalLost) "#F2A93B" else "#1E88E5"
        style.getLayerAs<CircleLayer>(LAYER_USER_DOT)?.setProperties(
            PropertyFactory.circleColor(AndroidColor.parseColor(dotColor))
        )
    }

    // Execute explicit camera animations (GPS follow, recenter, zoom +/-, destination focus, 2D/3D)
    LaunchedEffect(mapLibreMap, cameraCommand) {
        val map = mapLibreMap ?: return@LaunchedEffect
        val cmd = cameraCommand ?: return@LaunchedEffect
        if (cmd.id == appliedCameraId) return@LaunchedEffect
        appliedCameraId = cmd.id

        val position = CameraPosition.Builder()
            .target(LatLng(cmd.latitude, cmd.longitude))
            .zoom(cmd.zoom)
            .tilt(cmd.tiltDegrees)
            .bearing(cmd.bearingDegrees)
            .build()
        val update = CameraUpdateFactory.newCameraPosition(position)
        if (cmd.animate) {
            map.animateCamera(update, 480)
        } else {
            map.moveCamera(update)
        }
    }

    AndroidView(
        factory = { mapView },
        modifier = modifier
            .fillMaxSize()
            .testTag("maplibre_native_view")
    )
}

private fun ensureOverlaySourcesAndLayers(style: Style, theme: MapThemeMode) {
    val routeAccent = if (theme == MapThemeMode.BEIGE) "#B66524" else "#3B9EFF"
    val routeCasing = if (theme == MapThemeMode.BEIGE || theme == MapThemeMode.LIGHT) "#FFFFFF" else "#09182E"
    val altRouteColor = if (theme == MapThemeMode.BEIGE) "#9B8A75" else "#647896"

    if (style.getSource(SRC_ALTERNATIVE_ROUTE) == null) {
        style.addSource(GeoJsonSource(SRC_ALTERNATIVE_ROUTE, EMPTY_FEATURE_COLLECTION))
    }
    if (style.getSource(SRC_ACTIVE_ROUTE) == null) {
        style.addSource(GeoJsonSource(SRC_ACTIVE_ROUTE, EMPTY_FEATURE_COLLECTION))
    }
    if (style.getSource(SRC_DESTINATION_PIN) == null) {
        style.addSource(GeoJsonSource(SRC_DESTINATION_PIN, EMPTY_FEATURE_COLLECTION))
    }
    if (style.getSource(SRC_USER_GPS) == null) {
        style.addSource(GeoJsonSource(SRC_USER_GPS, EMPTY_FEATURE_COLLECTION))
    }

    if (style.getLayer(LAYER_ALT_ROUTE) == null) {
        style.addLayer(
            LineLayer(LAYER_ALT_ROUTE, SRC_ALTERNATIVE_ROUTE).withProperties(
                PropertyFactory.lineColor(AndroidColor.parseColor(altRouteColor)),
                PropertyFactory.lineWidth(5.5f),
                PropertyFactory.lineCap(Property.LINE_CAP_ROUND),
                PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND),
                PropertyFactory.lineOpacity(0.75f)
            )
        )
    }

    if (style.getLayer(LAYER_ACTIVE_ROUTE_CASING) == null) {
        style.addLayer(
            LineLayer(LAYER_ACTIVE_ROUTE_CASING, SRC_ACTIVE_ROUTE).withProperties(
                PropertyFactory.lineColor(AndroidColor.parseColor(routeCasing)),
                PropertyFactory.lineWidth(10.5f),
                PropertyFactory.lineCap(Property.LINE_CAP_ROUND),
                PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND)
            )
        )
    } else {
        style.getLayerAs<LineLayer>(LAYER_ACTIVE_ROUTE_CASING)?.setProperties(
            PropertyFactory.lineColor(AndroidColor.parseColor(routeCasing))
        )
    }

    if (style.getLayer(LAYER_ACTIVE_ROUTE) == null) {
        style.addLayer(
            LineLayer(LAYER_ACTIVE_ROUTE, SRC_ACTIVE_ROUTE).withProperties(
                PropertyFactory.lineColor(AndroidColor.parseColor(routeAccent)),
                PropertyFactory.lineWidth(6.5f),
                PropertyFactory.lineCap(Property.LINE_CAP_ROUND),
                PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND)
            )
        )
    } else {
        style.getLayerAs<LineLayer>(LAYER_ACTIVE_ROUTE)?.setProperties(
            PropertyFactory.lineColor(AndroidColor.parseColor(routeAccent))
        )
    }

    if (style.getLayer(LAYER_DESTINATION_HALO) == null) {
        style.addLayer(
            CircleLayer(LAYER_DESTINATION_HALO, SRC_DESTINATION_PIN).withProperties(
                PropertyFactory.circleRadius(14f),
                PropertyFactory.circleColor(AndroidColor.parseColor("#33E53935")),
                PropertyFactory.circleStrokeWidth(2f),
                PropertyFactory.circleStrokeColor(AndroidColor.parseColor("#E53935"))
            )
        )
    }

    if (style.getLayer(LAYER_DESTINATION_PIN) == null) {
        style.addLayer(
            CircleLayer(LAYER_DESTINATION_PIN, SRC_DESTINATION_PIN).withProperties(
                PropertyFactory.circleRadius(7.5f),
                PropertyFactory.circleColor(AndroidColor.parseColor("#E53935")),
                PropertyFactory.circleStrokeWidth(2.5f),
                PropertyFactory.circleStrokeColor(AndroidColor.WHITE)
            )
        )
    }

    if (style.getLayer(LAYER_USER_ACCURACY) == null) {
        style.addLayer(
            CircleLayer(LAYER_USER_ACCURACY, SRC_USER_GPS).withProperties(
                PropertyFactory.circleRadius(18f),
                PropertyFactory.circleColor(AndroidColor.parseColor("#2942A5F5")),
                PropertyFactory.circleStrokeWidth(1.5f),
                PropertyFactory.circleStrokeColor(AndroidColor.parseColor("#8042A5F5"))
            )
        )
    }

    if (style.getLayer(LAYER_USER_DOT) == null) {
        style.addLayer(
            CircleLayer(LAYER_USER_DOT, SRC_USER_GPS).withProperties(
                PropertyFactory.circleRadius(8.5f),
                PropertyFactory.circleColor(AndroidColor.parseColor("#1E88E5")),
                PropertyFactory.circleStrokeWidth(3f),
                PropertyFactory.circleStrokeColor(AndroidColor.WHITE)
            )
        )
    }
}

private const val EMPTY_FEATURE_COLLECTION = """{"type":"FeatureCollection","features":[]}"""

private fun buildUserGpsGeoJson(gps: MapsGpsTelemetry): String {
    val lat = gps.latitude
    val lon = gps.longitude
    if (!gps.hasLocationFix || lat == null || lon == null) return EMPTY_FEATURE_COLLECTION
    return pointFeatureCollection(lon, lat)
}

private fun buildDestinationGeoJson(destination: OfflinePlaceResult?): String {
    if (destination == null) return EMPTY_FEATURE_COLLECTION
    return pointFeatureCollection(destination.longitude, destination.latitude)
}

private fun pointFeatureCollection(lon: Double, lat: Double): String {
    val coords = JSONArray().put(lon).put(lat)
    val geom = JSONObject().put("type", "Point").put("coordinates", coords)
    val feat = JSONObject().put("type", "Feature").put("geometry", geom).put("properties", JSONObject())
    return JSONObject().put("type", "FeatureCollection").put("features", JSONArray().put(feat)).toString()
}

private fun buildRouteGeoJson(route: OfflineRouteOption?): String {
    if (route == null || route.polyline.size < 2) return EMPTY_FEATURE_COLLECTION
    val coords = JSONArray()
    route.polyline.forEach { pt ->
        coords.put(JSONArray().put(pt.longitude).put(pt.latitude))
    }
    val geom = JSONObject().put("type", "LineString").put("coordinates", coords)
    val feat = JSONObject().put("type", "Feature").put("geometry", geom).put("properties", JSONObject())
    return JSONObject().put("type", "FeatureCollection").put("features", JSONArray().put(feat)).toString()
}
