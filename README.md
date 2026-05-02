<div align="center">

<img src="docs/images/banner.svg" alt="Subtela banner" width="100%"/>

# 🌐 Subtela

**Tradução de tela em tempo real, 100% offline, pra manhwa, manga e qualquer app Android.**

[![Android](https://img.shields.io/badge/Android-26%2B-3DDC84?style=for-the-badge&logo=android&logoColor=white)](https://developer.android.com/)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.0-7F52FF?style=for-the-badge&logo=kotlin&logoColor=white)](https://kotlinlang.org/)
[![Compose](https://img.shields.io/badge/Jetpack_Compose-UI-4285F4?style=for-the-badge&logo=jetpackcompose&logoColor=white)](https://developer.android.com/jetpack/compose)
[![ML Kit](https://img.shields.io/badge/ML_Kit-on--device-FF6F00?style=for-the-badge&logo=google&logoColor=white)](https://developers.google.com/ml-kit)
[![Tests](https://img.shields.io/badge/tests-31_passing-22C55E?style=for-the-badge&logo=junit5&logoColor=white)](#-testes)
[![License](https://img.shields.io/badge/license-private--mvp-64748B?style=for-the-badge)](#-licença)

[📲 Baixar APK](#-baixar-no-celular-1-toque) · [✨ Funcionalidades](#-o-que-o-app-faz) · [🛠 Como foi construído](#-como-o-projeto-foi-criado-passo-a-passo) · [🔧 Rodar local](#-rodar-o-projeto-localmente) · [🧪 Testes](#-testes)

</div>

---

## 📲 Baixar no celular (1 toque)

> O APK não fica no repositório (Git odeia binários grandes). Ele vai pra **GitHub Releases**, e a página de release é otimizada pra abrir no celular.

| Passo | O que fazer |
|:-----:|-------------|
| 1️⃣ | Abra **este repositório no navegador do celular**. |
| 2️⃣ | Toque em **Releases** (lateral direita) ou no link `https://github.com/<seu-usuario>/subtela/releases/latest`. |
| 3️⃣ | Toque em **`Subtela-debug.apk`** → o Android baixa direto. |
| 4️⃣ | Toque na notificação "Download concluído" → **Instalar**. |
| 5️⃣ | Se aparecer "Fontes desconhecidas", autorize só uma vez. |

> ⚠️ **Atenção crítica:** quando o sistema perguntar "Compartilhar um app / Tela inteira", **escolha "Tela inteira"**. Em "Compartilhar um app", a captura morre quando você sai do Subtela e a bolha some em segundos. O próprio app já avisa isso num diálogo antes do prompt do sistema.

<details>
<summary>📱 <b>Quer um QR code pra escanear com o celular?</b></summary>

Gere um QR apontando pra `https://github.com/<seu-usuario>/subtela/releases/latest` em qualquer site (qrcode.com, qr-code-generator.com). Cole o PNG aqui em `docs/images/qr-download.png` e ele aparece embaixo:

```markdown
<img src="docs/images/qr-download.png" width="220" alt="QR pra baixar Subtela"/>
```

</details>

---

## 🖼️ Em ação

<div align="center">

| Tradução in-place no AsuraScans | Notificação persistente | Tela principal |
|:---:|:---:|:---:|
| <img src="docs/images/02-traducao-em-acao.png" width="240"/> | <img src="docs/images/03-bolha-flutuante.png" width="240"/> | <img src="docs/images/01-tela-principal.png" width="240"/> |
| Texto original coberto, tradução PT-BR no mesmo balão | FGS estilo Bubble Translate | Onboarding + permissões + settings |

</div>

---

## ✨ O que o app faz

<table>
<tr>
<td width="50%" valign="top">

### 🫧 Bolha flutuante
Botão arrastável que fica em cima de qualquer app. Toca → traduz. Estilo Bubble Translate / Niven.

### 🎨 4 modos de tradução
1. **Auto contínuo** — re-OCR a cada `800 ms` (Pro)
2. **Manual 1-toque** — toca a bolha, traduz uma vez
3. **Tap-to-translate** — toca no balão específico
4. **Selecionar área** — desenha o retângulo

### 🌏 OCR multi-script
Latim · Chinês · Japonês · Coreano (ML Kit on-device)

### 🇧🇷 Tradução on-device → PT-BR
Modelos baixados uma vez, depois 100% offline.

</td>
<td width="50%" valign="top">

### 🎨 Cobertura colorida + blur
Amostra a cor mediana do balão, cobre o original com a mesma cor, blur nas bordas pra fingir inpaint.

### 🧠 Clusterização de balões
Junta linhas do mesmo balão antes de traduzir. Algoritmo do FrankYomik adaptado.

### ⚡ Anti-flicker
Fingerprint 4×4 de luminância: tela igual = pula OCR e mantém overlay anterior.

### 🆓 Freemium local
Grátis: 3 ciclos contínuos × 45s/dia · Pro: ilimitado.

### 🔒 Zero envio de dados
Texto da tela nunca sai do celular.

</td>
</tr>
</table>

---

## 🏗️ Arquitetura

<div align="center">
<img src="docs/images/fluxo.svg" alt="Pipeline Subtela" width="100%"/>
</div>

```mermaid
flowchart LR
    A[MainActivity Compose] -->|consent + permissões| B[RecordPermissionActivity]
    B -->|Intent token| C[TranslatorOverlayService FGS<br/>type=mediaProjection]
    C --> D[MediaProjectionCaptureSessionController]
    D -->|Bitmap a cada 800ms| E{fingerprint 4×4<br/>mudou?}
    E -- não --> C
    E -- sim --> F[ML Kit OCR multi-script]
    F --> G[Filtros: status bar, dígitos, blocos curtos]
    G --> H[BubbleClusterer<br/>gap 40px]
    H --> I[MlKitTranslationEngine<br/>+ LRU 512 + sanitize]
    I --> J[OverlayState]
    J --> K[OverlayWindowManager]
    K --> L[TranslationOverlayView<br/>cobertura colorida + blur]
    K --> M[SelectionOverlayView<br/>tap / drag-rect]
    K --> N[Bubble flutuante]
```

### 📂 Estrutura de pacotes

> O nome técnico do package Android (`br.com.tradutela`) ficou do nome anterior do projeto. É só uma string interna — a marca pública é **Subtela**. Renomear o package quebraria histórico de instalações; fica como dívida técnica leve.

```
br.com.tradutela
├── capture/      MediaProjection + ImageReader (com fix de use-after-close)
├── ocr/          ML Kit Text Recognition + BubbleClusterer
├── translation/  ML Kit Translate + LRU cache + sanitizeTranslation
├── overlay/      WindowManager bubble + selection view + cover view
├── service/      TranslatorOverlayService (Foreground tipado)
├── ui/           Compose: MainScreen, MainViewModel, RecordPermissionActivity
├── data/         DataStore Preferences repositories
├── billing/      Google Play Billing (entitlement local)
└── model/        AppSettings, OverlayState, RecognizedBlock, etc
```

---

## 🛠 Como o projeto foi criado (passo a passo)

> Esse projeto nasceu como "quero um Bubble Translate brasileiro grátis e que não quebre". Foi todo iterativo, guiado por bugs reais e pelas referências (Bubble Translate da Niven + FrankYomik do akitaonrails). Documento aqui exatamente como o sistema foi montado pra qualquer um conseguir reproduzir.

### Etapa 1 — Esqueleto Android nativo

| Decisão | Por quê |
|---------|---------|
| **Kotlin + Compose** | UI declarativa, menos boilerplate de XML |
| **DataStore Preferences** | Substituto moderno de SharedPreferences |
| **Coroutines + Flow** | Pipeline OCR/Translation é naturalmente async |
| **Nada de Flutter/RN** | Precisamos de `MediaProjection`, `WindowManager`, `Foreground Service` tipado, `ML Kit` direto. Wrapper só atrasaria. |
| **`minSdk 26 / targetSdk 35`** | 26 = 99% dos devices ativos. 35 pra estar dentro das exigências da Play Store de 2025. |

### Etapa 2 — Captura de tela com MediaProjection (a parte mais traiçoeira)

Android 14+ ficou bem rigoroso. Três bugs que custaram horas:

<table>
<tr><td><b>🐛 Bug</b></td><td><b>✅ Fix</b></td></tr>
<tr>
<td>App crashava no <code>startForeground</code> com <code>SecurityException: requires CAPTURE_VIDEO_OUTPUT</code></td>
<td>O FGS precisa estar com <code>startForeground(id, notif, FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION)</code> <b>antes</b> de chamar <code>getMediaProjection()</code>. Mover essa chamada pro topo do <code>onStartCommand</code> resolveu.</td>
</tr>
<tr>
<td><code>MediaProjection.Callback#onStop</code> disparando imediato e matando a captura</td>
<td>O callback precisa ser registrado <b>antes</b> de <code>createVirtualDisplay</code>. A ordem importa no Android 14+.</td>
</tr>
<tr>
<td><code>IllegalStateException: Image is already closed</code> em <code>image.width</code></td>
<td><code>ImageReader.acquireLatestImage()</code> retorna um <code>Image</code> e <code>width/height</code> precisam ser lidos <b>antes</b> de <code>image.close()</code>. Cachear num <code>val w = width</code> antes resolveu.</td>
</tr>
</table>

> 💡 **Aprendizado mais doloroso de todos:** o dropdown do consentimento padrão é "Compartilhar um app" — single-app capture. Quando o usuário sai do Subtela, a captura morre. Por isso o app força um diálogo (`ConsentGuideDialog`) explicando "escolha **Tela inteira**" antes de abrir o consentimento do sistema.

### Etapa 3 — OCR com ML Kit

- `TextRecognizer` instanciado por script: `LATIN`, `CHINESE`, `JAPANESE`, `KOREAN`.
- Detecção de idioma via `LanguageIdentification` (módulo opcional, **pré-baixado** no `AppContainer.init` pra não travar o primeiro OCR).
- Filtros pós-OCR: descarta status bar (top 80px), URL bar, blocos com mais dígitos que letras, blocos com menos de 3 letras úteis.

### Etapa 4 — Clusterização de balões (`BubbleClusterer`)

ML Kit retorna **cada linha como bloco separado**. Em manhwa, cada balão tem 2-4 linhas → traduzia frase por frase, virava nonsense.

Solução adaptada de [FrankYomik](https://github.com/akitaonrails/FrankYomik) (`server/webtoon/bubble_detector.py`):

```kotlin
// 1. Ordena blocos pelo centro vertical
// 2. Funde dois blocos se:
//    vert_gap ≤ CLUSTER_GAP (40px default, slider 20-80)
//    AND horiz_overlap / min_width ≥ -0.5
// 3. Repete até estabilizar
```

O gap é configurável (slider na tela de Settings) porque cada site tem densidade diferente.

### Etapa 5 — Tradução com ML Kit Translate

| Problema | Solução |
|----------|---------|
| Modelo só baixava no WiFi | `DownloadConditions.Builder().build()` (sem `requireWifi()`) |
| Repetia o mesmo "What?!" 200x | `LruCache` de 512 traduções (key = signature do texto) |
| Loop tipo `"isunderstanding × 10"` | `sanitizeTranslation()` detecta palavras consecutivas iguais e corta |
| Chutava "en" pra texto em pt-br | Se `LanguageIdentification` falha, retorna `null` e pula tradução |

### Etapa 6 — Overlay (`WindowManager`)

`OverlayWindowManager` mantém 3 views simultâneas:

| View | Função |
|------|--------|
| **Bubble** | Botão flutuante draggable. Verde = OK, vermelho = captura morta. |
| **Selection** | View transparente full-screen que captura toques (modo área ou tap). |
| **Translation** | Desenha as caixas traduzidas por cima do app de baixo. |

`TranslationOverlayView` em detalhe:
- Amostra cor mediana das bordas do bbox → `coverPaint.color`.
- `BlurMaskFilter(8f)` numa caixa um pouco maior pra dissolver borda contra balão original (precisa `LAYER_TYPE_SOFTWARE` no view).
- Cor do texto escolhida pela luminância da cobertura (preto se cobertura clara, branco se escura).
- `StaticLayout` com fonte que vai diminuindo de 48px até 14px até caber.

### Etapa 7 — Anti-flicker (matando o loop "Lendo tela inteira → Pronto")

Inicialmente o auto-mode piscava infinitamente, mesmo na mesma página.

```
┌─ Solução ────────────────────────────────────────────┐
│ A cada frame: gera fingerprint 4×4 de luminância      │
│   ↓                                                   │
│ Compara com fingerprint do frame anterior             │
│   ↓                                                   │
│ Se igual → pula OCR/Translate, mantém overlay         │
│ Se diferente → pipeline normal                        │
└───────────────────────────────────────────────────────┘
```

### Etapa 8 — Freemium e billing

- `FreemiumPolicy` controla o limite diário do modo contínuo no grátis.
- `PlayBillingEntitlementRepository` integra com Google Play Billing.
- Em build `debug`, `isPro = BuildConfig.DEBUG` — facilita teste sem precisar comprar.

### Etapa 9 — Onboarding e UX

- 4 telas em `HorizontalPager` mostrando os 4 modos.
- `ConsentGuideDialog` explica "escolha Tela inteira" **antes** do prompt do sistema.
- Slider de gap configurável.
- Botão "Ver tutorial dos modos" pra rever.

### Etapa 10 — Testes (Robolectric 4.13)

31 testes unitários cobrindo as partes que regrediam toda hora — ver [📋 Testes](#-testes).

---

## 🔧 Rodar o projeto localmente

### Pré-requisitos

| Ferramenta | Versão |
|------------|--------|
| Android Studio | Iguana ou mais novo |
| Android SDK | platform 34 instalada (compileSdk 35) |
| JDK | 17 (Android Studio já vem com um) |
| Device de teste | Android 8+ (API 26+) |

### Setup

```bash
git clone https://github.com/<seu-usuario>/subtela.git
cd subtela

# local.properties apontando pro SDK
echo "sdk.dir=C:\\Users\\<voce>\\AppData\\Local\\Android\\Sdk" > local.properties
```

### Build

```bash
# APK debug
./gradlew :app:assembleDebug
# fica em app/build/outputs/apk/debug/app-debug.apk

# Testes
./gradlew :app:testDebugUnitTest

# Instalar via ADB
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

---

## 🧪 Testes

**31 testes unitários passando**, todos rodando em Robolectric 4.13.

| Suite | Testes | Cobre |
|-------|:------:|-------|
| `BubbleClustererTest` | 10 | Fusão/separação de blocos OCR |
| `SanitizeTranslationTest` | 7 | Loops e duplicações do ML Kit |
| `BitmapFingerprintTest` | 5 | Anti-flicker 4×4 |
| `SelectionOverlayViewRectTest` | 5 | `rectAroundTap()` clamp |
| `FreemiumPolicyTest` + `FreeUsageStateTest` | 4 | Limite diário do grátis |

> 💡 **Detalhe Robolectric:** usar `@Config(sdk = [34], application = android.app.Application::class, manifest = Config.NONE)`. 4.13 não suporta SDK 35, e carregar a `Application` real puxa Play Services e quebra os testes. `Canvas.drawColor` é stub — pra testar fingerprint, usar `bmp.eraseColor()` direto.

---

## 📦 Publicar uma nova versão (Releases)

Pra que o usuário consiga baixar o APK no celular com 1 toque, **o APK não fica no repo** — vai pra GitHub Releases.

Guia detalhado em **[docs/PUBLICAR-NO-GITHUB.md](docs/PUBLICAR-NO-GITHUB.md)**. Resumo:

```bash
./gradlew :app:assembleDebug
git tag v0.1.0 && git push --tags
gh release create v0.1.0 \
  app/build/outputs/apk/debug/app-debug.apk \
  --title "Subtela v0.1.0" \
  --notes-file CHANGELOG.md
```

---

## 🔒 Privacidade

- **Texto da tela nunca sai do dispositivo.** OCR e tradução rodam 100% offline depois que os modelos do ML Kit foram baixados.
- A única chamada de rede é o download dos modelos do ML Kit (Google) e, se você habilitar, telemetria anônima de uso (Firebase Analytics).
- Em build `debug`, billing é mockado pra `isPro = true` — não cobra ninguém.

---

## 📚 Referências e inspirações

| Projeto | O que peguei |
|---------|--------------|
| [Bubble Screen Translate](https://play.google.com/store/apps/details?id=com.niven.translator) (Niven) | Visual da bolha flutuante, fluxo de FGS |
| [FrankYomik](https://github.com/akitaonrails/FrankYomik) | Algoritmo de clusterização de balões |
| [ML Kit](https://developers.google.com/ml-kit) | OCR + Translation + LangID |
| [Google Play Billing](https://developer.android.com/google/play/billing) | Assinatura Pro |

---

## 🐛 Próximos passos

- [ ] **Inpainting** de verdade (OpenCV) em vez de cobertura sólida + blur
- [ ] **Tradução LLM on-device** (Gemma 2B via MediaPipe LLM Inference) ou Gemini Free Tier compartilhado — discussão aberta sobre qual caminho mantém **grátis e sem setup**
- [ ] **Smart Reply** / contexto de capítulo anterior pra coerência
- [ ] Suporte a **árabe e tailandês**
- [ ] Modo **"capítulo inteiro"** — pré-traduz a página antes de você descer

> Sugestões? Abre uma Issue.

---

## 📝 Licença

MVP pessoal. Sem licença pública ainda — pergunte antes de redistribuir.

---

<div align="center">

Feito com ☕ e muita persistência debugando MediaProjection no Android 14.

</div>
