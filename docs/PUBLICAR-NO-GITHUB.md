# 🚀 Publicar o Subtela no GitHub (passo a passo)

Esse guia é pra quando você (ou alguém ajudando) for subir esse projeto pro GitHub pela primeira vez.

---

## 1. Criar o repositório no GitHub

1. Vá em https://github.com/new
2. **Repository name**: `subtela` (ou outro nome de sua preferência)
3. **Description**: `Tradução de tela em tempo real para Android, 100% offline, focada em manhwa/manga`
4. Marque **Public** (ou Private se preferir)
5. ⚠️ **NÃO** marque "Add a README", "Add .gitignore" ou "Choose a license" — já temos esses arquivos no projeto
6. Clique **Create repository**
7. Copie a URL HTTPS do repo (algo tipo `https://github.com/SEU_USUARIO/subtela.git`)

---

## 2. Subir o código (primeira vez)

Abra o terminal **dentro da pasta do projeto** e rode:

```bash
git init
git add .
git commit -m "feat: MVP Subtela - tradução de tela em tempo real

- Bolha flutuante com 4 modos (auto, manual, tap, área)
- OCR multi-script + tradução on-device PT-BR via ML Kit
- Clusterização de balões + cache LRU + anti-flicker
- 31 testes passando (Robolectric)"

git branch -M main
git remote add origin https://github.com/SEU_USUARIO/subtela.git
git push -u origin main
```

> 💡 Substitua `SEU_USUARIO` pelo seu username do GitHub.

---

## 3. Atualizar os links do README

O README tem placeholders `<seu-usuario>` em alguns lugares. Substitua todos:

```bash
# Linux/Mac/Git Bash
sed -i 's/<seu-usuario>/SEU_USUARIO/g' README.md

# Windows PowerShell (cuidado: escreve em UTF-8 com BOM por padrão; use o Edit do VS Code se preferir)
(Get-Content README.md -Raw -Encoding utf8) -replace '<seu-usuario>', 'SEU_USUARIO' | Set-Content README.md -Encoding utf8
```

Commita:

```bash
git commit -am "docs: ajusta links pro usuário real"
git push
```

---

## 4. Subir o APK pra Releases (pra usuário baixar fácil no celular)

O APK tem **81MB** — não vai pro repo, vai pra Releases.

### Opção A — pela interface web (sem ferramenta extra)

1. Vá no seu repo no GitHub
2. Clique **Releases** (lateral direita) → **Create a new release**
3. **Tag**: `v0.1.0` (cria a tag na hora)
4. **Title**: `Subtela v0.1.0 — primeiro MVP testável`
5. **Description**: cola o conteúdo de `CHANGELOG.md`
6. **Attach binaries**: arrasta `APK/Subtela-debug.apk` (ou rebuilda com `./gradlew :app:assembleDebug` e usa o APK de `app/build/outputs/apk/debug/app-debug.apk`)
7. Clique **Publish release**

### Opção B — via gh CLI (se você tem instalado)

```bash
gh release create v0.1.0 \
  APK/Subtela-debug.apk \
  --title "Subtela v0.1.0" \
  --notes-file CHANGELOG.md
```

---

## 5. (Opcional) QR code pro celular baixar mais fácil

1. Vá em qualquer site tipo https://www.qr-code-generator.com/
2. Cole o link `https://github.com/SEU_USUARIO/subtela/releases/latest`
3. Baixe o PNG
4. Salva em `docs/images/qr-download.png`
5. Edita o `README.md`, descomenta a seção do QR

```bash
git add docs/images/qr-download.png
git commit -m "docs: adiciona QR code pra baixar APK no celular"
git push
```

Pronto. Agora qualquer pessoa aponta a câmera do celular → cai direto na página de download.

---

## 6. Atualizando uma nova versão

Toda vez que você quiser publicar uma nova versão:

```bash
# 1. Build novo APK
./gradlew :app:assembleDebug

# 2. Atualiza CHANGELOG.md com as mudanças

# 3. Commit + tag
git add CHANGELOG.md
git commit -m "release: v0.2.0"
git tag v0.2.0
git push && git push --tags

# 4. Cria release nova com o APK novo
gh release create v0.2.0 \
  app/build/outputs/apk/debug/app-debug.apk \
  --title "Subtela v0.2.0" \
  --notes-file CHANGELOG.md
```

O link `releases/latest` automaticamente aponta pro mais recente — não precisa atualizar o README.
