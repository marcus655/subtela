package br.com.tradutela.ocr

import android.graphics.Rect
import br.com.tradutela.model.RecognizedBlock

/**
 * Agrupa fragmentos de OCR em "balões". Inspirado em
 * [akitaonrails/FrankYomik server/webtoon/bubble_detector.py](https://github.com/akitaonrails/FrankYomik/blob/master/server/webtoon/bubble_detector.py).
 *
 * Regra: dois blocos pertencem ao mesmo balão se:
 *  - O gap vertical entre eles é menor ou igual a [gap] pixels.
 *  - Eles têm alguma sobreposição horizontal (rejeita só se a sobreposição
 *    relativa ao menor bbox for muito negativa).
 *
 * Cada cluster vira um único [RecognizedBlock] com texto concatenado (linhas
 * em ordem topo→base, esquerda→direita) e bbox que é a união dos bbox originais.
 */
object BubbleClusterer {
    /**
     * Gap vertical maximo (px) para mesclar blocos como mesmo balao.
     * 40 vem do padrao de [config.yaml] do FrankYomik. Webtoons tem 720-1200 px de
     * largura nativa; nosso device captura 1080 px, então o valor escala bem.
     */
    const val DEFAULT_GAP_PX = 40

    /**
     * Se [horizontal_overlap / min_width < HORIZ_OVERLAP_MIN_RATIO], rejeita o merge.
     * Valor negativo permite blocos com folga horizontal (ex: linhas com endent).
     */
    private const val HORIZ_OVERLAP_MIN_RATIO = -0.5f

    fun cluster(
        blocks: List<RecognizedBlock>,
        gap: Int = DEFAULT_GAP_PX,
    ): List<RecognizedBlock> {
        if (blocks.isEmpty()) return emptyList()
        val sorted = blocks.sortedBy { (it.boundingBox.top + it.boundingBox.bottom) / 2 }
        val clusters = mutableListOf<MutableList<RecognizedBlock>>()
        for (block in sorted) {
            val target = clusters.firstOrNull { shouldMerge(it, block, gap) }
            if (target != null) {
                target.add(block)
            } else {
                clusters.add(mutableListOf(block))
            }
        }
        return clusters.map { mergeCluster(it) }
    }

    private fun shouldMerge(
        cluster: List<RecognizedBlock>,
        candidate: RecognizedBlock,
        gap: Int,
    ): Boolean {
        val cx1 = cluster.minOf { it.boundingBox.left }
        val cy1 = cluster.minOf { it.boundingBox.top }
        val cx2 = cluster.maxOf { it.boundingBox.right }
        val cy2 = cluster.maxOf { it.boundingBox.bottom }
        val (dx1, dy1, dx2, dy2) = with(candidate.boundingBox) {
            intArrayOf(left, top, right, bottom)
        }
        // Gap vertical: zero se sobrepoem, positivo caso contrario.
        val vertGap = maxOf(0, dy1 - cy2, cy1 - dy2)
        if (vertGap > gap) return false
        // Sobreposicao horizontal relativa ao menor bbox.
        val horizOverlap = minOf(cx2, dx2) - maxOf(cx1, dx1)
        val minWidth = minOf(cx2 - cx1, dx2 - dx1)
        if (minWidth > 0 && horizOverlap.toFloat() / minWidth < HORIZ_OVERLAP_MIN_RATIO) {
            return false
        }
        return true
    }

    private fun mergeCluster(cluster: List<RecognizedBlock>): RecognizedBlock {
        if (cluster.size == 1) return cluster.single()
        // Ordena topo→base, depois esquerda→direita para preservar leitura natural.
        val ordered = cluster.sortedWith(
            compareBy({ it.boundingBox.top }, { it.boundingBox.left }),
        )
        val combinedText = ordered.joinToString(" ") { it.text.trim() }
        val unionBox = Rect(
            ordered.minOf { it.boundingBox.left },
            ordered.minOf { it.boundingBox.top },
            ordered.maxOf { it.boundingBox.right },
            ordered.maxOf { it.boundingBox.bottom },
        )
        // Familia de script: a do bloco maior (em area).
        val dominantFamily = ordered
            .maxBy { it.boundingBox.width() * it.boundingBox.height() }
            .scriptFamily
        // Tag de idioma: primeira nao-nula encontrada (geralmente todos iguais).
        val languageTag = ordered.firstNotNullOfOrNull { it.languageTag }
        return RecognizedBlock(
            text = combinedText,
            boundingBox = unionBox,
            scriptFamily = dominantFamily,
            languageTag = languageTag,
        )
    }
}

private operator fun IntArray.component1(): Int = this[0]
private operator fun IntArray.component2(): Int = this[1]
private operator fun IntArray.component3(): Int = this[2]
private operator fun IntArray.component4(): Int = this[3]
