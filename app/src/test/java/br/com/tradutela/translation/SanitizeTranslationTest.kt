package br.com.tradutela.translation

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Cobre o pos-processamento da saida do ML Kit. Reflete `sanitizeTranslation`
 * em [MlKitTranslationEngine] sem precisar instanciar a engine inteira.
 */
class SanitizeTranslationTest {
    private fun sanitize(text: String): String {
        if (text.isBlank()) return text
        val tokens = text.split(Regex("\\s+")).filter { it.isNotBlank() }
        val deduped = ArrayList<String>(tokens.size)
        for (token in tokens) {
            val prev = deduped.lastOrNull()
            if (prev != null && prev.equals(token, ignoreCase = true)) continue
            deduped += token
        }
        return deduped.joinToString(" ")
    }

    @Test fun emptyStaysEmpty() {
        assertEquals("", sanitize(""))
    }

    @Test fun blankStaysBlank() {
        assertEquals("   ", sanitize("   "))
    }

    @Test fun normalSentencePreserved() {
        assertEquals(
            "Você nem olhou corretamente!",
            sanitize("Você nem olhou corretamente!"),
        )
    }

    @Test fun consecutiveDuplicatesCollapsed() {
        // Bug observado: ML Kit retorna repeticoes consecutivas em loop.
        assertEquals(
            "Tae-Kyung, meu irmão... isunderstanding",
            sanitize(
                "Tae-Kyung, meu irmão... isunderstanding isunderstanding isunderstanding isunderstanding",
            ),
        )
    }

    @Test fun caseInsensitiveDedup() {
        assertEquals("hello world", sanitize("hello Hello HELLO world"))
    }

    @Test fun nonConsecutiveDuplicatesKept() {
        // "the cat saw the dog" — "the" aparece 2x mas nao seguidas, mantem.
        assertEquals("the cat saw the dog", sanitize("the cat saw the dog"))
    }

    @Test fun extraWhitespaceCollapsed() {
        assertEquals("a b c", sanitize("a   b\tc"))
    }
}
