package br.com.tradutela.model

data class SessionStatus(
    val serviceRunning: Boolean = false,
    val captureActive: Boolean = false,
    val continuousMode: Boolean = false,
    val partialSelection: Boolean = false,
    val lastTranslationCount: Int = 0,
    val statusMessage: String = "Pronto para iniciar.",
)
