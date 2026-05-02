package br.com.tradutela.overlay

import android.graphics.Rect
import br.com.tradutela.model.TranslatedBlock

data class OverlayState(
    val translatedBlocks: List<TranslatedBlock> = emptyList(),
    val selectionRect: Rect? = null,
    val statusMessage: String = "Toque na bolha para traduzir.",
    val continuousEnabled: Boolean = false,
    val isLoading: Boolean = false,
    /** false quando o sistema parou a captura e precisamos pedir consent de novo. */
    val captureAlive: Boolean = true,
)

enum class OverlayAction {
    CaptureFullScreen,
    CaptureSelection,
    TapToTranslate,
    ToggleContinuous,
    StopService,
    RequestConsent,
}
