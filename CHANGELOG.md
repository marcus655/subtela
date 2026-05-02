# Changelog

## v0.1.0 — MVP funcional (2026-05-02)

### ✨ Funcionalidades
- Bolha flutuante com 4 modos: auto, manual, tap-to-translate, selecionar área
- OCR multi-script (latim/chinês/japonês/coreano) via ML Kit
- Tradução on-device pra PT-BR via ML Kit Translate
- Cobertura colorida com blur nas bordas (estilo Bubble Translate)
- Clusterização de balões adaptada do FrankYomik
- Cache LRU 512 entradas + sanitize anti-loop
- Anti-flicker via fingerprint 4×4 de luminância
- Onboarding em 4 telas + slider de gap configurável
- ConsentGuideDialog avisando pra escolher "Tela inteira" no consentimento

### 🐛 Bugfixes durante desenvolvimento
- Crash `IllegalStateException: Image is already closed` (use-after-close em `ImageReader`)
- Crash `SecurityException` ao iniciar FGS de mediaProjection
- Bolha morrendo em segundos (consentimento padrão era "Compartilhar um app")
- Tradução não baixava em dados móveis (WiFi-only por default)
- Loops "isunderstanding × 10" no ML Kit
- Flicker infinito no auto-mode

### 🧪 Testes
- 31 testes unitários passando (Robolectric 4.13)
