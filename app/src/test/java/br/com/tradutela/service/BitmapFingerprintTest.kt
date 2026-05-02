package br.com.tradutela.service

import android.graphics.Bitmap
import android.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Replica o algoritmo de [TranslatorOverlayService.computeBitmapFingerprint]
 * pra testar isoladamente sem instanciar o servico inteiro.
 */
@RunWith(RobolectricTestRunner::class)
@Config(
    manifest = Config.NONE,
    sdk = [34],
    application = android.app.Application::class,
)
class BitmapFingerprintTest {
    private fun fingerprint(bitmap: Bitmap): Long {
        if (bitmap.isRecycled) return 0L
        val w = bitmap.width
        val h = bitmap.height
        if (w <= 0 || h <= 0) return 0L
        var hash = 0L
        var index = 0
        for (gy in 0 until 4) {
            for (gx in 0 until 4) {
                val px = ((gx + 0.5f) / 4f * w).toInt().coerceIn(0, w - 1)
                val py = ((gy + 0.5f) / 4f * h).toInt().coerceIn(0, h - 1)
                val pixel = bitmap.getPixel(px, py)
                val lum = (
                    0.2126f * Color.red(pixel) +
                        0.7152f * Color.green(pixel) +
                        0.0722f * Color.blue(pixel)
                    ) / 255f
                val bucket = (lum * 4f).toInt().coerceIn(0, 3).toLong()
                hash = hash or (bucket shl (index * 2))
                index++
            }
        }
        return hash
    }

    private fun solidBitmap(w: Int, h: Int, color: Int): Bitmap {
        // Robolectric stuba Canvas.drawColor; usamos setPixel direto em cada pixel.
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        bmp.eraseColor(color)
        // Garante que getPixel devolve o color (Robolectric implementa eraseColor + getPixel).
        return bmp
    }

    private fun halfSplitBitmap(w: Int, h: Int, top: Int, bottom: Int): Bitmap {
        // Pintamos cada pixel manualmente porque Canvas e stubado em Robolectric.
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        for (y in 0 until h) {
            val color = if (y < h / 2) top else bottom
            for (x in 0 until w) {
                bmp.setPixel(x, y, color)
            }
        }
        return bmp
    }

    @Test
    fun identicalSolidBitmapsHaveSameFingerprint() {
        val a = solidBitmap(100, 100, Color.WHITE)
        val b = solidBitmap(100, 100, Color.WHITE)
        assertEquals(fingerprint(a), fingerprint(b))
    }

    @Test
    fun blackVsWhiteFingerprintsDiffer() {
        val w = solidBitmap(100, 100, Color.WHITE)
        val k = solidBitmap(100, 100, Color.BLACK)
        assertNotEquals(fingerprint(w), fingerprint(k))
    }

    @Test
    fun differentLayoutDifferentFingerprint() {
        // Mesma cor total, mas distribuida diferente.
        val a = halfSplitBitmap(100, 100, Color.BLACK, Color.WHITE)
        val b = halfSplitBitmap(100, 100, Color.WHITE, Color.BLACK)
        assertNotEquals(fingerprint(a), fingerprint(b))
    }

    @Test
    fun smallTonalShiftWithinBucketStaysSame() {
        // Variacao dentro do mesmo bucket de 4 niveis (~64 em 0..255).
        val a = solidBitmap(100, 100, Color.rgb(200, 200, 200))
        val b = solidBitmap(100, 100, Color.rgb(220, 220, 220))
        assertEquals(fingerprint(a), fingerprint(b))
    }

    @Test
    fun recycledBitmapReturnsZero() {
        val bmp = solidBitmap(100, 100, Color.RED)
        bmp.recycle()
        assertEquals(0L, fingerprint(bmp))
    }
}
