package br.com.tradutela.overlay

import android.content.Context
import android.graphics.Color
import android.graphics.PixelFormat
import android.os.Build
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.getSystemService

class OverlayWindowManager(
    context: Context,
    private val onAction: (OverlayAction) -> Unit,
    private val onSelectionReady: (android.graphics.Rect?) -> Unit,
) {
    private val appContext = context.applicationContext
    private val windowManager = appContext.getSystemService<WindowManager>()
        ?: error("WindowManager indisponivel")

    private val overlayType: Int
        get() = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

    private val translationView = TranslationOverlayView(appContext)
    private val bubbleView = createBubbleView()
    private val controlsView = createControlsView()

    private val translationParams = WindowManager.LayoutParams(
        WindowManager.LayoutParams.MATCH_PARENT,
        WindowManager.LayoutParams.MATCH_PARENT,
        overlayType,
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
        PixelFormat.TRANSLUCENT,
    ).apply {
        gravity = Gravity.TOP or Gravity.START
    }

    private val bubbleParams = WindowManager.LayoutParams(
        WindowManager.LayoutParams.WRAP_CONTENT,
        WindowManager.LayoutParams.WRAP_CONTENT,
        overlayType,
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
        PixelFormat.TRANSLUCENT,
    ).apply {
        gravity = Gravity.TOP or Gravity.START
        x = 40
        y = 240
    }

    private val controlsParams = WindowManager.LayoutParams(
        WindowManager.LayoutParams.WRAP_CONTENT,
        WindowManager.LayoutParams.WRAP_CONTENT,
        overlayType,
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
        PixelFormat.TRANSLUCENT,
    ).apply {
        gravity = Gravity.TOP or Gravity.START
        x = 140
        y = 240
    }

    private var selectionView: SelectionOverlayView? = null
    private var controlsVisible = false
    private var currentState = OverlayState()

    fun show() {
        addIfNeeded(translationView, translationParams)
        addIfNeeded(bubbleView, bubbleParams)
        controlsParams.x = bubbleParams.x + 135
        controlsParams.y = bubbleParams.y
        addIfNeeded(controlsView, controlsParams)
        controlsVisible = true
    }

    fun dismiss() {
        removeIfAttached(selectionView)
        selectionView = null
        removeIfAttached(controlsView)
        removeIfAttached(bubbleView)
        removeIfAttached(translationView)
    }

    fun updateState(state: OverlayState) {
        currentState = state
        translationView.render(state)
        updateContinuousLabel()
        updateBubbleAppearance()
    }

    private fun updateBubbleAppearance() {
        val bubble = bubbleView as? TextView ?: return
        if (!currentState.captureAlive) {
            bubble.text = "!"
            bubble.setBackgroundColor(android.graphics.Color.argb(230, 220, 38, 38)) // vermelho
        } else {
            bubble.text = "TR"
            bubble.setBackgroundColor(android.graphics.Color.argb(230, 14, 165, 233)) // azul padrao
        }
    }

    fun beginSelection() {
        beginSelectionInternal(SelectionOverlayView.Mode.DRAG_RECT)
    }

    fun beginTapMode() {
        beginSelectionInternal(SelectionOverlayView.Mode.TAP_POINT)
    }

    private fun beginSelectionInternal(mode: SelectionOverlayView.Mode) {
        if (selectionView != null) return
        selectionView = SelectionOverlayView(
            context = appContext,
            mode = mode,
        ) { rect ->
            removeIfAttached(selectionView)
            selectionView = null
            onSelectionReady(rect)
        }
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            overlayType,
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
        }
        addIfNeeded(selectionView!!, params)
    }

    private fun createBubbleView(): View {
        return TextView(appContext).apply {
            text = "TR"
            textSize = 18f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            setPadding(28, 22, 28, 22)
            setBackgroundColor(Color.argb(230, 14, 165, 233))
            elevation = 16f
            setOnClickListener {
                if (!currentState.captureAlive) {
                    onAction(OverlayAction.RequestConsent)
                } else {
                    toggleControls()
                }
            }

            var initialX = 0
            var initialY = 0
            var touchX = 0f
            var touchY = 0f
            setOnTouchListener { _, event ->
                when (event.actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
                        initialX = bubbleParams.x
                        initialY = bubbleParams.y
                        touchX = event.rawX
                        touchY = event.rawY
                        false
                    }

                    MotionEvent.ACTION_MOVE -> {
                        bubbleParams.x = initialX + (event.rawX - touchX).toInt()
                        bubbleParams.y = initialY + (event.rawY - touchY).toInt()
                        controlsParams.x = bubbleParams.x + 135
                        controlsParams.y = bubbleParams.y
                        updateViewLayoutSafely(this, bubbleParams)
                        if (controlsVisible) {
                            updateViewLayoutSafely(controlsView, controlsParams)
                        }
                        true
                    }

                    else -> false
                }
            }
        }
    }

    private fun createControlsView(): View {
        val container = LinearLayout(appContext).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.argb(232, 15, 23, 42))
            setPadding(18, 18, 18, 18)
            elevation = 18f
        }
        container.addView(
            TextView(appContext).apply {
                text = "Toque em Tela inteira para testar"
                textSize = 14f
                setTextColor(Color.WHITE)
                setPadding(0, 0, 0, 12)
            },
        )
        container.addView(createActionButton("Tela inteira") { onAction(OverlayAction.CaptureFullScreen) })
        container.addView(createActionButton("Selecionar area") { onAction(OverlayAction.CaptureSelection) })
        container.addView(createActionButton("Tocar pra traduzir") { onAction(OverlayAction.TapToTranslate) })
        container.addView(createActionButton("Auto") { onAction(OverlayAction.ToggleContinuous) }.also {
            it.tag = "continuous"
        })
        container.addView(createActionButton("Fechar") { onAction(OverlayAction.StopService) })
        return container
    }

    private fun createActionButton(label: String, onClick: () -> Unit): Button {
        return Button(appContext).apply {
            text = label
            isAllCaps = false
            setTextColor(Color.WHITE)
            setBackgroundColor(Color.argb(255, 30, 41, 59))
            setOnClickListener {
                onClick()
                if (label != "Auto") hideControls()
            }
        }
    }

    private fun toggleControls() {
        if (controlsVisible) {
            hideControls()
        } else {
            controlsParams.x = bubbleParams.x + 135
            controlsParams.y = bubbleParams.y
            addIfNeeded(controlsView, controlsParams)
            controlsVisible = true
            updateContinuousLabel()
        }
    }

    private fun hideControls() {
        removeIfAttached(controlsView)
        controlsVisible = false
    }

    private fun updateContinuousLabel() {
        val button = controlsView.findViewWithTag<Button>("continuous") ?: return
        button.text = if (currentState.continuousEnabled) "Pausar auto" else "Auto"
    }

    private fun addIfNeeded(view: View, params: WindowManager.LayoutParams) {
        if (view.parent == null) {
            windowManager.addView(view, params)
        } else {
            updateViewLayoutSafely(view, params)
        }
    }

    private fun updateViewLayoutSafely(view: View, params: WindowManager.LayoutParams) {
        if (view.parent != null) {
            windowManager.updateViewLayout(view, params)
        }
    }

    private fun removeIfAttached(view: View?) {
        if (view != null && view.parent != null) {
            windowManager.removeView(view)
        }
    }
}
