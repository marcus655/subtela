package br.com.tradutela.overlay

import android.graphics.Rect
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(
    manifest = Config.NONE,
    sdk = [34],
    application = android.app.Application::class,
)
class SelectionOverlayViewRectTest {
    private val W = SelectionOverlayView.TAP_REGION_WIDTH
    private val H = SelectionOverlayView.TAP_REGION_HEIGHT

    @Test
    fun centerOfScreenProducesCenteredRect() {
        // viewport 1080x2340, tap exatamente no meio.
        val rect = SelectionOverlayView.rectAroundTap(540f, 1170f, 1080, 2340)
        // Espera retangulo W x H centrado no toque.
        assertEquals(540 - W / 2, rect.left)
        assertEquals(1170 - H / 2, rect.top)
        assertEquals(W, rect.width())
        assertEquals(H, rect.height())
    }

    @Test
    fun tapNearTopLeftSlidesIntoView() {
        // Tap perto do canto superior esquerdo nao pode produzir rect com left/top negativo.
        val rect = SelectionOverlayView.rectAroundTap(10f, 10f, 1080, 2340)
        assertEquals(0, rect.left)
        assertEquals(0, rect.top)
        assertEquals(W, rect.width())
        assertEquals(H, rect.height())
    }

    @Test
    fun tapNearBottomRightSlidesIntoView() {
        val rect = SelectionOverlayView.rectAroundTap(1075f, 2335f, 1080, 2340)
        // bottom = viewHeight, right = viewWidth.
        assertEquals(1080, rect.right)
        assertEquals(2340, rect.bottom)
        // E o tamanho continua W x H.
        assertEquals(W, rect.width())
        assertEquals(H, rect.height())
    }

    @Test
    fun viewSmallerThanRegionClampsToView() {
        // Viewport menor que a regiao TAP — rect cobre toda a viewport.
        val tinyW = 200
        val tinyH = 200
        val rect = SelectionOverlayView.rectAroundTap(100f, 100f, tinyW, tinyH)
        assertEquals(0, rect.left)
        assertEquals(0, rect.top)
        assertEquals(tinyW, rect.right)
        assertEquals(tinyH, rect.bottom)
    }

    @Test
    fun resultIsAlwaysInsideView() {
        // Bateria de pontos aleatorios — rect sempre dentro do viewport.
        val viewW = 1080
        val viewH = 2340
        val taps = listOf(0f to 0f, 100f to 100f, 540f to 1170f, 800f to 2000f, 1080f to 2340f)
        for ((cx, cy) in taps) {
            val r: Rect = SelectionOverlayView.rectAroundTap(cx, cy, viewW, viewH)
            assert(r.left >= 0) { "left negative em ($cx,$cy): $r" }
            assert(r.top >= 0) { "top negative em ($cx,$cy): $r" }
            assert(r.right <= viewW) { "right > viewW em ($cx,$cy): $r" }
            assert(r.bottom <= viewH) { "bottom > viewH em ($cx,$cy): $r" }
        }
    }
}
