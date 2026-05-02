package br.com.tradutela.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.Rect
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.core.content.getSystemService
import br.com.tradutela.BuildConfig
import br.com.tradutela.R
import br.com.tradutela.TraduTelaApp
import br.com.tradutela.analytics.AnalyticsEvent
import br.com.tradutela.capture.CapturedFrame
import br.com.tradutela.capture.MediaProjectionCaptureSessionController
import br.com.tradutela.model.ScreenCaptureConsent
import br.com.tradutela.ocr.BubbleClusterer
import br.com.tradutela.ocr.MlKitOcrEngine
import br.com.tradutela.overlay.OverlayAction
import br.com.tradutela.overlay.OverlayState
import br.com.tradutela.overlay.OverlayWindowManager
import br.com.tradutela.util.FreemiumPolicy
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext

class TranslatorOverlayService : Service() {
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private lateinit var overlayWindowManager: OverlayWindowManager
    private lateinit var captureController: MediaProjectionCaptureSessionController
    private lateinit var ocrEngine: MlKitOcrEngine

    private val container by lazy { (application as TraduTelaApp).container }

    private var currentOverlayState = OverlayState()
    private var frameCollectorJob: Job? = null
    private var continuousStopJob: Job? = null
    private var captureStarted = false
    private var wakeLock: PowerManager.WakeLock? = null
    private var autoClearJob: Job? = null
    private var settingsObserverJob: Job? = null
    private var lastOcrSignature: String? = null
    /** Hash visual rapido do bitmap anterior. Se o atual bater, pulamos OCR inteiro. */
    private var lastBitmapFingerprint: Long = 0L
    /** Snapshot atual do gap de cluster, atualizado pelo flow de settings. */
    @Volatile
    private var currentClusterGap: Int = 40

    override fun onCreate() {
        super.onCreate()
        Log.i(TAG, "onCreate")
        captureController = MediaProjectionCaptureSessionController(
            context = this,
            onProjectionStopped = ::handleProjectionStoppedBySystem,
        )
        ocrEngine = MlKitOcrEngine()
        overlayWindowManager = OverlayWindowManager(
            context = this,
            onAction = ::handleOverlayAction,
            onSelectionReady = ::handleSelectionReady,
        )
        createNotificationChannel()
        acquireWakeLock()
        // Observa settings para manter o gap de cluster atualizado em tempo real.
        settingsObserverJob = serviceScope.launch {
            container.appSettingsRepository.settings.collect { settings ->
                currentClusterGap = settings.bubbleClusterGapPx
            }
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        Log.i(TAG, "onStartCommand action=${intent?.action} flags=$flags")
        if (intent == null || intent.action == null) {
            Log.w(TAG, "onStartCommand with null intent — stopping")
            stopSelf()
            return START_NOT_STICKY
        }
        // startForeground com type=mediaProjection so e permitido para ACTION_START
        // (que carrega o consent). Em outras acoes nao temos projecao ativa,
        // chamar startForeground aqui causa SecurityException no Android 14+.
        // Acoes "secundarias" so devem rodar com o servico ja ativo (foreground + projecao).
        // Se chegarem com captureStarted=false, encerramos pra nao criar servico zumbi.
        if (intent.action != ACTION_START && !captureStarted) {
            Log.w(TAG, "secondary action ${intent.action} sem captura ativa; encerrando")
            stopSelf()
            return START_NOT_STICKY
        }
        when (intent.action) {
            ACTION_START -> handleStart(intent)
            ACTION_STOP -> stopSelf()
            ACTION_UPDATE_INTERVAL -> handleIntervalUpdate(intent.getLongExtra(EXTRA_REFRESH_INTERVAL_MS, BuildConfig.FREE_REFRESH_INTERVAL_MS))
            ACTION_NOTIF_FULL_SCREEN -> handleOverlayAction(OverlayAction.CaptureFullScreen)
            ACTION_NOTIF_SELECT -> handleOverlayAction(OverlayAction.CaptureSelection)
            ACTION_NOTIF_TOGGLE_AUTO -> handleOverlayAction(OverlayAction.ToggleContinuous)
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        Log.i(TAG, "onDestroy captureStarted=$captureStarted")
        showToast("TraduTela: servico encerrado.")
        settingsObserverJob?.cancel()
        frameCollectorJob?.cancel()
        continuousStopJob?.cancel()
        runBlocking { captureController.stop() }
        ocrEngine.close()
        overlayWindowManager.dismiss()
        releaseWakeLock()
        container.analyticsTracker.track(AnalyticsEvent.SessionStopped)
        container.sessionStatusRepository.reset()
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun handleStart(intent: Intent) {
        try {
            startForegroundCompat()
            Log.i(TAG, "startForegroundCompat OK")
        } catch (error: Throwable) {
            Log.e(TAG, "startForegroundCompat FAILED", error)
            container.analyticsTracker.recordNonFatal("start_foreground_failed", error)
            stopSelf()
            return
        }
        try {
            overlayWindowManager.show()
            Log.i(TAG, "overlay shown")
        } catch (error: Throwable) {
            Log.e(TAG, "overlay show FAILED", error)
            container.analyticsTracker.recordNonFatal("overlay_show_failed", error)
        }
        val refreshIntervalMs = intent.getLongExtra(
            EXTRA_REFRESH_INTERVAL_MS,
            BuildConfig.FREE_REFRESH_INTERVAL_MS,
        )
        val consent = intent.parcelableExtraCompat<ScreenCaptureConsent>(EXTRA_CONSENT)
        if (consent == null && captureStarted) {
            serviceScope.launch {
                captureController.updateInterval(refreshIntervalMs)
                updateOverlayState {
                    copy(statusMessage = "Bolha pronta para traduzir.", isLoading = false)
                }
            }
            return
        }
        if (consent == null) {
            Log.w(TAG, "no consent provided, stopping")
            stopSelf()
            return
        }
        serviceScope.launch {
            runCatching {
                Log.i(TAG, "starting capture controller")
                captureController.start(consent, refreshIntervalMs)
                captureStarted = true
                Log.i(TAG, "capture controller started")
                startFrameCollectorIfNeeded()
                captureController.requestSingleCapture()
                container.analyticsTracker.track(AnalyticsEvent.SessionStarted)
                container.sessionStatusRepository.update {
                    it.copy(
                        serviceRunning = true,
                        captureActive = true,
                        statusMessage = "Bolha ativa. Abra uma tela com ingles e toque em Tela inteira.",
                    )
                }
                lastOcrSignature = null
                lastBitmapFingerprint = 0L
                updateOverlayState {
                    copy(
                        captureAlive = true,
                        statusMessage = "Ativo. Abra um app com ingles e toque em Tela inteira.",
                        isLoading = false,
                    )
                }
            }.onFailure { error ->
                Log.e(TAG, "capture start FAILED", error)
                container.analyticsTracker.recordNonFatal("service_start_failed", error)
                // NAO chamamos stopSelf aqui: deixamos a bolha viva pro usuario reativar.
                container.sessionStatusRepository.update {
                    it.copy(
                        serviceRunning = true,
                        captureActive = false,
                        statusMessage = "Falha ao iniciar captura: ${error.javaClass.simpleName} ${error.message ?: ""}".take(180),
                    )
                }
                updateOverlayState {
                    copy(
                        statusMessage = "Captura falhou (${error.javaClass.simpleName}). Toque na bolha e tente Tela inteira de novo.",
                        isLoading = false,
                    )
                }
                showToast("TraduTela: captura nao pode iniciar (${error.javaClass.simpleName}).")
            }
        }
    }

    private fun showToast(text: String) {
        runCatching {
            android.widget.Toast.makeText(applicationContext, text, android.widget.Toast.LENGTH_LONG).show()
        }
    }

    /** Limpa a sobreposicao de tradução depois de [AUTO_CLEAR_MS] sem novas capturas. */
    private fun scheduleAutoClear() {
        autoClearJob?.cancel()
        if (currentOverlayState.continuousEnabled) return // em modo continuo nao limpamos
        autoClearJob = serviceScope.launch {
            delay(AUTO_CLEAR_MS)
            updateOverlayState { copy(translatedBlocks = emptyList()) }
        }
    }

    private fun handleProjectionStoppedBySystem() {
        Log.w(TAG, "MediaProjection stopped by system")
        captureStarted = false
        showToast("TraduTela: captura parada. Toque na bolha vermelha pra reativar.")
        serviceScope.launch {
            container.sessionStatusRepository.update {
                it.copy(captureActive = false, continuousMode = false, statusMessage = "Sistema parou a captura. Toque na bolha vermelha pra reativar.")
            }
            updateOverlayState {
                copy(
                    captureAlive = false,
                    continuousEnabled = false,
                    isLoading = false,
                    statusMessage = "Captura parada pelo sistema. Toque na bolha vermelha pra reativar.",
                )
            }
        }
    }

    private fun acquireWakeLock() {
        if (wakeLock?.isHeld == true) return
        val pm = getSystemService<PowerManager>() ?: return
        wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "TraduTela:overlayService").apply {
            setReferenceCounted(false)
            acquire(10 * 60 * 1000L)
        }
        Log.i(TAG, "wakeLock acquired")
    }

    private fun releaseWakeLock() {
        wakeLock?.takeIf { it.isHeld }?.release()
        wakeLock = null
    }

    private fun handleIntervalUpdate(refreshIntervalMs: Long) {
        serviceScope.launch {
            captureController.updateInterval(refreshIntervalMs)
            updateOverlayState { copy(statusMessage = "Intervalo atualizado.") }
        }
    }

    private fun handleOverlayAction(action: OverlayAction) {
        Log.i(TAG, "overlay action: $action")
        when (action) {
            OverlayAction.CaptureFullScreen -> {
                autoClearJob?.cancel()
                serviceScope.launch {
                    captureController.updateSelection(null)
                    updateOverlayState {
                        copy(
                            selectionRect = null,
                            translatedBlocks = emptyList(),
                            statusMessage = "Lendo tela inteira...",
                            isLoading = true,
                        )
                    }
                    captureController.requestSingleCapture()
                    container.analyticsTracker.track(AnalyticsEvent.OneShotTranslation)
                }
            }

            OverlayAction.CaptureSelection -> {
                autoClearJob?.cancel()
                updateOverlayState {
                    copy(
                        translatedBlocks = emptyList(),
                        statusMessage = "Desenhe a area para traduzir.",
                    )
                }
                overlayWindowManager.beginSelection()
            }

            OverlayAction.TapToTranslate -> {
                autoClearJob?.cancel()
                updateOverlayState {
                    copy(
                        translatedBlocks = emptyList(),
                        statusMessage = "Toque no balão que voce quer traduzir.",
                    )
                }
                overlayWindowManager.beginTapMode()
            }

            OverlayAction.ToggleContinuous -> {
                serviceScope.launch { toggleContinuousMode() }
            }

            OverlayAction.StopService -> stopSelf()
            OverlayAction.RequestConsent -> {
                Log.i(TAG, "user requested consent re-prompt")
                val intent = br.com.tradutela.ui.RecordPermissionActivity.newIntent(
                    context = this,
                    refreshIntervalMs = BuildConfig.PRO_DEFAULT_REFRESH_INTERVAL_MS,
                )
                startActivity(intent)
            }
        }
    }

    private fun handleSelectionReady(selectionRect: Rect?) {
        serviceScope.launch {
            captureController.updateSelection(selectionRect)
            if (selectionRect == null) {
                updateOverlayState { copy(statusMessage = "Selecao cancelada.", isLoading = false) }
                return@launch
            }
            updateOverlayState {
                copy(
                    selectionRect = Rect(selectionRect),
                    statusMessage = "Traduzindo area selecionada...",
                    isLoading = true,
                )
            }
            captureController.requestSingleCapture()
        }
    }

    private suspend fun toggleContinuousMode() {
        if (currentOverlayState.continuousEnabled) {
            captureController.setContinuous(false)
            continuousStopJob?.cancel()
            updateOverlayState {
                copy(
                    continuousEnabled = false,
                    statusMessage = "Modo continuo pausado.",
                    isLoading = false,
                )
            }
            container.sessionStatusRepository.update { it.copy(continuousMode = false) }
            container.analyticsTracker.track(AnalyticsEvent.ContinuousModeDisabled)
            return
        }

        val isPro = container.entitlementRepository.state.value.isPro
        if (!isPro) {
            val usage = container.freeUsageRepository.currentUsage()
            if (!FreemiumPolicy.canStartFreeContinuousCycle(usage.remainingCycles)) {
                updateOverlayState {
                    copy(statusMessage = "Limite gratis do auto atingido hoje. Libere o Pro para continuar.")
                }
                return
            }
            container.freeUsageRepository.consumeCycleIfAvailable()
        }

        captureController.setContinuous(true)
        captureController.requestSingleCapture()
        updateOverlayState {
            copy(
                continuousEnabled = true,
                statusMessage = "Modo continuo ligado.",
                isLoading = true,
            )
        }
        container.sessionStatusRepository.update { it.copy(continuousMode = true) }
        container.analyticsTracker.track(AnalyticsEvent.ContinuousModeEnabled)

        if (!isPro) {
            continuousStopJob?.cancel()
            continuousStopJob = serviceScope.launch {
                delay(BuildConfig.FREE_AUTO_CYCLE_DURATION_MS)
                captureController.setContinuous(false)
                updateOverlayState {
                    copy(
                        continuousEnabled = false,
                        statusMessage = "Ciclo gratis encerrado. Toque em Auto para usar outro ciclo.",
                    )
                }
                container.sessionStatusRepository.update { it.copy(continuousMode = false) }
            }
        }
    }

    private fun startFrameCollectorIfNeeded() {
        if (frameCollectorJob != null) return
        frameCollectorJob = serviceScope.launch {
            // collect (nao collectLatest): processa cada frame ate o fim, evita cancelar
            // tradução em andamento quando o usuario toca novamente.
            captureController.frames.collect { frame ->
                processFrame(frame)
            }
        }
    }

    private suspend fun processFrame(frame: CapturedFrame) {
        // NAO limpamos os blocos aqui: queremos manter a traducao anterior visivel
        // ate que a nova esteja pronta. Em modo continuo (auto) tambem nao mostramos
        // "Traduzindo..." pra evitar pisca-pisca a cada ciclo de polling.
        val isContinuousAtStart = currentOverlayState.continuousEnabled
        if (!isContinuousAtStart) {
            withContext(Dispatchers.Main) {
                updateOverlayState { copy(isLoading = true) }
            }
        }
        withContext(Dispatchers.Default) {
            // Fingerprint visual rapido (16 amostras) — se o bitmap nao mudou,
            // pulamos o OCR inteiro. Auto mode parado numa pagina nao gasta nada.
            val fingerprint = computeBitmapFingerprint(frame.bitmap)
            if (fingerprint != 0L && fingerprint == lastBitmapFingerprint) {
                withContext(Dispatchers.Main) {
                    if (currentOverlayState.isLoading) {
                        updateOverlayState { copy(isLoading = false) }
                    }
                }
                runCatching { frame.bitmap.recycle() }
                return@withContext
            }
            lastBitmapFingerprint = fingerprint
            val workingBitmap = frame.selectionRect?.let { frame.bitmap.cropFrom(it) } ?: frame.bitmap
            val offsetX = frame.selectionRect?.left ?: 0
            val offsetY = frame.selectionRect?.top ?: 0

            try {
                val recognizedBlocks = ocrEngine.recognize(workingBitmap).map { block ->
                    if (offsetX == 0 && offsetY == 0) {
                        block
                    } else {
                        block.copy(
                            boundingBox = Rect(block.boundingBox).apply {
                                offset(offsetX, offsetY)
                            },
                        )
                    }
                }.filter { block ->
                    // (1) Filtra fora da area util: status bar / URL bar / nav bar.
                    val bmpHeight = frame.bitmap.height
                    val topCutoff = (bmpHeight * 0.07f).toInt()
                    val bottomCutoff = (bmpHeight * 0.96f).toInt()
                    val insideArea = block.boundingBox.top >= topCutoff &&
                        block.boundingBox.bottom <= bottomCutoff
                    if (!insideArea) return@filter false
                    // (2) Descarta blocos majoritariamente numericos (timestamps, badges).
                    val text = block.text.trim()
                    val digits = text.count { it.isDigit() }
                    val letters = text.count { it.isLetter() }
                    if (digits > letters) return@filter false
                    true
                }.let { filtered ->
                    // (3) Agrupa fragmentos de OCR em balões inteiros antes de traduzir.
                    // Sem isso, ML Kit retorna cada linha como bloco separado e traduzimos
                    // pedaços incoerentes ("YOU DIDN'T" → "Tim lá!"). Gap configuravel
                    // pelo usuario via SettingsCard.
                    BubbleClusterer.cluster(filtered, gap = currentClusterGap)
                }.filter { merged ->
                    // (4) Apos o merge, requer pelo menos 6 chars (filtra balão minúsculo).
                    merged.text.trim().length >= 6
                }
                // Assinatura: texto + posicao (em bins de 50px) detecta scroll.
                val ocrSignature = recognizedBlocks.joinToString("|") { b ->
                    "${b.text.trim()}@${b.boundingBox.left / 50}_${b.boundingBox.top / 50}"
                }
                val sameAsBefore = ocrSignature == lastOcrSignature && ocrSignature.isNotBlank()
                val isContinuous = currentOverlayState.continuousEnabled
                if (sameAsBefore) {
                    // Mesma tela, nada para redesenhar — apenas tira o loading.
                    withContext(Dispatchers.Main) {
                        updateOverlayState { copy(isLoading = false) }
                    }
                    return@withContext
                }
                lastOcrSignature = ocrSignature
                val translatedBlocks = container.translationEngine.translateBlocks(recognizedBlocks)
                    .filter { it.translatedText.isNotBlank() && it.translatedText != it.sourceText }
                    .map { block ->
                        val color = sampleCoverColor(frame.bitmap, block.boundingBox)
                        if (color == null) block else block.copy(coverColor = color)
                    }
                withContext(Dispatchers.Main) {
                    updateOverlayState {
                        // Em auto modo, se a nova captura nao detectou nada, mantem os
                        // blocos anteriores ate detectar texto novo de verdade.
                        val nextBlocks = if (translatedBlocks.isEmpty() && isContinuous) {
                            this.translatedBlocks
                        } else {
                            translatedBlocks
                        }
                        copy(
                            translatedBlocks = nextBlocks,
                            statusMessage = if (translatedBlocks.isEmpty()) {
                                "Nenhum texto detectado para traduzir."
                            } else {
                                "Traducao pronta."
                            },
                            isLoading = false,
                        )
                    }
                    scheduleAutoClear()
                    container.sessionStatusRepository.update {
                        it.copy(
                            serviceRunning = true,
                            captureActive = true,
                            partialSelection = frame.selectionRect != null,
                            lastTranslationCount = translatedBlocks.size,
                            statusMessage = if (translatedBlocks.isEmpty()) {
                                "Sem texto nessa captura. Tente outra tela."
                            } else {
                                "${translatedBlocks.size} blocos traduzidos."
                            },
                        )
                    }
                }
            } catch (error: kotlinx.coroutines.CancellationException) {
                // Cancelamento normal (collectLatest cancela frame anterior quando chega novo).
                throw error
            } catch (error: Throwable) {
                Log.e(TAG, "translation pipeline failed", error)
                withContext(Dispatchers.Main) {
                    container.analyticsTracker.track(AnalyticsEvent.TranslationError)
                    container.analyticsTracker.recordNonFatal("translation_pipeline_failed", error)
                    updateOverlayState {
                        copy(
                            statusMessage = "Falha ao traduzir: ${error.javaClass.simpleName} ${error.message ?: ""}".take(180),
                            isLoading = false,
                        )
                    }
                }
            } finally {
                if (workingBitmap !== frame.bitmap) {
                    workingBitmap.recycle()
                }
                frame.bitmap.recycle()
            }
        }
    }

    private fun updateOverlayState(transform: OverlayState.() -> OverlayState) {
        currentOverlayState = currentOverlayState.transform()
        overlayWindowManager.updateState(currentOverlayState)
    }

    /**
     * Hash visual rapido de um bitmap baseado em 16 amostras (4x4 grid) de luminancia.
     * Empacota em um Long com 4 bits por amostra (4 niveis de luminancia). Tolera
     * pequenas variacoes de compressao mas detecta mudancas reais como scroll.
     * Retorna 0 se o bitmap estiver invalido (sentinel; ignorado pelo caller).
     */
    private fun computeBitmapFingerprint(bitmap: Bitmap): Long {
        if (bitmap.isRecycled) return 0L
        val w = bitmap.width
        val h = bitmap.height
        if (w <= 0 || h <= 0) return 0L
        var hash = 0L
        var index = 0
        for (gy in 0 until 4) {
            for (gx in 0 until 4) {
                val px = ((gx + 0.5f) / 4f * w).toInt().coerceIn(0, w - 1)
                val py = ((gy + 0.5f) / 4f * h).toInt().coerceIn(0, h - 1)
                val pixel = bitmap.getPixel(px, py)
                val lum = (
                    0.2126f * android.graphics.Color.red(pixel) +
                        0.7152f * android.graphics.Color.green(pixel) +
                        0.0722f * android.graphics.Color.blue(pixel)
                    ) / 255f
                // 4 niveis (0..3): tolera +/- 64 em RGB sem mudar o hash.
                val bucket = (lum * 4f).toInt().coerceIn(0, 3).toLong()
                hash = hash or (bucket shl (index * 2))
                index++
            }
        }
        return hash
    }

    /**
     * Amostra a cor mediana das bordas externas do [bbox] no [bitmap]. Usada para
     * pintar a caixa de cobertura na cor do balao (em vez de branco fixo). Retorna null
     * se o bbox e o entorno estiverem fora do bitmap.
     */
    private fun sampleCoverColor(bitmap: Bitmap, bbox: Rect): Int? {
        if (bitmap.isRecycled) return null
        val w = bitmap.width
        val h = bitmap.height
        if (bbox.width() <= 0 || bbox.height() <= 0) return null
        // Faixa de pixels logo fora do bbox (margem 6 px) — onde fica o fundo do balao.
        val margin = 6
        val samples = mutableListOf<Int>()
        fun add(x: Int, y: Int) {
            if (x in 0 until w && y in 0 until h) samples += bitmap.getPixel(x, y)
        }
        // 4 amostras por borda = 16 amostras.
        val left = (bbox.left - margin).coerceAtLeast(0)
        val right = (bbox.right + margin).coerceAtMost(w - 1)
        val top = (bbox.top - margin).coerceAtLeast(0)
        val bottom = (bbox.bottom + margin).coerceAtMost(h - 1)
        for (i in 1..4) {
            val fx = bbox.left + (bbox.width() * i / 5)
            val fy = bbox.top + (bbox.height() * i / 5)
            add(fx, top)
            add(fx, bottom)
            add(left, fy)
            add(right, fy)
        }
        if (samples.isEmpty()) return null
        // Mediana por canal e robusta contra um pixel anomalo (ex: borda do desenho).
        val rs = samples.map { android.graphics.Color.red(it) }.sorted()
        val gs = samples.map { android.graphics.Color.green(it) }.sorted()
        val bs = samples.map { android.graphics.Color.blue(it) }.sorted()
        val mid = samples.size / 2
        return android.graphics.Color.rgb(rs[mid], gs[mid], bs[mid])
    }

    private fun Bitmap.cropFrom(sourceRect: Rect): Bitmap {
        val safeRect = Rect(
            sourceRect.left.coerceIn(0, width - 1),
            sourceRect.top.coerceIn(0, height - 1),
            sourceRect.right.coerceIn(sourceRect.left + 1, width),
            sourceRect.bottom.coerceIn(sourceRect.top + 1, height),
        )
        return Bitmap.createBitmap(
            this,
            safeRect.left,
            safeRect.top,
            safeRect.width(),
            safeRect.height(),
        )
    }

    private fun startForegroundCompat() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIFICATION_ID,
                buildNotification(),
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION,
            )
        } else {
            startForeground(NOTIFICATION_ID, buildNotification())
        }
    }

    private fun buildNotification(): Notification {
        val openMain = android.app.PendingIntent.getActivity(
            this,
            0,
            android.content.Intent(this, br.com.tradutela.ui.MainActivity::class.java).apply {
                addFlags(android.content.Intent.FLAG_ACTIVITY_SINGLE_TOP)
            },
            android.app.PendingIntent.FLAG_UPDATE_CURRENT or android.app.PendingIntent.FLAG_IMMUTABLE,
        )
        val fullScreen = pendingServiceAction(ACTION_NOTIF_FULL_SCREEN, 1)
        val select = pendingServiceAction(ACTION_NOTIF_SELECT, 2)
        val auto = pendingServiceAction(ACTION_NOTIF_TOGGLE_AUTO, 3)
        val stop = pendingServiceAction(ACTION_STOP, 4)
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle(getString(R.string.notification_title))
            .setContentText(getString(R.string.notification_text))
            .setSmallIcon(android.R.drawable.ic_menu_upload)
            .setOngoing(true)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(openMain)
            .addAction(android.R.drawable.ic_menu_view, "Tela inteira", fullScreen)
            .addAction(android.R.drawable.ic_menu_crop, "Selecionar", select)
            .addAction(android.R.drawable.ic_menu_rotate, "Auto", auto)
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, "Encerrar", stop)
            .build()
    }

    private fun pendingServiceAction(action: String, requestCode: Int): android.app.PendingIntent {
        val intent = android.content.Intent(this, TranslatorOverlayService::class.java).apply {
            this.action = action
        }
        return android.app.PendingIntent.getService(
            this,
            requestCode,
            intent,
            android.app.PendingIntent.FLAG_UPDATE_CURRENT or android.app.PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = getSystemService<NotificationManager>() ?: return
        val channel = NotificationChannel(
            CHANNEL_ID,
            getString(R.string.notification_channel_name),
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = getString(R.string.notification_channel_description)
            setShowBadge(false)
            setSound(null, null)
            enableVibration(false)
        }
        manager.createNotificationChannel(channel)
    }

    companion object {
        private const val TAG = "TraduTelaService"
        private const val CHANNEL_ID = "tradutela_active"
        private const val NOTIFICATION_ID = 2001
        private const val AUTO_CLEAR_MS = 8_000L
        private const val ACTION_START = "br.com.tradutela.action.START"
        private const val ACTION_STOP = "br.com.tradutela.action.STOP"
        private const val ACTION_UPDATE_INTERVAL = "br.com.tradutela.action.UPDATE_INTERVAL"
        private const val ACTION_NOTIF_FULL_SCREEN = "br.com.tradutela.action.NOTIF_FULL_SCREEN"
        private const val ACTION_NOTIF_SELECT = "br.com.tradutela.action.NOTIF_SELECT"
        private const val ACTION_NOTIF_TOGGLE_AUTO = "br.com.tradutela.action.NOTIF_TOGGLE_AUTO"
        private const val EXTRA_CONSENT = "extra_consent"
        private const val EXTRA_REFRESH_INTERVAL_MS = "extra_refresh_interval_ms"

        fun startSession(
            context: Context,
            consent: ScreenCaptureConsent,
            refreshIntervalMs: Long,
        ) {
            val intent = Intent(context, TranslatorOverlayService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_CONSENT, consent)
                putExtra(EXTRA_REFRESH_INTERVAL_MS, refreshIntervalMs)
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun stopSession(context: Context) {
            context.startService(
                Intent(context, TranslatorOverlayService::class.java).apply {
                    action = ACTION_STOP
                },
            )
        }

        fun updateRefreshInterval(context: Context, refreshIntervalMs: Long) {
            context.startService(
                Intent(context, TranslatorOverlayService::class.java).apply {
                    action = ACTION_UPDATE_INTERVAL
                    putExtra(EXTRA_REFRESH_INTERVAL_MS, refreshIntervalMs)
                },
            )
        }
    }
}

private inline fun <reified T> Intent.parcelableExtraCompat(key: String): T? {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        getParcelableExtra(key, T::class.java)
    } else {
        @Suppress("DEPRECATION")
        getParcelableExtra(key)
    }
}
