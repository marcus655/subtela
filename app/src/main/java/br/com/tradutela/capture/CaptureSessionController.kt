package br.com.tradutela.capture

import android.graphics.Bitmap
import android.graphics.Rect
import br.com.tradutela.model.ScreenCaptureConsent
import kotlinx.coroutines.flow.SharedFlow

data class CapturedFrame(
    val bitmap: Bitmap,
    val selectionRect: Rect?,
    val timestampMs: Long,
)

interface CaptureSessionController {
    val frames: SharedFlow<CapturedFrame>
    suspend fun start(consent: ScreenCaptureConsent, refreshIntervalMs: Long)
    suspend fun updateSelection(rect: Rect?)
    suspend fun updateInterval(refreshIntervalMs: Long)
    suspend fun requestSingleCapture()
    suspend fun setContinuous(enabled: Boolean)
    suspend fun stop()
}
