package br.com.tradutela.translation

import androidx.collection.LruCache
import br.com.tradutela.model.DownloadableModel
import br.com.tradutela.model.ModelCatalogEntry
import br.com.tradutela.model.RecognizedBlock
import br.com.tradutela.model.TranslatedBlock
import android.util.Log
import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.common.model.RemoteModelManager
import com.google.mlkit.nl.languageid.LanguageIdentification
import com.google.mlkit.nl.languageid.LanguageIdentifier
import com.google.mlkit.nl.translate.TranslateLanguage
import com.google.mlkit.nl.translate.TranslateRemoteModel
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.Translator
import com.google.mlkit.nl.translate.TranslatorOptions
import kotlinx.coroutines.tasks.await

class MlKitTranslationEngine : TranslationEngine {
    private val targetLanguage = TranslateLanguage.PORTUGUESE
    private val languageIdentifier: LanguageIdentifier = LanguageIdentification.getClient()
    private val modelManager = RemoteModelManager.getInstance()
    private val translators = linkedMapOf<String, Translator>()
    // Cache LRU: chave = "<sourceLang>:::<text>", valor = traducao.
    // 512 entradas cobrem facilmente uma sessao de mangá longa.
    private val translationCache = LruCache<String, String>(512)

    private val supportedModels = listOf(
        DownloadableModel("pt", "Portugues base"),
        DownloadableModel("en", "Ingles"),
        DownloadableModel("es", "Espanhol"),
        DownloadableModel("ja", "Japones"),
        DownloadableModel("ko", "Coreano"),
        DownloadableModel("zh", "Chines"),
        DownloadableModel("fr", "Frances"),
        DownloadableModel("de", "Alemao"),
        DownloadableModel("it", "Italiano"),
    )

    override suspend fun translateBlocks(blocks: List<RecognizedBlock>): List<TranslatedBlock> {
        if (blocks.isEmpty()) return emptyList()
        return blocks.map { block ->
            val normalizedLanguage = normalizeLanguage(block.languageTag ?: identifyLanguage(block.text))
            val translatedText = translateTextInternal(
                text = block.text,
                sourceLanguageHint = normalizedLanguage,
            )
            TranslatedBlock(
                sourceText = block.text,
                translatedText = translatedText,
                boundingBox = block.boundingBox,
                languageTag = normalizedLanguage,
            )
        }
    }

    override suspend fun translateText(text: String, sourceLanguageHint: String?): Result<String> {
        return runCatching {
            translateTextInternal(
                text = text,
                sourceLanguageHint = normalizeLanguage(sourceLanguageHint),
            )
        }
    }

    override suspend fun downloadModel(languageTag: String, requireWifi: Boolean): Result<Unit> {
        val normalizedLanguage = normalizeLanguage(languageTag) ?: return Result.failure(
            IllegalArgumentException("Idioma nao suportado: $languageTag"),
        )
        return runCatching {
            val conditions = DownloadConditions.Builder().apply {
                if (requireWifi) requireWifi()
            }.build()
            languagesToPrepare(normalizedLanguage).forEach { language ->
                val model = TranslateRemoteModel.Builder(language).build()
                modelManager.download(model, conditions).await()
            }
        }
    }

    override suspend fun deleteModel(languageTag: String): Result<Unit> {
        val normalizedLanguage = normalizeLanguage(languageTag) ?: return Result.failure(
            IllegalArgumentException("Idioma nao suportado: $languageTag"),
        )
        return runCatching {
            val model = TranslateRemoteModel.Builder(normalizedLanguage).build()
            modelManager.deleteDownloadedModel(model).await()
            translators.remove(normalizedLanguage)?.close()
        }
    }

    override suspend fun listModels(): List<ModelCatalogEntry> {
        val downloaded = modelManager.getDownloadedModels(TranslateRemoteModel::class.java).await()
            .map { it.language }
            .toSet()
        return supportedModels.map { model ->
            ModelCatalogEntry(
                model = model,
                downloaded = downloaded.contains(
                    normalizeLanguage(model.languageTag),
                ),
            )
        }
    }

    override fun close() {
        languageIdentifier.close()
        translators.values.forEach(Translator::close)
        translators.clear()
        translationCache.evictAll()
    }

    private companion object {
        private const val TAG = "TraduTelaTranslate"
    }

    private suspend fun identifyLanguage(text: String): String? {
        return try {
            languageIdentifier.identifyLanguage(text).await()
                .takeUnless { it == "und" }
        } catch (error: kotlinx.coroutines.CancellationException) {
            // Cancelamento de coroutine, nao confundir com falha real.
            throw error
        } catch (error: Throwable) {
            // ML Kit's language ID module is downloaded on first use. Se falhar,
            // retornamos null para NAO traduzir o texto (passa cru). Evita traduzir
            // texto que pode ja estar em PT.
            Log.w(TAG, "language ID failed: ${error.javaClass.simpleName}: ${error.message}; skipping translation")
            null
        }
    }

    /** Pre-aquece o modulo de identificacao de idioma. Disparar em background no boot. */
    suspend fun warmup() {
        runCatching {
            languageIdentifier.identifyLanguage("hello world").await()
        }
    }

    private suspend fun translateTextInternal(text: String, sourceLanguageHint: String?): String {
        val normalizedLanguage = sourceLanguageHint ?: normalizeLanguage(identifyLanguage(text))
        if (normalizedLanguage == null || normalizedLanguage == targetLanguage) {
            return text
        }
        // Cache lookup: evita re-traduzir o mesmo balao em frames sucessivos do auto.
        val cacheKey = "$normalizedLanguage:::$text"
        translationCache.get(cacheKey)?.let {
            Log.d(TAG, "cache hit (size=${translationCache.size()}, hits=${translationCache.hitCount()}, misses=${translationCache.missCount()})")
            return it
        }
        val translator = getTranslator(normalizedLanguage)
        // Padrao do ML Kit exige WiFi; aqui permitimos qualquer rede para nao falhar em dados moveis.
        val conditions = DownloadConditions.Builder().build()
        translator.downloadModelIfNeeded(conditions).await()
        val raw = translator.translate(text).await()
        val translated = sanitizeTranslation(raw)
        translationCache.put(cacheKey, translated)
        return translated
    }

    /**
     * Pos-processa a saida do ML Kit. Remove repeticoes seguidas da mesma palavra
     * (bug do tradutor quando o input tem token quebrado: "M" + "ISUNDERSTANDING"
     * vira "...isunderstanding isunderstanding isunderstanding..."). Normaliza
     * espacos extras.
     */
    private fun sanitizeTranslation(text: String): String {
        if (text.isBlank()) return text
        val tokens = text.split(Regex("\\s+")).filter { it.isNotBlank() }
        val deduped = ArrayList<String>(tokens.size)
        for (token in tokens) {
            val prev = deduped.lastOrNull()
            // Considera repeticao case-insensitive (mantem o primeiro).
            if (prev != null && prev.equals(token, ignoreCase = true)) continue
            deduped += token
        }
        return deduped.joinToString(" ")
    }

    private fun normalizeLanguage(languageTag: String?): String? {
        if (languageTag.isNullOrBlank()) return null
        return TranslateLanguage.fromLanguageTag(languageTag.lowercase())
            ?: TranslateLanguage.fromLanguageTag(languageTag.substringBefore("-").lowercase())
    }

    private fun languagesToPrepare(sourceLanguage: String): Set<String> {
        return buildSet {
            add(targetLanguage)
            add(sourceLanguage)
        }
    }

    private fun getTranslator(sourceLanguage: String): Translator {
        return translators.getOrPut(sourceLanguage) {
            Translation.getClient(
                TranslatorOptions.Builder()
                    .setSourceLanguage(sourceLanguage)
                    .setTargetLanguage(targetLanguage)
                    .build(),
            )
        }
    }
}
