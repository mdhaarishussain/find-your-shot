package com.mdhaarishussain.findyourshot

import android.content.Context
import android.hardware.camera2.CameraCharacteristics
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Rational
import android.util.Size
import android.view.Surface
import androidx.annotation.OptIn
import androidx.camera.camera2.interop.Camera2CameraInfo
import androidx.camera.camera2.interop.ExperimentalCamera2Interop
import androidx.camera.core.AspectRatio
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.FocusMeteringAction
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.core.UseCaseGroup
import androidx.camera.core.ViewPort
import androidx.camera.core.resolutionselector.AspectRatioStrategy
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import kotlinx.coroutines.suspendCancellableCoroutine
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.math.abs
import kotlin.math.atan
import kotlin.math.roundToInt

/** The running back camera: preview, small pictures for following the scene, and full-size photos, all showing the same view. */
class Rig private constructor(private val camera: Camera, val capture: ImageCapture, private val eyes: ExecutorService, private val provider: ProcessCameraProvider, private val preview: PreviewView, private val about: String, val view: Double) {
    private val main = Handler(Looper.getMainLooper())
    val startedAt = SystemClock.elapsedRealtime()
    val least = camera.cameraInfo.zoomState.value?.minZoomRatio ?: 1f
    val most = (camera.cameraInfo.zoomState.value?.maxZoomRatio ?: 1f).coerceAtMost(8f)
    /** The zoom last asked for. */
    @Volatile var zoom = (camera.cameraInfo.zoomState.value?.zoomRatio ?: 1f); private set

    /** When the zoom last changed by more than a hair. The picture follows a moment later. */
    @Volatile var zoomedAt = 0L; private set

    fun zoomTo(z: Float) {
        val to = z.coerceIn(least, most.coerceAtLeast(least))
        if (abs(to / zoom - 1) > .02f) zoomedAt = SystemClock.elapsedRealtime()
        zoom = to
        main.post { runCatching { camera.cameraControl.setZoomRatio(zoom) } }
    }

    private val bright = camera.cameraInfo.exposureState; private val step = if (bright.isExposureCompensationSupported) bright.exposureCompensationStep.toFloat() else 0f
    /** How far the camera can be told to go darker and brighter than it thinks right, in stops, and no further than is of use. Both 0 when it can't. */
    val darkest = (bright.exposureCompensationRange.lower * step).coerceIn(-2f, 0f); val brightest = (bright.exposureCompensationRange.upper * step).coerceIn(0f, 2f)
    private var asked = 0
    /** How much darker or brighter it was last told to be, in stops. */
    var stops = 0f; private set
    fun lightTo(s: Float) { if (step <= 0) return; stops = s.coerceIn(darkest, brightest); val i = (stops / step).roundToInt(); if (i != asked) { asked = i; light() } }
    private fun light() { runCatching { camera.cameraControl.setExposureCompensationIndex(asked) } }

    /** Asks for the zoom and the brightness once more, because the camera forgets both while the app is hidden. */
    fun again() { zoomTo(zoom); if (asked != 0) main.post { light() } }

    fun focus(x: Float, y: Float) { runCatching { camera.cameraControl.startFocusAndMetering(FocusMeteringAction.Builder(preview.meteringPointFactory.createPoint(x, y)).build()) } }

    fun describe() = "Camera: $about, zoom $least to $most, sees ${view.toInt()} degrees"

    fun stop() { runCatching { provider.unbindAll() }; eyes.shutdown() }

    companion object {
        @OptIn(ExperimentalCamera2Interop::class)
        suspend fun start(context: Context, owner: LifecycleOwner, view: PreviewView, onFrame: (ImageProxy) -> Unit): Rig {
            val provider = suspendCancellableCoroutine<ProcessCameraProvider> { c ->
                val f = ProcessCameraProvider.getInstance(context)
                f.addListener({ try { c.resume(f.get()) } catch (e: Exception) { c.resumeWithException(e.cause ?: e) } }, ContextCompat.getMainExecutor(context))
            }
            val shape = AspectRatioStrategy(AspectRatio.RATIO_4_3, AspectRatioStrategy.FALLBACK_RULE_AUTO)
            val preview = Preview.Builder().setResolutionSelector(ResolutionSelector.Builder().setAspectRatioStrategy(shape).build()).setTargetRotation(Surface.ROTATION_0).build()
            val capture = ImageCapture.Builder().setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY).setResolutionSelector(ResolutionSelector.Builder().setAspectRatioStrategy(shape).build()).setTargetRotation(Surface.ROTATION_0).build()
            val analysis = ImageAnalysis.Builder().setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST).setTargetRotation(Surface.ROTATION_0)
                .setResolutionSelector(ResolutionSelector.Builder().setAspectRatioStrategy(shape).setResolutionStrategy(ResolutionStrategy(Size(1280, 960), ResolutionStrategy.FALLBACK_RULE_CLOSEST_LOWER_THEN_HIGHER)).build()).build()
            val eyes = Executors.newSingleThreadExecutor()
            analysis.setAnalyzer(eyes) { image -> image.use { i -> runCatching { onFrame(i) }.onFailure { android.util.Log.e(ShotModel.TAG, "frame", it) } } }
            preview.setSurfaceProvider(view.surfaceProvider)
            val group = UseCaseGroup.Builder().setViewPort(ViewPort.Builder(Rational(3, 4), Surface.ROTATION_0).build()).addUseCase(preview).addUseCase(capture).addUseCase(analysis).build()
            provider.unbindAll()
            val camera = provider.bindToLifecycle(owner, CameraSelector.DEFAULT_BACK_CAMERA, group)
            val c = Camera2CameraInfo.from(camera.cameraInfo); var sees = 67.0; var level = -1
            runCatching {
                level = c.getCameraCharacteristic(CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL) ?: -1
                val size = c.getCameraCharacteristic(CameraCharacteristics.SENSOR_INFO_PHYSICAL_SIZE); val focal = c.getCameraCharacteristic(CameraCharacteristics.LENS_INFO_AVAILABLE_FOCAL_LENGTHS)?.firstOrNull()
                if (size != null && focal != null && focal > 0) Math.toDegrees(2 * atan(maxOf(size.width, size.height) / 2.0 / focal)).let { if (it in 45.0..100.0) sees = it }
            }
            val name = when (level) { 0 -> "limited"; 1 -> "full"; 2 -> "legacy"; 3 -> "level 3"; 4 -> "external"; else -> "unknown" }
            return Rig(camera, capture, eyes, provider, view, "$name, photo ${capture.resolutionInfo?.resolution}, following ${analysis.resolutionInfo?.resolution}", sees)
        }
    }
}
