package br.com.tradutela.translation

import br.com.tradutela.model.ModelCatalogEntry
import br.com.tradutela.model.RecognizedBlock
import br.com.tradutela.model.TranslatedBlock

interface TranslationEngine {
    suspend fun translateBlocks(blocks: List<RecognizedBlock>): List<TranslatedBlock>
    suspend fun translateText(text: String, sourceLanguageHint: String? = null): Result<String>
    suspend fun downloadModel(languageTag: String, requireWifi: Boolean = true): Result<Unit>
    suspend fun deleteModel(languageTag: String): Result<Unit>
    suspend fun listModels(): List<ModelCatalogEntry>
    fun close()
}
