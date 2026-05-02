package br.com.tradutela.overlay

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

class SelectionOverlayView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    private val mode: Mode = Mode.DRAG_RECT,
    private val onSelectionFinished: (Rect?) -> Unit = {},
) : View(context, attrs) {
    enum class Mode {
        /** Comportamento original: usuario arrasta para desenhar um retangulo. */
        DRAG_RECT,

        /** Tap-to-translate: um unico toque produz um retangulo de tamanho fixo ao redor. */
        TAP_POINT,
    }
    private val backgroundPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(96, 15, 23, 42)
    }
    private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(255, 14, 165, 233)
        style = Paint.Style.STROKE
        strokeWidth = 4f
    }

    private var startX = 0f
    private var startY = 0f
    private var currentRect: Rect? = null

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), backgroundPaint)
        currentRect?.let { rect ->
            canvas.drawRect(rect, borderPaint)
        }
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                startX = event.x
                startY = event.y
                currentRect = if (mode == Mode.TAP_POINT) {
                    rectAroundTap(event.x, event.y, width, height)
                } else {
                    Rect(event.x.toInt(), event.y.toInt(), event.x.toInt(), event.y.toInt())
                }
                invalidate()
                return true
            }

            MotionEvent.ACTION_MOVE -> {
                if (mode == Mode.DRAG_RECT) {
                    currentRect = rectFrom(startX, startY, event.x, event.y)
                    invalidate()
                }
                return true
            }

            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                val rect = if (mode == Mode.TAP_POINT) {
                    val movedTooMuch = abs(event.x - startX) > 24 || abs(event.y - startY) > 24
                    if (movedTooMuch) null else rectAroundTap(event.x, event.y, width, height)
                } else {
                    val drag = rectFrom(startX, startY, event.x, event.y)
                    if (drag.width() >= 24 && drag.height() >= 24) drag else null
                }
                currentRect = null
                invalidate()
                onSelectionFinished(rect)
                return true
            }
        }
        return super.onTouchEvent(event)
    }

    private fun rectFrom(x1: Float, y1: Float, x2: Float, y2: Float): Rect {
        return Rect(
            min(x1, x2).toInt(),
            min(y1, y2).toInt(),
            max(x1, x2).toInt(),
            max(y1, y2).toInt(),
        )
    }

    companion object {
        /** Largura padrao da regiao de tap-to-translate em px. */
        const val TAP_REGION_WIDTH = 600

        /** Altura padrao da regiao de tap-to-translate em px. */
        const val TAP_REGION_HEIGHT = 400

        /**
         * Calcula um [Rect] centrado em ([cx], [cy]) com [TAP_REGION_WIDTH] x
         * [TAP_REGION_HEIGHT], clampado dentro de [viewWidth] x [viewHeight].
         * Se o ponto cai perto da borda, o retangulo desliza pra ficar inteiro
         * na tela em vez de ser cortado.
         */
        fun rectAroundTap(cx: Float, cy: Float, viewWidth: Int, viewHeight: Int): Rect {
            val halfW = TAP_REGION_WIDTH / 2
            val halfH = TAP_REGION_HEIGHT / 2
            val maxX = (viewWidth - TAP_REGION_WIDTH).coerceAtLeast(0)
            val maxY = (viewHeight - TAP_REGION_HEIGHT).coerceAtLeast(0)
            val left = (cx.toInt() - halfW).coerceIn(0, maxX)
            val top = (cy.toInt() - halfH).coerceIn(0, maxY)
            val right = (left + TAP_REGION_WIDTH).coerceAtMost(viewWidth)
            val bottom = (top + TAP_REGION_HEIGHT).coerceAtMost(viewHeight)
            return Rect(left, top, right, bottom)
        }
    }
}
