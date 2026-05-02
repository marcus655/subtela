package br.com.tradutela.capture

import android.content.Context
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.graphics.Rect
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.Image
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.DisplayMetrics
import android.util.Log
import android.view.WindowManager
import androidx.core.content.getSystemService
import br.com.tradutela.model.ScreenCaptureConsent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

class MediaProjectionCaptureSessionController(
    private val context: Context,
    private val onProjectionStopped: () -> Unit = {},
) : CaptureSessionController {
    private val appContext = context.applicationContext
    private val mediaProjectionManager = appContext.getSystemService<MediaProjectionManager>()
        ?: error("MediaProjectionManager indisponivel")
    private val windowManager = appContext.getSystemService<WindowManager>()
        ?: error("WindowManager indisponivel")
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val sessionMutex = Mutex()

    private val mutableFrames = MutableSharedFlow<CapturedFrame>(
        replay = 0,
        extraBufferCapacity = 1,
    )
    override val frames: SharedFlow<CapturedFrame> = mutableFrames.asSharedFlow()

    private var mediaProjection: MediaProjection? = null
    private var projectionCallback: MediaProjection.Callback? = null
    private val mainHandler = Handler(Looper.getMainLooper())
    private var imageReader: ImageReader? = null
    private var virtualDisplay: VirtualDisplay? = null
    private var pollingJob: Job? = null

    private var refreshIntervalMs: Long = 1_500L
    private var selectionRect: Rect? = null
    private var continuous = false
    private var pendingCaptureRequests = 0

    override suspend fun start(consent: ScreenCaptureConsent, refreshIntervalMs: Long) {
        sessionMutex.withLock {
            stopLocked()
            this.refreshIntervalMs = refreshIntervalMs
            val metrics = currentMetrics()
            imageReader = ImageReader.newInstance(
                metrics.widthPixels,
                metrics.heightPixels,
                PixelFormat.RGBA_8888,
                2,
            )
            Log.i(TAG, "getMediaProjection w=${metrics.widthPixels} h=${metrics.heightPixels} dpi=${metrics.densityDpi}")
            mediaProjection = mediaProjectionManager.getMediaProjection(consent.resultCode, consent.data)
                ?: error("getMediaProjection returned null")
            projectionCallback = object : MediaProjection.Callback() {
                override fun onStop() {
                    Log.w(TAG, "MediaProjection.Callback.onStop fired")
                    scope.launch { stopLockedSafe() }
                    onProjectionStopped()
                }
            }.also { cb ->
                mediaProjection?.registerCallback(cb, mainHandler)
                Log.i(TAG, "registerCallback OK")
            }
            virtualDisplay = mediaProjection?.createVirtualDisplay(
                "TraduTelaCapture",
                metrics.widthPixels,
                metrics.heightPixels,
                metrics.densityDpi,
                DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
                imageReader?.surface,
                null,
                null,
            ) ?: error("createVirtualDisplay returned null")
            Log.i(TAG, "VirtualDisplay created")
            startPollingLoop()
        }
    }

    private suspend fun stopLockedSafe() {
        sessionMutex.withLock { stopLocked() }
    }

    override suspend fun updateSelection(rect: Rect?) {
        selectionRect = rect?.let { Rect(it) }
    }

    override suspend fun updateInterval(refreshIntervalMs: Long) {
        this.refreshIntervalMs = refreshIntervalMs
    }

    override suspend fun requestSingleCapture() {
        pendingCaptureRequests += 1
    }

    override suspend fun setContinuous(enabled: Boolean) {
        continuous = enabled
    }

    override suspend fun stop() {
        sessionMutex.withLock {
            stopLocked()
        }
    }

    private fun startPollingLoop() {
        pollingJob?.cancel()
        pollingJob = scope.launch {
            var lastCaptureAt = 0L
            while (isActive) {
                val now = System.currentTimeMillis()
                val shouldCapture = pendingCaptureRequests > 0 ||
                    (continuous && now - lastCaptureAt >= refreshIntervalMs)
                if (!shouldCapture) {
                    delay(120)
                    continue
                }
                val bitmap = runCatching { acquireLatestBitmap() }
                    .onFailure { Log.e(TAG, "acquireLatestBitmap failed", it) }
                    .getOrNull()
                if (bitmap != null) {
                    mutableFrames.tryEmit(
                        CapturedFrame(
                            bitmap = bitmap,
                            selectionRect = selectionRect?.let(::Rect),
                            timestampMs = now,
                        ),
                    )
                    lastCaptureAt = now
                    if (pendingCaptureRequests > 0) {
                        pendingCaptureRequests = (pendingCaptureRequests - 1).coerceAtLeast(0)
                    }
                } else {
                    delay(120)
                }
            }
        }
    }

    private suspend fun acquireLatestBitmap(): Bitmap? = withContext(Dispatchers.Default) {
        val image = imageReader?.acquireLatestImage() ?: return@withContext null
        try {
            image.useBitmap()
        } catch (error: Throwable) {
            Log.e(TAG, "useBitmap threw, closing image", error)
            runCatching { image.close() }
            null
        }
    }

    private fun currentMetrics(): DisplayMetrics {
        return DisplayMetrics().also { metrics ->
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                val bounds = windowManager.currentWindowMetrics.bounds
                metrics.widthPixels = bounds.width()
                metrics.heightPixels = bounds.height()
                metrics.densityDpi = appContext.resources.displayMetrics.densityDpi
            } else {
                @Suppress("DEPRECATION")
                windowManager.defaultDisplay.getRealMetrics(metrics)
            }
        }
    }

    private fun Image.useBitmap(): Bitmap {
        // IMPORTANTE: capturar width/height ANTES de close().
        // Acessar Image.width/height depois de close() lanca IllegalStateException
        // e crasha o processo (FATAL EXCEPTION em coroutine worker).
        val w = width
        val h = height
        val plane = planes.first()
        val buffer = plane.buffer
        val pixelStride = plane.pixelStride
        val rowStride = plane.rowStride
        val rowPadding = rowStride - pixelStride * w
        val paddedBitmap = Bitmap.createBitmap(
            w + rowPadding / pixelStride,
            h,
            Bitmap.Config.ARGB_8888,
        )
        paddedBitmap.copyPixelsFromBuffer(buffer)
        close()
        return Bitmap.createBitmap(paddedBitmap, 0, 0, w, h).also {
            if (it !== paddedBitmap) paddedBitmap.recycle()
        }
    }

    private suspend fun stopLocked() {
        Log.i(TAG, "stopLocked")
        pollingJob?.cancel()
        pollingJob = null
        virtualDisplay?.release()
        virtualDisplay = null
        imageReader?.close()
        imageReader = null
        projectionCallback?.let { runCatching { mediaProjection?.unregisterCallback(it) } }
        projectionCallback = null
        runCatching { mediaProjection?.stop() }
        mediaProjection = null
        continuous = false
        pendingCaptureRequests = 0
        selectionRect = null
    }

    private companion object {
        private const val TAG = "TraduTelaCapture"
    }
}
