package br.com.tradutela.ocr

import android.graphics.Bitmap
import br.com.tradutela.model.RecognizedBlock

interface OcrEngine {
    suspend fun recognize(bitmap: Bitmap): List<RecognizedBlock>
    fun close()
}
