package br.com.tradutela.overlay

import android.content.Context
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.util.AttributeSet
import android.view.View

class TranslationOverlayView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
) : View(context, attrs) {
    private val coverPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        // Fundo branco solido cobrindo o texto original. Estilo Bubble Translate.
        color = Color.WHITE
    }
    private val coverEdgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        // Faixa borrada nas bordas pra dissolver a transicao com o balao original.
        // BlurMaskFilter exige hardware acceleration desligado no proprio Paint
        // (definido pelo View) ou camada offscreen via Canvas.saveLayer.
        color = Color.WHITE
        maskFilter = BlurMaskFilter(8f, BlurMaskFilter.Blur.NORMAL)
    }
    private val coverShadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(40, 0, 0, 0)
    }
    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(255, 14, 165, 233)
        style = Paint.Style.STROKE
        strokeWidth = 2f
    }
    private val statusPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(230, 30, 41, 59)
    }
    private val textPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.BLACK
    }
    private val statusTextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textSize = 28f
    }

    private var overlayState: OverlayState = OverlayState()

    init {
        // BlurMaskFilter so renderiza em layer software. Custo aceitavel pra um overlay
        // que so redesenha quando os blocos mudam.
        setLayerType(LAYER_TYPE_SOFTWARE, null)
    }

    fun render(state: OverlayState) {
        overlayState = state
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        overlayState.selectionRect?.let { selection ->
            canvas.drawRect(selection, strokePaint)
        }

        drawStatus(canvas)
        overlayState.translatedBlocks.forEach { block ->
            drawTranslationOverOriginal(canvas, block.boundingBox, block.translatedText, block.coverColor)
        }
    }

    /**
     * Cobre o texto original no [bbox] com um quadro na cor [coverColor] (ou branco
     * se nao houver amostra) e desenha [text] por cima, ajustando o tamanho da fonte
     * ate caber. Estilo "in-place" igual Bubble Translate.
     */
    private fun drawTranslationOverOriginal(
        canvas: Canvas,
        bbox: Rect,
        text: String,
        coverColor: Int?,
    ) {
        if (text.isBlank() || bbox.width() <= 0 || bbox.height() <= 0) return
        // Caixa de cobertura bem maior que o bbox: ML Kit OCR as vezes retorna bbox apertado
        // sem incluir ascenders/descenders, e queremos esconder TODO o texto original.
        val expandX = (bbox.width() * 0.10f).coerceAtLeast(8f)
        val expandY = (bbox.height() * 0.30f).coerceAtLeast(10f)
        val rect = RectF(
            (bbox.left - expandX).coerceAtLeast(0f),
            (bbox.top - expandY).coerceAtLeast(0f),
            (bbox.right + expandX).coerceAtMost(width.toFloat()),
            (bbox.bottom + expandY).coerceAtMost(height.toFloat()),
        )
        // Sombra leve por baixo.
        val shadow = RectF(rect).apply { offset(0f, 4f) }
        canvas.drawRoundRect(shadow, 10f, 10f, coverShadowPaint)
        // Faixa borrada um pouco maior que o rect, na cor da cobertura — borra a transicao
        // entre a caixa nova e o balao original, evitando arestas duras (estilo inpaint).
        val color = coverColor ?: Color.WHITE
        val blurExpand = 6f
        val blurRect = RectF(
            rect.left - blurExpand,
            rect.top - blurExpand,
            rect.right + blurExpand,
            rect.bottom + blurExpand,
        )
        coverEdgePaint.color = color
        canvas.drawRoundRect(blurRect, 14f, 14f, coverEdgePaint)
        // Pinta a cobertura na cor amostrada do balao; fallback branco.
        coverPaint.color = color
        canvas.drawRoundRect(rect, 10f, 10f, coverPaint)
        // Escolhe cor do texto pela luminancia da cobertura para garantir contraste.
        textPaint.color = if (luminance(coverPaint.color) < 0.55f) Color.WHITE else Color.BLACK

        val padding = 6f
        val innerWidth = (rect.width() - padding * 2).coerceAtLeast(40f)
        val innerHeight = (rect.height() - padding * 2).coerceAtLeast(20f)

        // Ajusta o tamanho da fonte para caber dentro do bbox.
        val layout = buildBestFitLayout(text, innerWidth.toInt(), innerHeight)
        canvas.save()
        canvas.translate(rect.left + padding, rect.top + padding)
        layout.draw(canvas)
        canvas.restore()
    }

    /** Luminancia relativa (0..1) baseada em sRGB linear simplificado. */
    private fun luminance(color: Int): Float {
        val r = Color.red(color) / 255f
        val g = Color.green(color) / 255f
        val b = Color.blue(color) / 255f
        return 0.2126f * r + 0.7152f * g + 0.0722f * b
    }

    private fun buildBestFitLayout(
        text: String,
        width: Int,
        maxHeight: Float,
    ): StaticLayout {
        // Faixa de tamanhos baseada na altura disponivel.
        val maxSize = (maxHeight * 0.85f).coerceAtMost(48f)
        val minSize = 14f
        var size = maxSize
        var layout = makeLayout(text, width, size)
        while (size > minSize && layout.height > maxHeight) {
            size -= 2f
            layout = makeLayout(text, width, size)
        }
        return layout
    }

    private fun makeLayout(text: String, width: Int, sizePx: Float): StaticLayout {
        textPaint.textSize = sizePx
        return StaticLayout.Builder.obtain(text, 0, text.length, textPaint, width.coerceAtLeast(40))
            .setAlignment(Layout.Alignment.ALIGN_CENTER)
            .setIncludePad(false)
            .build()
    }

    private fun drawStatus(canvas: Canvas) {
        val status = when {
            overlayState.isLoading -> "Traduzindo..."
            else -> overlayState.statusMessage
        }
        if (status.isBlank()) return
        val padding = 18f
        val maxLayoutWidth = (width * 0.82f).toInt().coerceAtLeast(260)
        val layout = StaticLayout.Builder.obtain(
            status,
            0,
            status.length,
            statusTextPaint,
            maxLayoutWidth,
        )
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setIncludePad(false)
            .build()
        val rect = RectF(
            24f,
            24f,
            24f + layout.width + padding * 2,
            24f + layout.height + padding * 2,
        )
        canvas.drawRoundRect(rect, 20f, 20f, statusPaint)
        canvas.save()
        canvas.translate(rect.left + padding, rect.top + padding)
        layout.draw(canvas)
        canvas.restore()
    }
}
