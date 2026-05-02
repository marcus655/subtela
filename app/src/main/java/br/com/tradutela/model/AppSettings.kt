package br.com.tradutela.model

data class AppSettings(
    val onboardingCompleted: Boolean = false,
    val analyticsEnabled: Boolean = true,
    val refreshIntervalMs: Long = 1_500L,
    /** Gap (px) usado pelo BubbleClusterer pra agrupar fragmentos de OCR num balao. */
    val bubbleClusterGapPx: Int = 40,
    /** True quando o usuario ja viu o tutorial dos 4 modos (Tela inteira/Selecionar/Tap/Auto). */
    val tutorialCompleted: Boolean = false,
)
