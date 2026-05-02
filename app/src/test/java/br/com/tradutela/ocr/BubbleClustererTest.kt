package br.com.tradutela.ocr

import android.graphics.Rect
import br.com.tradutela.model.RecognizedBlock
import br.com.tradutela.model.ScriptFamily
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Robolectric e necessario porque [Rect] e classe Android (nao puro Java).
 * sdk=34: Robolectric 4.13 ainda nao suporta SDK 35 (compileSdk do projeto).
 */
@RunWith(RobolectricTestRunner::class)
@Config(
    manifest = Config.NONE,
    sdk = [34],
    // Application padrao evita inicializar TraduTelaApp (que carrega ML Kit/Play Services).
    application = android.app.Application::class,
)
class BubbleClustererTest {
    private fun block(text: String, l: Int, t: Int, r: Int, b: Int) = RecognizedBlock(
        text = text,
        boundingBox = Rect(l, t, r, b),
        scriptFamily = ScriptFamily.Latin,
    )

    @Test
    fun emptyInputReturnsEmpty() {
        assertTrue(BubbleClusterer.cluster(emptyList()).isEmpty())
    }

    @Test
    fun singleBlockReturnedAsIs() {
        val b = block("hello", 0, 0, 100, 30)
        val out = BubbleClusterer.cluster(listOf(b))
        assertEquals(1, out.size)
        assertEquals("hello", out[0].text)
        assertEquals(Rect(0, 0, 100, 30), out[0].boundingBox)
    }

    @Test
    fun adjacentLinesOfSameBubbleMergeIntoOneFala() {
        // Tres linhas empilhadas verticalmente (gap 10 e 10), mesmo x.
        val l1 = block("YOU DIDN'T", 100, 100, 300, 130)
        val l2 = block("EVEN LOOK AT IT", 100, 140, 300, 170)
        val l3 = block("PROPERLY!", 100, 180, 300, 210)
        val out = BubbleClusterer.cluster(listOf(l1, l2, l3))
        assertEquals(1, out.size)
        assertEquals("YOU DIDN'T EVEN LOOK AT IT PROPERLY!", out[0].text)
        assertEquals(Rect(100, 100, 300, 210), out[0].boundingBox)
    }

    @Test
    fun farApartBlocksDontMerge() {
        // 370 px de gap vertical >> 40
        val l1 = block("Bubble A", 100, 100, 300, 130)
        val l2 = block("Bubble B", 100, 500, 300, 530)
        val out = BubbleClusterer.cluster(listOf(l1, l2))
        assertEquals(2, out.size)
    }

    @Test
    fun horizontallyDisjointBlocksDontMerge() {
        // Verticalmente alinhados, mas separados horizontalmente em mais que -50%.
        val l1 = block("Left", 0, 100, 100, 130)
        val l2 = block("Right", 800, 100, 1000, 130)
        val out = BubbleClusterer.cluster(listOf(l1, l2))
        assertEquals(2, out.size)
    }

    @Test
    fun customGapRespected() {
        // 70 px de gap entre os dois blocos.
        val l1 = block("a", 100, 100, 300, 130)
        val l2 = block("b", 100, 200, 300, 230)
        val below = BubbleClusterer.cluster(listOf(l1, l2), gap = 40)
        val above = BubbleClusterer.cluster(listOf(l1, l2), gap = 100)
        assertEquals(2, below.size)
        assertEquals(1, above.size)
    }

    @Test
    fun mergeOrderIsTopToBottomThenLeftToRight() {
        // Forneço fora de ordem; o algoritmo deve concatenar topo→base.
        val a = block("ALPHA", 100, 50, 250, 80)
        val b = block("BETA", 100, 90, 250, 120)
        val c = block("GAMMA", 100, 130, 250, 160)
        val out = BubbleClusterer.cluster(listOf(c, a, b))
        assertEquals(1, out.size)
        assertEquals("ALPHA BETA GAMMA", out[0].text)
    }

    @Test
    fun twoSeparateBubblesStayApart() {
        // Balao 1: tres linhas curtas, agrupadas.
        val a1 = block("Hello", 100, 100, 300, 130)
        val a2 = block("World", 100, 140, 300, 170)
        // Balao 2 do outro lado da pagina, tambem com duas linhas.
        val b1 = block("Goodbye", 700, 600, 900, 630)
        val b2 = block("Friend", 700, 640, 900, 670)
        val out = BubbleClusterer.cluster(listOf(a1, a2, b1, b2))
        assertEquals(2, out.size)
        // Ordem por centro vertical: balao 1 vem primeiro.
        assertEquals("Hello World", out[0].text)
        assertEquals("Goodbye Friend", out[1].text)
    }

    @Test
    fun mergedBlockKeepsLargestScriptFamily() {
        val small = block("hi", 100, 100, 110, 110).copy(scriptFamily = ScriptFamily.Latin)
        // Bloco maior (em area) e japones; cluster final deve herdar Japanese.
        val big = block("こんにちは", 100, 120, 400, 200).copy(scriptFamily = ScriptFamily.Japanese)
        val out = BubbleClusterer.cluster(listOf(small, big))
        assertEquals(1, out.size)
        assertEquals(ScriptFamily.Japanese, out[0].scriptFamily)
    }

    @Test
    fun overlappingBlocksMergeWithZeroVerticalGap() {
        // Quando dois bbox se sobrepoem verticalmente, vertGap deve dar 0 e o merge passa.
        val a = block("over", 100, 100, 300, 150)
        val b = block("lapping", 100, 140, 300, 180)
        val out = BubbleClusterer.cluster(listOf(a, b))
        assertEquals(1, out.size)
    }
}
