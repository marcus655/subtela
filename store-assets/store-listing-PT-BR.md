# Store Listing — Subtela (PT-BR)

> Copie e cole cada seção direto na Play Console.

---

## Descrição curta (80 caracteres)

```
Traduza manhwa, manga e qualquer tela em tempo real, 100% offline.
```

(67 caracteres)

---

## Descrição completa (4000 caracteres)

```
Subtela traduz o texto da sua tela em tempo real — direto no celular, sem internet, sem enviar nada pra nenhum servidor. Perfeito pra quem le manhwa, manga, webtoon ou qualquer conteudo em ingles, chines, japones ou coreano e quer entender tudo em portugues.

COMO FUNCIONA
O app cria uma bolha flutuante que fica em cima de qualquer app. Quando voce toca, ele captura a tela, reconhece o texto com OCR e traduz automaticamente pra portugues — tudo acontecendo dentro do seu celular.

4 MODOS DE TRADUCAO

⚡ Auto Continuo (Pro)
Re-traduz a tela automaticamente a cada 800ms enquanto voce le. Perfeito pra scroll infinito em sites de manhwa como AsuraScans, MangaDex e Webtoons.

👆 Manual 1-Toque
Toca a bolha, traduz a tela inteira uma vez. Simples e eficiente pra quem quer controle total.

🎯 Tap-to-Translate
Toca diretamente em cima do balao que quer traduzir. Preciso e rapido — traduz so o que voce precisa.

🔲 Selecionar Area
Desenha um retangulo na regiao que quer traduzir. Controle total sobre o que e capturado.

TRADUCAO INTELIGENTE

O Subtela nao traduz linha por linha como outros apps. Ele usa um algoritmo de clusterizacao que identifica quais linhas pertencem ao mesmo balao de fala e junta tudo antes de traduzir. Resultado: traducoes que fazem sentido, nao frases soltas sem contexto.

Alem disso, o app amostra a cor do balao original e cobre o texto com a mesma cor, com um leve blur nas bordas. O resultado e uma traducao que parece "pintada" no lugar — quase como se o manhwa fosse originalmente em portugues.

100% OFFLINE E PRIVADO

Apos o download inicial dos modelos de reconhecimento e traducao (feito uma unica vez), o Subtela funciona completamente offline. Nenhuma captura de tela, nenhum texto reconhecido e nenhuma traducao e enviada para servidores. Tudo fica no seu celular.

Nao pedimos login, nao pedimos email, nao criamos conta. Instala e usa.

IDIOMAS SUPORTADOS
• Ingles → Portugues
• Chines → Portugues
• Japones → Portugues
• Coreano → Portugues

TECNOLOGIA
• OCR multi-script via Google ML Kit (on-device)
• Traducao via ML Kit Translate (on-device)
• Cache inteligente de 512 traducoes (nao retraduz o mesmo texto)
• Anti-flicker: detecta quando a tela nao mudou e pula o processamento
• Clusterizacao de baloes pra traducoes coerentes

SUBTELA PRO
O modo gratuito inclui traducao manual, tap-to-translate e selecao de area sem limite. O modo Auto Continuo esta disponivel no plano Pro com uma compra unica — sem assinatura, pague uma vez e use pra sempre.

PERFEITO PARA
• Leitores de manhwa e webtoon (AsuraScans, MangaDex, Tappytoon)
• Leitores de manga japones
• Leitores de manhua chines
• Qualquer pessoa que precisa traduzir texto na tela de qualquer app

PERMISSOES
• Captura de tela: usada exclusivamente pra OCR local
• Sobreposicao: pra exibir a bolha e as traducoes sobre outros apps
• Internet: apenas pra baixar os modelos do ML Kit (uma vez)

Duvidas ou sugestoes? Entre em contato: marcus8andrei@gmail.com
```

(2.498 caracteres — dentro do limite de 4.000)

---

## Release notes (primeira versão)

```
Primeira versão pública do Subtela!

• Bolha flutuante com 4 modos de tradução
• OCR multi-script: inglês, chinês, japonês e coreano
• Tradução 100% offline para português
• Clusterização inteligente de balões de fala
• Cobertura colorida com blur (estilo inpaint)
• Modo freemium: grátis com limites generosos, Pro sem restrições
```

---

## Tags / palavras-chave sugeridas

```
tradutor de tela, manga tradutor, manhwa portugues, traduzir tela, tradutor offline, webtoon portugues, tradutor manhwa, OCR tradutor, traduzir manga, subtela
```

---

## Categoria e classificação

| Campo | Valor |
|-------|-------|
| Categoria | Ferramentas |
| Classificação etária | Questionário IARC → provavelmente "Teen" ou "Everyone" |
| Público-alvo | 18+ (captura de tela) |
| Contém anúncios | Não |
| Compras in-app | Sim (R$ 9,99 — compra única) |

---

## Data Safety (formulário)

| Pergunta | Resposta |
|----------|---------|
| O app coleta dados do usuário? | Não (se Firebase desativado) OU Sim, analytics anônimos opcionais |
| Dados coletados | Nenhum dado pessoal. Apenas nomes de eventos anônimos (se analytics habilitado) |
| Dados compartilhados com terceiros | Não |
| O app criptografa dados em trânsito | N/A (não transmite dados) |
| O usuário pode solicitar exclusão dos dados | N/A (não armazena dados) |

---

## Declaração de permissões sensíveis

### FOREGROUND_SERVICE_MEDIA_PROJECTION
```
A permissão de captura de tela é usada exclusivamente para reconhecimento óptico de caracteres (OCR) local via Google ML Kit. Nenhuma imagem, captura de tela ou texto reconhecido é enviado para servidores externos. Todo o processamento acontece inteiramente no dispositivo do usuário. O app não salva, armazena ou transmite capturas de tela em nenhum momento.
```

### SYSTEM_ALERT_WINDOW
```
A permissão de sobreposição é necessária para exibir a bolha flutuante de tradução e os textos traduzidos sobre outros aplicativos. Isso permite que o usuário leia traduções em tempo real sem precisar alternar entre apps. A sobreposição exibe apenas textos traduzidos gerados localmente.
```
