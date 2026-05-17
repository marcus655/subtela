package br.com.tradutela.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import br.com.tradutela.BuildConfig
import br.com.tradutela.model.ModelCatalogEntry
import br.com.tradutela.util.FreemiumPolicy
import kotlin.math.roundToInt
import kotlin.math.roundToLong
import kotlinx.coroutines.launch

@Composable
fun MainScreen(
    state: MainUiState,
    overlayGranted: Boolean,
    notificationGranted: Boolean,
    batteryUnrestricted: Boolean,
    onAcceptOnboarding: () -> Unit,
    onAcceptTutorial: () -> Unit,
    onToggleAnalytics: (Boolean) -> Unit,
    onRefreshIntervalChange: (Long) -> Unit,
    onBubbleClusterGapChange: (Int) -> Unit,
    onReplayTutorial: () -> Unit,
    onDownloadModel: (String) -> Unit,
    onDeleteModel: (String) -> Unit,
    onRestorePurchase: () -> Unit,
    onRunQuickEnglishTest: () -> Unit,
    onDismissMessage: () -> Unit,
    onRequestOverlayPermission: () -> Unit,
    onRequestNotificationPermission: () -> Unit,
    onRequestBatteryWhitelist: () -> Unit,
    onStartTranslationSession: () -> Unit,
    onStopTranslationSession: () -> Unit,
    onBuyPro: () -> Unit,
) {
    val snackbarHostState = remember { SnackbarHostState() }
    val refreshSeconds = state.settings.refreshIntervalMs / 1000f

    LaunchedEffect(state.transientMessage) {
        val message = state.transientMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message)
        onDismissMessage()
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        containerColor = MaterialTheme.colorScheme.background,
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            HeaderBand(
                sessionStatus = state.session.statusMessage,
                remainingCycles = state.usage.remainingCycles,
                isPro = state.entitlement.isPro,
            )

            if (!state.settings.onboardingCompleted) {
                OnboardingCard(onAcceptOnboarding)
            }

            PermissionCard(
                overlayGranted = overlayGranted,
                notificationGranted = notificationGranted,
                batteryUnrestricted = batteryUnrestricted,
                onRequestOverlayPermission = onRequestOverlayPermission,
                onRequestNotificationPermission = onRequestNotificationPermission,
                onRequestBatteryWhitelist = onRequestBatteryWhitelist,
            )

            HowToUseCard()

            SessionCard(
                state = state,
                allReady = overlayGranted && notificationGranted && batteryUnrestricted,
                onStartTranslationSession = onStartTranslationSession,
                onStopTranslationSession = onStopTranslationSession,
                onBuyPro = onBuyPro,
                onRestorePurchase = onRestorePurchase,
                onRunQuickEnglishTest = onRunQuickEnglishTest,
            )

            SettingsCard(
                state = state,
                refreshSeconds = refreshSeconds,
                onToggleAnalytics = onToggleAnalytics,
                onRefreshIntervalChange = onRefreshIntervalChange,
                onBubbleClusterGapChange = onBubbleClusterGapChange,
                onReplayTutorial = onReplayTutorial,
            )

            ModelsCard(
                modelCatalog = state.modelCatalog,
                busyModels = state.busyModels,
                onDownloadModel = onDownloadModel,
                onDeleteModel = onDeleteModel,
            )
        }

        if (state.settings.onboardingCompleted && !state.settings.tutorialCompleted) {
            TutorialDialog(onDone = onAcceptTutorial)
        }
    }
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun TutorialDialog(onDone: () -> Unit) {
    val pages = remember {
        listOf(
            TutorialPage(
                title = "Tela inteira",
                body = "Toque na bolha TR e depois em \"Tela inteira\" pra capturar a pagina toda. Bom pra ler de uma vez.",
            ),
            TutorialPage(
                title = "Selecionar area",
                body = "Desenhe um retangulo em volta de um trecho. Bom quando voce so quer um pedaço especifico.",
            ),
            TutorialPage(
                title = "Tocar pra traduzir",
                body = "O mais cirurgico: ative o modo, toque num balao, ele traduz so aquele. Sem precisar arrastar.",
            ),
            TutorialPage(
                title = "Auto",
                body = "Ligado, captura sozinho a cada segundo. Segue seu scroll. Bom pra leitura corrida.",
            ),
        )
    }
    val pagerState = rememberPagerState(pageCount = { pages.size })
    val coroutineScope = rememberCoroutineScope()
    val isLast = pagerState.currentPage == pages.size - 1

    AlertDialog(
        onDismissRequest = onDone,
        title = { Text("Conheça os 4 modos") },
        text = {
            Column {
                HorizontalPager(state = pagerState) { index ->
                    val page = pages[index]
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                    ) {
                        Text(
                            text = page.title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(text = page.body)
                    }
                }
                Spacer(Modifier.height(16.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                ) {
                    pages.indices.forEach { i ->
                        val active = i == pagerState.currentPage
                        Box(
                            modifier = Modifier
                                .padding(4.dp)
                                .height(8.dp)
                                .width(8.dp)
                                .background(
                                    color = if (active) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.outlineVariant
                                    },
                                    shape = CircleShape,
                                ),
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (isLast) {
                        onDone()
                    } else {
                        coroutineScope.launch {
                            pagerState.animateScrollToPage(pagerState.currentPage + 1)
                        }
                    }
                },
            ) {
                Text(if (isLast) "Pronto" else "Próximo")
            }
        },
        dismissButton = {
            TextButton(onClick = onDone) { Text("Pular") }
        },
    )
}

private data class TutorialPage(val title: String, val body: String)

@Composable
private fun HowToUseCard() {
    SectionCard(
        title = "Como testar agora",
        icon = { Icon(Icons.Outlined.Info, contentDescription = null) },
    ) {
        Text("1. Toque em Ativar bolha e aceite a captura da tela.")
        Text("2. Abra um app ou site com texto em ingles.")
        Text("3. Toque na bolha TR e depois em Tela inteira.")
        Text("4. Se nada aparecer, rode o teste rapido abaixo para preparar Ingles + Portugues base.")
    }
}

@Composable
private fun HeaderBand(sessionStatus: String, remainingCycles: Int, isPro: Boolean) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = Color.Transparent,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    brush = Brush.linearGradient(
                        colors = listOf(Color(0xFF0F172A), Color(0xFF164E63), Color(0xFF1D4ED8)),
                    ),
                    shape = RoundedCornerShape(8.dp),
                )
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.Translate, contentDescription = null, tint = Color.White)
                Spacer(Modifier.width(10.dp))
                Text(
                    text = "Subtela",
                    style = MaterialTheme.typography.headlineSmall,
                    color = Color.White,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            Text(
                text = "Tradutor de tela local para brasileiros, sem backend e sem empurrar custo fixo para voce.",
                color = Color(0xFFE2E8F0),
                style = MaterialTheme.typography.bodyLarge,
            )
            Text(
                text = sessionStatus,
                color = Color.White,
                style = MaterialTheme.typography.bodyMedium,
            )
            Text(
                text = if (isPro) {
                    "Pro ativo. Auto continuo sem limite."
                } else {
                    "Gratis hoje: $remainingCycles ciclos de auto restantes."
                },
                color = Color(0xFFFDE68A),
                style = MaterialTheme.typography.labelLarge,
            )
        }
    }
}

@Composable
private fun OnboardingCard(onAccept: () -> Unit) {
    SectionCard(
        title = "Privacidade e consentimento",
        icon = { Icon(Icons.Outlined.Security, contentDescription = null) },
    ) {
        Text("O app processa a tela no aparelho e nao envia texto nem screenshot para servidor.")
        Spacer(Modifier.height(12.dp))
        Text("Antes de usar, voce concede permissao para bolha flutuante e captura da tela so durante a sessao ativa.")
        Spacer(Modifier.height(16.dp))
        Button(onClick = onAccept) {
            Text("Entendi e quero continuar")
        }
    }
}

@Composable
private fun PermissionCard(
    overlayGranted: Boolean,
    notificationGranted: Boolean,
    batteryUnrestricted: Boolean,
    onRequestOverlayPermission: () -> Unit,
    onRequestNotificationPermission: () -> Unit,
    onRequestBatteryWhitelist: () -> Unit,
) {
    val pending = listOf(overlayGranted, notificationGranted, batteryUnrestricted).count { !it }
    SectionCard(
        title = if (pending == 0) "Permissoes" else "Otimizacoes recomendadas ($pending pendente${if (pending == 1) "" else "s"})",
        icon = { Icon(Icons.Outlined.Bolt, contentDescription = null) },
    ) {
        if (pending > 0) {
            Text(
                text = "Sem essas permissoes o sistema mata o servico em segundos. Libere todas antes de ativar a bolha.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(10.dp))
        }
        PermissionRow(
            label = "Bolha sobre outros apps",
            description = "Necessario para a bolha aparecer em cima do leitor.",
            granted = overlayGranted,
            buttonLabel = if (overlayGranted) "Liberado" else "Liberar",
            onClick = onRequestOverlayPermission,
        )
        HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp))
        PermissionRow(
            label = "Notificacoes do servico",
            description = "O Android exige que o servico mostre notificacao enquanto roda.",
            granted = notificationGranted,
            buttonLabel = if (notificationGranted) "Liberado" else "Permitir",
            onClick = onRequestNotificationPermission,
        )
        HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp))
        PermissionRow(
            label = "Bateria sem restricao",
            description = "Sem isso o MIUI/HyperOS mata a bolha em poucos segundos.",
            granted = batteryUnrestricted,
            buttonLabel = if (batteryUnrestricted) "Liberado" else "Liberar",
            onClick = onRequestBatteryWhitelist,
        )
    }
}

@Composable
private fun PermissionRow(
    label: String,
    description: String,
    granted: Boolean,
    buttonLabel: String,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.titleMedium)
            Text(
                text = if (granted) "Pronto para uso." else description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.width(12.dp))
        OutlinedButton(onClick = onClick) {
            Text(buttonLabel)
        }
    }
}

@Composable
@OptIn(ExperimentalLayoutApi::class)
private fun SessionCard(
    state: MainUiState,
    allReady: Boolean,
    onStartTranslationSession: () -> Unit,
    onStopTranslationSession: () -> Unit,
    onBuyPro: () -> Unit,
    onRestorePurchase: () -> Unit,
    onRunQuickEnglishTest: () -> Unit,
) {
    SectionCard(
        title = "Sessao",
        icon = { Icon(Icons.Outlined.Translate, contentDescription = null) },
    ) {
        Text("Servico: ${if (state.session.serviceRunning) "ativo" else "parado"}")
        Text("Captura: ${if (state.session.captureActive) "ligada" else "desligada"}")
        Text("Modo continuo: ${if (state.session.continuousMode) "ativo" else "pausado"}")
        Text("Ultima traducao: ${state.session.lastTranslationCount} blocos")
        Spacer(Modifier.height(14.dp))
        if (!allReady) {
            Text(
                text = "Libere todas as otimizacoes acima para ativar a bolha.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
            Spacer(Modifier.height(8.dp))
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(onClick = onStartTranslationSession, enabled = allReady) {
                Text("Ativar bolha")
            }
            OutlinedButton(onClick = onRunQuickEnglishTest) {
                Text("Teste ingles -> PT")
            }
            OutlinedButton(onClick = onStopTranslationSession) {
                Text("Encerrar servico")
            }
            OutlinedButton(onClick = onRestorePurchase) {
                Text("Restaurar compra")
            }
        }
        Spacer(Modifier.height(14.dp))
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(8.dp),
                )
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = if (state.entitlement.isPro) "Conta com Pro ativo" else "Plano gratis ativo",
                style = MaterialTheme.typography.titleMedium,
            )
            Text(
                text = if (state.entitlement.isPro) {
                    "Auto continuo sem limite, ajuste fino de refresh e sem travas de uso."
                } else {
                    "Gratis: bolha, parcial, tela inteira e ${BuildConfig.FREE_AUTO_CYCLE_DURATION_MS / 60000} min de auto por dia."
                },
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (!state.entitlement.isPro) {
                Button(onClick = onBuyPro) {
                    Text(
                        state.entitlement.productDetails?.oneTimePurchaseOfferDetails?.formattedPrice
                            ?.let { "Liberar Pro por $it" }
                            ?: "Liberar Pro",
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingsCard(
    state: MainUiState,
    refreshSeconds: Float,
    onToggleAnalytics: (Boolean) -> Unit,
    onRefreshIntervalChange: (Long) -> Unit,
    onBubbleClusterGapChange: (Int) -> Unit,
    onReplayTutorial: () -> Unit,
) {
    SectionCard(
        title = "Ajustes",
        icon = { Icon(Icons.Outlined.Bolt, contentDescription = null) },
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Metricas anonimas")
                Text(
                    "Eventos basicos, sem guardar texto da tela.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Switch(
                checked = state.settings.analyticsEnabled,
                onCheckedChange = onToggleAnalytics,
            )
        }
        Spacer(Modifier.height(18.dp))
        Text(
            text = if (state.entitlement.isPro) {
                "Intervalo de atualizacao: ${"%.1f".format(refreshSeconds)}s"
            } else {
                "Intervalo gratis: ${"%.1f".format(refreshSeconds)}s (minimo ${BuildConfig.FREE_REFRESH_INTERVAL_MS / 1000f}s)"
            },
            style = MaterialTheme.typography.titleMedium,
        )
        Slider(
            value = refreshSeconds,
            onValueChange = { seconds ->
                onRefreshIntervalChange(
                    FreemiumPolicy.clampRefreshInterval(
                        requestedMs = (seconds * 1000f).roundToLong(),
                        isPro = state.entitlement.isPro,
                    ),
                )
            },
            valueRange = if (state.entitlement.isPro) 0.8f..2.5f else 1.5f..2.5f,
        )
        Spacer(Modifier.height(18.dp))
        Text(
            text = "Agrupamento de balão: ${state.settings.bubbleClusterGapPx}px",
            style = MaterialTheme.typography.titleMedium,
        )
        Text(
            text = "Diminua se balões diferentes estão se fundindo. Aumente se linhas do mesmo balão estão saindo separadas.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Slider(
            value = state.settings.bubbleClusterGapPx.toFloat(),
            onValueChange = { onBubbleClusterGapChange(it.roundToInt()) },
            valueRange = 20f..80f,
            steps = 11, // 5px de passo entre 20 e 80
        )
        Spacer(Modifier.height(8.dp))
        OutlinedButton(onClick = onReplayTutorial) {
            Text("Ver tutorial dos modos")
        }
    }
}

@Composable
@OptIn(ExperimentalLayoutApi::class)
private fun ModelsCard(
    modelCatalog: List<ModelCatalogEntry>,
    busyModels: Set<String>,
    onDownloadModel: (String) -> Unit,
    onDeleteModel: (String) -> Unit,
) {
    SectionCard(
        title = "Modelos offline",
        icon = { Icon(Icons.Outlined.Language, contentDescription = null) },
    ) {
        Text(
            "Para ingles -> portugues funcionar offline, deixe Portugues base e Ingles preparados. Os outros idiomas podem entrar depois.",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(16.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            modelCatalog.forEach { entry: ModelCatalogEntry ->
                val busy = busyModels.contains(entry.model.languageTag)
                FilterChip(
                    selected = entry.downloaded,
                    enabled = !busy,
                    onClick = {
                        if (entry.downloaded && entry.model.languageTag != "en") {
                            onDeleteModel(entry.model.languageTag)
                        } else if (!entry.downloaded) {
                            onDownloadModel(entry.model.languageTag)
                        }
                    },
                    label = {
                        Text(
                            when {
                                busy -> "${entry.model.displayName}..."
                                entry.downloaded -> "${entry.model.displayName} pronto"
                                else -> "Baixar ${entry.model.displayName}"
                            },
                        )
                    },
                )
            }
        }
    }
}

@Composable
private fun SectionCard(
    title: String,
    icon: @Composable () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(8.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            content = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    icon()
                    Spacer(Modifier.width(10.dp))
                    Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                }
                content()
            },
        )
    }
}
