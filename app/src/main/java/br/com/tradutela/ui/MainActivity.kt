package br.com.tradutela.ui

import android.Manifest
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import br.com.tradutela.TraduTelaApp
import br.com.tradutela.service.TranslatorOverlayService
import br.com.tradutela.ui.theme.TraduTelaTheme

class MainActivity : ComponentActivity() {
    private val viewModel by viewModels<MainViewModel>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContent {
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            var overlayGranted by remember { mutableStateOf(canDrawOverlays()) }
            var notificationGranted by remember { mutableStateOf(hasNotificationPermission()) }
            var batteryUnrestricted by remember { mutableStateOf(isBatteryUnrestricted()) }
            var showConsentGuide by remember { mutableStateOf(false) }

            val notificationLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.RequestPermission(),
            ) { granted ->
                notificationGranted = granted
                if (granted) {
                    viewModel.trackNotificationPermissionGranted()
                }
            }

            DisposableEffect(Unit) {
                val observer = LifecycleEventObserver { _, event ->
                    if (event == Lifecycle.Event.ON_RESUME) {
                        val nowGranted = canDrawOverlays()
                        if (nowGranted && !overlayGranted) {
                            viewModel.trackOverlayPermissionGranted()
                        }
                        overlayGranted = nowGranted
                        notificationGranted = hasNotificationPermission()
                        batteryUnrestricted = isBatteryUnrestricted()
                        viewModel.refreshModels()
                        viewModel.refreshBilling()
                    }
                }
                lifecycle.addObserver(observer)
                onDispose { lifecycle.removeObserver(observer) }
            }

            TraduTelaTheme {
                MainScreen(
                    state = uiState,
                    overlayGranted = overlayGranted,
                    notificationGranted = notificationGranted,
                    batteryUnrestricted = batteryUnrestricted,
                    onAcceptOnboarding = viewModel::acceptOnboarding,
                    onAcceptTutorial = viewModel::acceptTutorial,
                    onToggleAnalytics = viewModel::setAnalyticsEnabled,
                    onRefreshIntervalChange = viewModel::setRefreshInterval,
                    onBubbleClusterGapChange = viewModel::setBubbleClusterGap,
                    onReplayTutorial = viewModel::replayTutorial,
                    onDownloadModel = viewModel::downloadModel,
                    onDeleteModel = viewModel::deleteModel,
                    onRestorePurchase = viewModel::restorePurchases,
                    onRunQuickEnglishTest = viewModel::runQuickEnglishTest,
                    onDismissMessage = viewModel::consumeMessage,
                    onRequestOverlayPermission = { requestOverlayPermission() },
                    onRequestNotificationPermission = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                    },
                    onRequestBatteryWhitelist = { requestBatteryWhitelist() },
                    onStartTranslationSession = {
                        when {
                            !overlayGranted -> requestOverlayPermission()
                            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !notificationGranted ->
                                notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            !batteryUnrestricted -> requestBatteryWhitelist()
                            else -> showConsentGuide = true
                        }
                    },
                    onStopTranslationSession = {
                        TranslatorOverlayService.stopSession(this)
                    },
                    onBuyPro = {
                        viewModel.trackPaywallView()
                        (application as TraduTelaApp).container.entitlementRepository.launchPurchase(this)
                    },
                )

                if (showConsentGuide) {
                    ConsentGuideDialog(
                        onContinue = {
                            showConsentGuide = false
                            startActivity(
                                RecordPermissionActivity.newIntent(
                                    context = this@MainActivity,
                                    refreshIntervalMs = uiState.settings.refreshIntervalMs,
                                ),
                            )
                        },
                        onCancel = { showConsentGuide = false },
                    )
                }
            }
        }
    }

    @Composable
    private fun ConsentGuideDialog(onContinue: () -> Unit, onCancel: () -> Unit) {
        AlertDialog(
            onDismissRequest = onCancel,
            confirmButton = { TextButton(onClick = onContinue) { Text("Entendi, continuar") } },
            dismissButton = { TextButton(onClick = onCancel) { Text("Cancelar") } },
            title = { Text("Atencao: escolha 'Tela inteira'") },
            text = {
                androidx.compose.foundation.layout.Column {
                    Text(
                        text = "No proximo dialogo do sistema, no menu suspenso 'Compartilhar um app', troque para:",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = "→ Compartilhar a tela inteira",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = "Se voce deixar 'Compartilhar um app', a captura morre assim que voce sai do TraduTela. Esse e o motivo da bolha sumir em segundos.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            },
        )
    }

    private fun requestOverlayPermission() {
        startActivity(
            Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:$packageName"),
            ),
        )
    }

    @Suppress("BatteryLife")
    private fun requestBatteryWhitelist() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) return
        val intent = Intent(
            Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
            Uri.parse("package:$packageName"),
        )
        runCatching { startActivity(intent) }.onFailure {
            // Alguns OEMs nao permitem o intent direto; abre a pagina de bateria do app
            startActivity(
                Intent(
                    Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS,
                ),
            )
        }
    }

    private fun isBatteryUnrestricted(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) return true
        val pm = getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return true
        return pm.isIgnoringBatteryOptimizations(packageName)
    }

    private fun canDrawOverlays(): Boolean = Settings.canDrawOverlays(this)

    private fun hasNotificationPermission(): Boolean {
        return Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == android.content.pm.PackageManager.PERMISSION_GRANTED
    }
}
