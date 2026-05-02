package br.com.tradutela.ui

import android.content.Intent
import android.media.projection.MediaProjectionManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import br.com.tradutela.BuildConfig
import br.com.tradutela.model.ScreenCaptureConsent
import br.com.tradutela.service.TranslatorOverlayService

/**
 * Activity transparente dedicada apenas a colher o consent do MediaProjection.
 * Evita prender a MainActivity em estado de "esperando resultado" e simplifica
 * o fluxo: o usuario aceita -> servico inicia -> activity se remove dos recents.
 *
 * Inspirado no padrao do Bubble Translate (com.niven.translate.RecordPermissionActivity).
 */
class RecordPermissionActivity : ComponentActivity() {

    private val captureLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        val data = result.data
        if (result.resultCode == RESULT_OK && data != null) {
            val refreshIntervalMs = intent.getLongExtra(
                EXTRA_REFRESH_INTERVAL_MS,
                BuildConfig.FREE_REFRESH_INTERVAL_MS,
            )
            TranslatorOverlayService.startSession(
                context = this,
                consent = ScreenCaptureConsent(result.resultCode, data),
                refreshIntervalMs = refreshIntervalMs,
            )
        }
        finish()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val projectionManager = getSystemService(MediaProjectionManager::class.java)
        if (projectionManager == null) {
            finish()
            return
        }
        runCatching {
            captureLauncher.launch(projectionManager.createScreenCaptureIntent())
        }.onFailure {
            finish()
        }
    }

    companion object {
        private const val EXTRA_REFRESH_INTERVAL_MS = "extra_refresh_interval_ms"

        fun newIntent(
            context: android.content.Context,
            refreshIntervalMs: Long,
        ): Intent = Intent(context, RecordPermissionActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            putExtra(EXTRA_REFRESH_INTERVAL_MS, refreshIntervalMs)
        }
    }
}
