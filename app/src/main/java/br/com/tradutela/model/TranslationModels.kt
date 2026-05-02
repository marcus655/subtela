package br.com.tradutela.model

import android.graphics.Rect

enum class ScriptFamily {
    Latin,
    Chinese,
    Japanese,
    Korean,
    Unknown,
}

data class RecognizedBlock(
    val text: String,
    val boundingBox: Rect,
    val scriptFamily: ScriptFamily,
    val languageTag: String? = null,
)

data class TranslatedBlock(
    val sourceText: String,
    val translatedText: String,
    val boundingBox: Rect,
    val languageTag: String?,
    /** Cor amostrada do fundo do balao para render harmonico; null = branco padrao. */
    val coverColor: Int? = null,
)

data class DownloadableModel(
    val languageTag: String,
    val displayName: String,
)

data class ModelCatalogEntry(
    val model: DownloadableModel,
    val downloaded: Boolean,
)
