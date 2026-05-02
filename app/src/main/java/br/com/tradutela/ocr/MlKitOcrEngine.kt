package br.com.tradutela.ocr

import android.graphics.Bitmap
import br.com.tradutela.model.RecognizedBlock
import br.com.tradutela.model.ScriptFamily
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.Text
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.TextRecognizer
import com.google.mlkit.vision.text.chinese.ChineseTextRecognizerOptions
import com.google.mlkit.vision.text.japanese.JapaneseTextRecognizerOptions
import com.google.mlkit.vision.text.korean.KoreanTextRecognizerOptions
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.tasks.await

class MlKitOcrEngine : OcrEngine {
    private val recognizers: List<Pair<ScriptFamily, TextRecognizer>> = listOf(
        ScriptFamily.Latin to TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS),
        ScriptFamily.Chinese to TextRecognition.getClient(ChineseTextRecognizerOptions.Builder().build()),
        ScriptFamily.Japanese to TextRecognition.getClient(JapaneseTextRecognizerOptions.Builder().build()),
        ScriptFamily.Korean to TextRecognition.getClient(KoreanTextRecognizerOptions.Builder().build()),
    )

    override suspend fun recognize(bitmap: Bitmap): List<RecognizedBlock> = coroutineScope {
        val image = InputImage.fromBitmap(bitmap, 0)
        recognizers.map { (family, recognizer) ->
            async {
                runCatching { recognizer.process(image).await() }
                    .getOrNull()
                    ?.toRecognizedBlocks(family)
                    .orEmpty()
            }
        }.awaitAll()
            .flatten()
            .distinctBy { block ->
                "${block.text}-${block.boundingBox.left / 8}-${block.boundingBox.top / 8}-${block.boundingBox.width() / 8}-${block.boundingBox.height() / 8}"
            }
            .sortedBy { it.boundingBox.top }
    }

    override fun close() {
        recognizers.forEach { (_, recognizer) -> recognizer.close() }
    }

    private fun Text.toRecognizedBlocks(scriptFamily: ScriptFamily): List<RecognizedBlock> {
        return textBlocks.mapNotNull { block ->
            val rect = block.boundingBox ?: return@mapNotNull null
            val normalizedText = block.text.trim()
            if (normalizedText.isEmpty()) return@mapNotNull null
            RecognizedBlock(
                text = normalizedText,
                boundingBox = android.graphics.Rect(rect),
                scriptFamily = scriptFamily,
            )
        }
    }
}
