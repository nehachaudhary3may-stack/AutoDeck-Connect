package com.example.ui.vehiclecare

import android.content.Context
import android.os.Build
import android.view.Choreographer
import android.view.TextureView
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import com.example.ui.icons.AutoDeckKiaNavGlyphs
import com.example.ui.icons.AutoDeckKiaVehicleMediaGlyphs
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.example.R
import com.example.system.LocalUiSoundFeedback
import com.example.ui.theme.LocalAutoDeckTheme
import com.google.android.filament.Camera
import com.google.android.filament.Engine
import com.google.android.filament.EntityManager
import com.google.android.filament.IndirectLight
import com.google.android.filament.LightManager
import com.google.android.filament.Renderer
import com.google.android.filament.Scene
import com.google.android.filament.SwapChain
import com.google.android.filament.View
import com.google.android.filament.Viewport
import com.google.android.filament.android.UiHelper
import com.google.android.filament.gltfio.AssetLoader
import com.google.android.filament.gltfio.FilamentAsset
import com.google.android.filament.gltfio.ResourceLoader
import com.google.android.filament.gltfio.UbershaderProvider
import com.google.android.filament.utils.Utils
import kotlinx.coroutines.launch
import java.nio.ByteBuffer
import kotlin.math.abs
import kotlin.math.roundToInt

private const val CRETA_MODEL_ASSET_PATH = "models/hyundai_creta_e_2020.glb"

private object FilamentRuntimeSupport {
    val isSupported: Boolean by lazy {
        val fingerprint = Build.FINGERPRINT.orEmpty()
        if (fingerprint.contains("robolectric", ignoreCase = true)) {
            false
        } else {
            runCatching {
                Utils.init()
                true
            }.getOrDefault(false)
        }
    }
}

/**
 * Self-contained, GPU/memory-efficient Filament 3D renderer backed by a translucent [TextureView]
 * so it composites cleanly within Jetpack Compose layouts on Android 10.1 head units.
 */
private class CretaFilamentController(
    private val context: Context,
    private val textureView: TextureView
) {
    private var engine: Engine? = null
    private var renderer: Renderer? = null
    private var scene: Scene? = null
    private var view: View? = null
    private var camera: Camera? = null
    private var swapChain: SwapChain? = null
    private var uiHelper: UiHelper? = null

    private var materialProvider: UbershaderProvider? = null
    private var assetLoader: AssetLoader? = null
    private var resourceLoader: ResourceLoader? = null
    private var asset: FilamentAsset? = null
    private var indirectLight: IndirectLight? = null

    private var keyLightEntity: Int = 0
    private var fillLightEntity: Int = 0
    private var rimLightEntity: Int = 0
    private var cameraEntity: Int = 0

    private var needsRender: Boolean = true
    private var currentAzimuthDeg: Float = VehicleCameraPreset.SHOWROOM_360.azimuthDeg
    private var currentPitchDeg: Float = VehicleCameraPreset.SHOWROOM_360.pitchDeg
    private var currentZoom: Float = VehicleCameraPreset.SHOWROOM_360.zoomFactor
    private var pendingPaint: VehiclePaintOption = VehiclePaintCatalog.POLAR_WHITE

    private var isResumed: Boolean = true
    private var isDestroyed: Boolean = false
    private val choreographer = Choreographer.getInstance()

    private val frameCallback = object : Choreographer.FrameCallback {
        override fun doFrame(frameTimeNanos: Long) {
            if (isDestroyed) return
            if (isResumed) {
                choreographer.postFrameCallback(this)
                if (needsRender) {
                    renderFrame(frameTimeNanos)
                }
            }
        }
    }

    fun initialize(): Boolean {
        if (!FilamentRuntimeSupport.isSupported) return false
        return runCatching {
            val eng = Engine.create()
            engine = eng
            renderer = eng.createRenderer().apply {
                clearOptions = clearOptions.apply {
                    clear = true
                    discard = true
                    clearColor = floatArrayOf(0f, 0f, 0f, 0f)
                }
            }
            scene = eng.createScene()
            view = eng.createView().apply {
                // Optimized for head unit GPU/memory: single-pass FXAA, no expensive shadow map pass
                setShadowingEnabled(false)
                antiAliasing = View.AntiAliasing.FXAA
                dithering = View.Dithering.TEMPORAL
                blendMode = View.BlendMode.TRANSLUCENT
            }
            cameraEntity = EntityManager.get().create()
            camera = eng.createCamera(cameraEntity).apply {
                setExposure(16.0f, 1.0f / 125.0f, 100.0f)
            }
            view?.camera = camera
            view?.scene = scene

            setupStudioLighting(eng, scene!!)
            setupAssetLoaders(eng)
            loadCretaGlb(eng, scene!!)

            val helper = UiHelper(UiHelper.ContextErrorPolicy.DONT_CHECK).apply {
                isOpaque = false
                renderCallback = object : UiHelper.RendererCallback {
                    override fun onNativeWindowChanged(surface: android.view.Surface) {
                        swapChain?.let { eng.destroySwapChain(it) }
                        swapChain = eng.createSwapChain(surface)
                        needsRender = true
                    }

                    override fun onDetachedFromSurface() {
                        swapChain?.let {
                            eng.destroySwapChain(it)
                            eng.flushAndWait()
                        }
                        swapChain = null
                    }

                    override fun onResized(width: Int, height: Int) {
                        val safeW = width.coerceAtLeast(1)
                        val safeH = height.coerceAtLeast(1)
                        view?.viewport = Viewport(0, 0, safeW, safeH)
                        val aspect = safeW.toDouble() / safeH.toDouble()
                        camera?.setProjection(38.0, aspect, 0.1, 30.0, Camera.Fov.VERTICAL)
                        needsRender = true
                    }
                }
                attachTo(textureView)
            }
            uiHelper = helper

            choreographer.postFrameCallback(frameCallback)
            true
        }.getOrElse {
            destroy()
            false
        }
    }

    private fun setupStudioLighting(eng: Engine, targetScene: Scene) {
        // 3-band spherical harmonics irradiance for balanced automotive showroom studio lighting
        val shCoefficients = floatArrayOf(
            0.95f, 0.96f, 0.98f,
            0.34f, 0.35f, 0.37f,
            0.12f, 0.12f, 0.14f,
            0.08f, 0.08f, 0.09f,
            0.06f, 0.06f, 0.07f,
            0.04f, 0.04f, 0.05f,
            -0.05f, -0.05f, -0.05f,
            0.02f, 0.02f, 0.03f,
            0.07f, 0.07f, 0.08f
        )
        indirectLight = IndirectLight.Builder()
            .irradiance(3, shCoefficients)
            .intensity(34_000f)
            .build(eng)
        targetScene.indirectLight = indirectLight

        keyLightEntity = EntityManager.get().create()
        LightManager.Builder(LightManager.Type.DIRECTIONAL)
            .color(1.0f, 0.98f, 0.95f)
            .intensity(105_000f)
            .direction(-0.42f, -0.82f, -0.38f)
            .castShadows(false)
            .build(eng, keyLightEntity)
        targetScene.addEntity(keyLightEntity)

        fillLightEntity = EntityManager.get().create()
        LightManager.Builder(LightManager.Type.DIRECTIONAL)
            .color(0.86f, 0.92f, 1.0f)
            .intensity(46_000f)
            .direction(0.65f, -0.35f, 0.55f)
            .castShadows(false)
            .build(eng, fillLightEntity)
        targetScene.addEntity(fillLightEntity)

        rimLightEntity = EntityManager.get().create()
        LightManager.Builder(LightManager.Type.DIRECTIONAL)
            .color(1.0f, 0.96f, 0.90f)
            .intensity(54_000f)
            .direction(0.15f, -0.45f, 0.88f)
            .castShadows(false)
            .build(eng, rimLightEntity)
        targetScene.addEntity(rimLightEntity)
    }

    private fun setupAssetLoaders(eng: Engine) {
        val provider = UbershaderProvider(eng)
        materialProvider = provider
        assetLoader = AssetLoader(eng, provider, EntityManager.get())
        resourceLoader = ResourceLoader(eng, true)
    }

    private fun loadCretaGlb(eng: Engine, targetScene: Scene) {
        val bytes = context.assets.open(CRETA_MODEL_ASSET_PATH).use { it.readBytes() }
        val directBuffer = ByteBuffer.allocateDirect(bytes.size).apply {
            put(bytes)
            rewind()
        }
        val loadedAsset = assetLoader?.createAsset(directBuffer) ?: return
        asset = loadedAsset
        resourceLoader?.loadResources(loadedAsset)
        loadedAsset.releaseSourceData()

        // Normalize into a centered showroom unit frame (preserves exact SUV aspect ratio)
        val tm = eng.transformManager
        val rootInstance = tm.getInstance(loadedAsset.root)
        val box = loadedAsset.boundingBox
        val halfExtent = box.halfExtent
        val center = box.center
        val maxSpan = maxOf(halfExtent[0], halfExtent[1], halfExtent[2]).coerceAtLeast(0.01f)
        val scale = 0.62f / maxSpan

        val tx = -center[0] * scale
        val ty = -center[1] * scale
        val tz = -center[2] * scale
        // Column-major 4x4 transform matrix
        val matrix = floatArrayOf(
            scale, 0f, 0f, 0f,
            0f, scale, 0f, 0f,
            0f, 0f, scale, 0f,
            tx, ty, tz, 1f
        )
        tm.setTransform(rootInstance, matrix)

        targetScene.addEntities(loadedAsset.entities)
        applyPaintColor(pendingPaint)
        needsRender = true
    }

    fun applyPaintColor(paint: VehiclePaintOption) {
        pendingPaint = paint
        val loadedAsset = asset ?: return
        loadedAsset.instance.materialInstances.forEach { mi ->
            if (mi.name.startsWith("CarPaint", ignoreCase = true)) {
                runCatching {
                    mi.setParameter(
                        "baseColorFactor",
                        paint.linearR,
                        paint.linearG,
                        paint.linearB,
                        1.0f
                    )
                    mi.setParameter("metallicFactor", paint.metallic)
                    mi.setParameter("roughnessFactor", paint.roughness)
                }
            }
        }
        needsRender = true
    }

    fun updateCamera(azimuthDeg: Float, pitchDeg: Float, zoomFactor: Float) {
        val normalizedAz = Vehicle3DCameraMath.normalizeAzimuthDeg(azimuthDeg)
        val clampedPitch = Vehicle3DCameraMath.clampPitchDeg(pitchDeg)
        val clampedZoom = Vehicle3DCameraMath.clampZoom(zoomFactor)
        if (abs(normalizedAz - currentAzimuthDeg) > 0.01f ||
            abs(clampedPitch - currentPitchDeg) > 0.01f ||
            abs(clampedZoom - currentZoom) > 0.001f
        ) {
            currentAzimuthDeg = normalizedAz
            currentPitchDeg = clampedPitch
            currentZoom = clampedZoom
            needsRender = true
        }
    }

    fun setResumed(resumed: Boolean) {
        if (isResumed == resumed || isDestroyed) return
        isResumed = resumed
        if (resumed) {
            needsRender = true
            choreographer.postFrameCallback(frameCallback)
        } else {
            choreographer.removeFrameCallback(frameCallback)
        }
    }

    private fun renderFrame(frameTimeNanos: Long) {
        val activeSwapChain = swapChain ?: return
        val activeRenderer = renderer ?: return
        val activeView = view ?: return
        val activeCamera = camera ?: return

        val (eyeX, eyeY, eyeZ) = Vehicle3DCameraMath.computeEyePosition(
            azimuthDeg = currentAzimuthDeg,
            pitchDeg = currentPitchDeg,
            zoomFactor = currentZoom
        )
        activeCamera.lookAt(
            eyeX, eyeY, eyeZ,
            0.0, Vehicle3DCameraMath.TARGET_CENTER_Y.toDouble(), 0.0,
            0.0, 1.0, 0.0
        )

        if (activeRenderer.beginFrame(activeSwapChain, frameTimeNanos)) {
            activeRenderer.render(activeView)
            activeRenderer.endFrame()
            needsRender = false
        }
    }

    fun destroy() {
        if (isDestroyed) return
        isDestroyed = true
        isResumed = false
        choreographer.removeFrameCallback(frameCallback)
        runCatching { uiHelper?.detach() }
        uiHelper = null

        val eng = engine ?: return
        runCatching {
            asset?.let { loaded ->
                scene?.removeEntities(loaded.entities)
                assetLoader?.destroyAsset(loaded)
            }
            asset = null
            resourceLoader?.destroy()
            resourceLoader = null
            assetLoader?.destroy()
            assetLoader = null
            materialProvider?.destroyMaterials()
            materialProvider = null

            indirectLight?.let { eng.destroyIndirectLight(it) }
            indirectLight = null

            listOf(keyLightEntity, fillLightEntity, rimLightEntity).forEach { light ->
                if (light != 0) {
                    scene?.removeEntity(light)
                    eng.destroyEntity(light)
                    EntityManager.get().destroy(light)
                }
            }
            swapChain?.let { eng.destroySwapChain(it) }
            swapChain = null
            view?.let { eng.destroyView(it) }
            view = null
            scene?.let { eng.destroyScene(it) }
            scene = null
            renderer?.let { eng.destroyRenderer(it) }
            renderer = null
            if (cameraEntity != 0) {
                eng.destroyCameraComponent(cameraEntity)
                EntityManager.get().destroy(cameraEntity)
            }
            eng.destroy()
        }
        engine = null
    }
}

@Composable
fun InteractiveVehicle3DStage(
    vehicleTitle: String,
    vehicleSubtitle: String,
    selectedPaint: VehiclePaintOption,
    onSelectPaint: (VehiclePaintOption) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val playUiClick = LocalUiSoundFeedback.current
    val scope = rememberCoroutineScope()

    var activePreset by remember { mutableStateOf(VehicleCameraPreset.SHOWROOM_360) }
    var isAutoRotating by remember { mutableStateOf(FilamentRuntimeSupport.isSupported) }
    var azimuthDeg by remember { mutableFloatStateOf(VehicleCameraPreset.SHOWROOM_360.azimuthDeg) }
    var pitchDeg by remember { mutableFloatStateOf(VehicleCameraPreset.SHOWROOM_360.pitchDeg) }
    var zoomFactor by remember { mutableFloatStateOf(VehicleCameraPreset.SHOWROOM_360.zoomFactor) }

    val azimuthAnim = remember { Animatable(VehicleCameraPreset.SHOWROOM_360.azimuthDeg) }
    val pitchAnim = remember { Animatable(VehicleCameraPreset.SHOWROOM_360.pitchDeg) }
    val zoomAnim = remember { Animatable(VehicleCameraPreset.SHOWROOM_360.zoomFactor) }

    var filamentController by remember { mutableStateOf<CretaFilamentController?>(null) }
    val isFilamentAvailable = remember { FilamentRuntimeSupport.isSupported }

    // Smooth continuous 360-degree showroom spin when enabled
    LaunchedEffect(isAutoRotating) {
        if (isAutoRotating) {
            var lastTimeNanos = 0L
            while (isAutoRotating) {
                androidx.compose.runtime.withFrameNanos { frameNanos ->
                    if (lastTimeNanos != 0L) {
                        val dtSec = ((frameNanos - lastTimeNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)
                        azimuthDeg = Vehicle3DCameraMath.normalizeAzimuthDeg(azimuthDeg + 18f * dtSec)
                    }
                    lastTimeNanos = frameNanos
                }
            }
        }
    }

    LaunchedEffect(azimuthDeg, pitchDeg, zoomFactor) {
        filamentController?.updateCamera(azimuthDeg, pitchDeg, zoomFactor)
    }

    LaunchedEffect(selectedPaint) {
        filamentController?.applyPaintColor(selectedPaint)
    }

    DisposableEffect(lifecycleOwner, filamentController) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> filamentController?.setResumed(true)
                Lifecycle.Event.ON_PAUSE -> filamentController?.setResumed(false)
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    fun animateToPreset(preset: VehicleCameraPreset, enableSpin: Boolean = false) {
        activePreset = preset
        isAutoRotating = enableSpin
        scope.launch {
            val startAz = azimuthDeg
            val delta = Vehicle3DCameraMath.shortestAngleDeltaDeg(startAz, preset.azimuthDeg)
            val targetAz = startAz + delta
            azimuthAnim.snapTo(startAz)
            pitchAnim.snapTo(pitchDeg)
            zoomAnim.snapTo(zoomFactor)

            launch {
                azimuthAnim.animateTo(
                    targetValue = targetAz,
                    animationSpec = tween(durationMillis = 420, easing = FastOutSlowInEasing)
                ) {
                    azimuthDeg = Vehicle3DCameraMath.normalizeAzimuthDeg(value)
                }
            }
            launch {
                pitchAnim.animateTo(
                    targetValue = preset.pitchDeg,
                    animationSpec = tween(durationMillis = 420, easing = FastOutSlowInEasing)
                ) {
                    pitchDeg = value
                }
            }
            launch {
                zoomAnim.animateTo(
                    targetValue = preset.zoomFactor,
                    animationSpec = tween(durationMillis = 420, easing = FastOutSlowInEasing)
                ) {
                    zoomFactor = value
                }
            }
        }
    }

    fun adjustZoom(delta: Float) {
        val target = Vehicle3DCameraMath.clampZoom(zoomFactor + delta)
        zoomFactor = target
    }

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .background(
                Brush.verticalGradient(
                    listOf(palette.panelTop, palette.panelBottom)
                ),
                RoundedCornerShape(20.dp)
            )
            .border(BorderStroke(1.dp, palette.borderSubtle), RoundedCornerShape(20.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Central 3D Creta Showroom Canvas
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            palette.accentContainer.copy(alpha = 0.55f),
                            palette.panelBottom.copy(alpha = 0.96f)
                        )
                    )
                )
                .border(BorderStroke(1.dp, palette.borderSubtle), RoundedCornerShape(16.dp))
                .pointerInput(Unit) {
                    detectTransformGestures { _, pan, zoom, _ ->
                        if (isAutoRotating) isAutoRotating = false
                        azimuthDeg = Vehicle3DCameraMath.normalizeAzimuthDeg(azimuthDeg - pan.x * 0.35f)
                        pitchDeg = Vehicle3DCameraMath.clampPitchDeg(pitchDeg + pan.y * 0.22f)
                        if (abs(zoom - 1f) > 0.002f) {
                            zoomFactor = Vehicle3DCameraMath.clampZoom(zoomFactor * zoom)
                        }
                    }
                }
                .testTag("vehicle_care_3d_viewport")
        ) {
            // Subtle showroom turntable pedestal rings behind the 3D car
            Canvas(modifier = Modifier.fillMaxSize()) {
                val cx = size.width * 0.5f
                val cy = size.height * 0.66f
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            selectedPaint.swatchColor.copy(alpha = 0.14f),
                            Color.Transparent
                        ),
                        center = Offset(cx, cy),
                        radius = size.minDimension * 0.55f
                    ),
                    radius = size.minDimension * 0.55f,
                    center = Offset(cx, cy)
                )
                drawOval(
                    color = palette.accent.copy(alpha = 0.26f),
                    topLeft = Offset(cx - size.width * 0.32f, cy - size.height * 0.10f),
                    size = androidx.compose.ui.geometry.Size(size.width * 0.64f, size.height * 0.20f),
                    style = Stroke(width = 1.5.dp.toPx())
                )
            }

            if (isFilamentAvailable) {
                DisposableEffect(context) {
                    onDispose {
                        filamentController?.destroy()
                        filamentController = null
                    }
                }
                AndroidView(
                    factory = { viewCtx ->
                        TextureView(viewCtx).apply {
                            isOpaque = false
                            val controller = CretaFilamentController(viewCtx, this)
                            if (controller.initialize()) {
                                controller.applyPaintColor(selectedPaint)
                                controller.updateCamera(azimuthDeg, pitchDeg, zoomFactor)
                                filamentController = controller
                            }
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                // Headless JVM test environment representation of the 3D GLB viewport
                Column(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = AutoDeckKiaVehicleMediaGlyphs.car(),
                        contentDescription = stringResource(R.string.cd_vehicle_3d_model),
                        tint = selectedPaint.swatchColor,
                        modifier = Modifier.size(56.dp)
                    )
                    Text(
                        text = "$vehicleTitle • 3D GLB",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = palette.textPrimary
                    )
                    Text(
                        text = "Azimuth ${azimuthDeg.toInt()}° • Zoom ${"%.1f".format(zoomFactor)}x",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textSecondary,
                        modifier = Modifier.testTag("vehicle_3d_telemetry_label")
                    )
                }
            }

            // Top-left Vehicle Title + Colour Badge Overlay
            Column(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(12.dp)
            ) {
                Text(
                    text = vehicleTitle,
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.testTag("vehicle_3d_title")
                )
                Text(
                    text = "$vehicleSubtitle • ${selectedPaint.displayName}",
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.testTag("vehicle_3d_paint_label")
                )
            }

            // Top-right Zoom In / Zoom Out / Reset Cluster
            Row(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(10.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(palette.panelTop.copy(alpha = 0.86f))
                    .border(BorderStroke(1.dp, palette.borderSubtle), RoundedCornerShape(12.dp)),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = {
                        playUiClick()
                        adjustZoom(-0.22f)
                    },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("vehicle_3d_zoom_out")
                ) {
                    Icon(
                        imageVector = AutoDeckKiaNavGlyphs.minus(),
                        contentDescription = stringResource(R.string.cd_vehicle_zoom_out),
                        tint = palette.iconPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Text(
                    text = "${(zoomFactor * 100f).roundToInt()}%",
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = FontWeight.SemiBold,
                        fontFeatureSettings = "tnum"
                    ),
                    color = palette.textPrimary,
                    modifier = Modifier.testTag("vehicle_3d_zoom_readout")
                )
                IconButton(
                    onClick = {
                        playUiClick()
                        adjustZoom(0.22f)
                    },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("vehicle_3d_zoom_in")
                ) {
                    Icon(
                        imageVector = AutoDeckKiaNavGlyphs.add(),
                        contentDescription = stringResource(R.string.cd_vehicle_zoom_in),
                        tint = palette.iconPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                }
                IconButton(
                    onClick = {
                        playUiClick()
                        animateToPreset(VehicleCameraPreset.SHOWROOM_360, enableSpin = true)
                    },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("vehicle_3d_reset_camera")
                ) {
                    Icon(
                        imageVector = AutoDeckKiaNavGlyphs.refresh(),
                        contentDescription = stringResource(R.string.cd_vehicle_reset_view),
                        tint = palette.accent,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            // Bottom-left touch hint badge
            Row(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(10.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(palette.panelTop.copy(alpha = 0.78f))
                    .border(BorderStroke(1.dp, palette.borderSubtle), RoundedCornerShape(8.dp))
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Icon(
                    imageVector = AutoDeckKiaNavGlyphs.compass(),
                    contentDescription = null,
                    tint = palette.accent,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = stringResource(R.string.vehicle_care_3d_gesture_hint),
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textSecondary
                )
            }
        }

        // Camera View Presets Row: 360°, Front, Rear, Left, Right
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            CameraPresetButton(
                label = stringResource(R.string.vehicle_care_view_360),
                isSelected = isAutoRotating,
                icon = if (isAutoRotating) AutoDeckKiaVehicleMediaGlyphs.pause() else AutoDeckKiaNavGlyphs.refresh(),
                onClick = {
                    playUiClick()
                    if (isAutoRotating) {
                        isAutoRotating = false
                    } else {
                        animateToPreset(VehicleCameraPreset.SHOWROOM_360, enableSpin = true)
                    }
                },
                testTag = "vehicle_3d_preset_360",
                modifier = Modifier.weight(1f)
            )
            CameraPresetButton(
                label = stringResource(R.string.vehicle_care_view_front),
                isSelected = !isAutoRotating && activePreset == VehicleCameraPreset.FRONT,
                onClick = {
                    playUiClick()
                    animateToPreset(VehicleCameraPreset.FRONT, enableSpin = false)
                },
                testTag = "vehicle_3d_preset_front",
                modifier = Modifier.weight(1f)
            )
            CameraPresetButton(
                label = stringResource(R.string.vehicle_care_view_rear),
                isSelected = !isAutoRotating && activePreset == VehicleCameraPreset.REAR,
                onClick = {
                    playUiClick()
                    animateToPreset(VehicleCameraPreset.REAR, enableSpin = false)
                },
                testTag = "vehicle_3d_preset_rear",
                modifier = Modifier.weight(1f)
            )
            CameraPresetButton(
                label = stringResource(R.string.vehicle_care_view_left),
                isSelected = !isAutoRotating && activePreset == VehicleCameraPreset.LEFT,
                onClick = {
                    playUiClick()
                    animateToPreset(VehicleCameraPreset.LEFT, enableSpin = false)
                },
                testTag = "vehicle_3d_preset_left",
                modifier = Modifier.weight(1f)
            )
            CameraPresetButton(
                label = stringResource(R.string.vehicle_care_view_right),
                isSelected = !isAutoRotating && activePreset == VehicleCameraPreset.RIGHT,
                onClick = {
                    playUiClick()
                    animateToPreset(VehicleCameraPreset.RIGHT, enableSpin = false)
                },
                testTag = "vehicle_3d_preset_right",
                modifier = Modifier.weight(1f)
            )
        }

        // Paint Colour Customization Strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(palette.panelElevated.copy(alpha = 0.52f))
                .border(BorderStroke(1.dp, palette.borderSubtle), RoundedCornerShape(12.dp))
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = AutoDeckKiaNavGlyphs.palette(),
                    contentDescription = null,
                    tint = palette.accent,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = stringResource(R.string.vehicle_care_colour_label),
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = palette.textSecondary
                )
            }

            Row(
                modifier = Modifier
                    .weight(1f)
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(2.dp, Alignment.End),
                verticalAlignment = Alignment.CenterVertically
            ) {
                VehiclePaintCatalog.ALL_OPTIONS.forEach { paint ->
                    val isSelected = paint.id == selectedPaint.id
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(CircleShape)
                            .clickable {
                                playUiClick()
                                onSelectPaint(paint)
                            }
                            .semantics { contentDescription = paint.displayName }
                            .testTag("vehicle_paint_swatch_${paint.id}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(if (isSelected) 30.dp else 24.dp)
                                .clip(CircleShape)
                                .background(paint.swatchColor, CircleShape)
                                .border(
                                    BorderStroke(
                                        if (isSelected) 2.5.dp else 1.dp,
                                        if (isSelected) palette.accent else palette.borderSubtle
                                    ),
                                    CircleShape
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            if (isSelected) {
                                val checkTint = if (paint.id == "polar_white" || paint.id == "warm_beige" || paint.id == "typhoon_silver") {
                                    Color.Black
                                } else {
                                    Color.White
                                }
                                Icon(
                                    imageVector = AutoDeckKiaNavGlyphs.check(),
                                    contentDescription = null,
                                    tint = checkTint,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CameraPresetButton(
    label: String,
    isSelected: Boolean,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier,
    icon: androidx.compose.ui.graphics.vector.ImageVector? = null
) {
    val palette = LocalAutoDeckTheme.current
    OutlinedButton(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(
            width = if (isSelected) 1.5.dp else 1.dp,
            color = if (isSelected) palette.accent else palette.borderSubtle
        ),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = if (isSelected) palette.accentContainer.copy(alpha = 0.85f) else palette.panelElevated.copy(alpha = 0.55f),
            contentColor = if (isSelected) palette.textPrimary else palette.textSecondary
        ),
        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp),
        modifier = modifier
            .minimumInteractiveComponentSize()
            .height(48.dp)
            .testTag(testTag)
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (isSelected) palette.accent else palette.textSecondary,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
