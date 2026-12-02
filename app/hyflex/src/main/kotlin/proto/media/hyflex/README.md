# hyflex

Navegador sobre `android.webkit.WebView`, em duas peças, como o GeckoView (`GeckoSession` ×
`GeckoView`): o motor, `HyflexBrowser`, funciona sem tela; a tela, `HyflexView`, é opcional.
Quem usa **nunca recebe a `WebView` crua**. Zero `androidx`, zero `R`, zero import do app.

## Uso

```kotlin
val browser = HyflexBrowser(context)              // ou HyflexBrowser(context, HyflexProfile.ANDROID_AUTO)
browser.searchUrl = { query -> "https://duckduckgo.com/?q=$query" } // padrão: Google
browser.policy = MyPolicy                         // padrão: nada bloqueado, sem página inicial, diálogo padrão do microfone
browser.texts = MyTexts                           // padrão: DefaultHyflexTexts (inglês)
browser.theme = MyTheme                           // padrão: HyflexTheme.DARK
browser.navigation.addListener(navigationListener)
browser.scripts.add(source, RunAt.DOCUMENT_START)
browser.navigation.load("example.com")
browser.media.play()
hyflexView.attach(browser)                        // opcional; hyflexView.detach() tira da tela
```

Configure antes da primeira navegação ou do `attach`: a `WebView` nasce aí, e
`allowUniversalFileAccess` e `policy.initialUrl()` são lidos nesse momento. O resto é lido a
cada uso.

| Peça | O que tem |
|---|---|
| **Comandos**, por grupo | `browser.navigation` (`load`, `open`, `reload`, `stop`, `goBack`/`goForward`, `url`, `title`, `history`, `loading`, `session`), `browser.media` (`play`, `pause`, `seekTo`, `seekBy`, `nextTrack`, `observe`, `playback`, `observeCommand`), `browser.page` (teclado, proporção, tela cheia, zoom, captura, cookies) |
| **Eventos**, um listener por grupo | `NavigationListener` em `navigation.addListener`, `PageListener` (estágios do documento, ícone, tecla) em `page.addListener`, `MediaListener` (estado, elemento, veredito) em `media.addListener`, `BrowserListener` (view criada/destruída, render mode, fim do ambiente) em `browser.addListener` |
| **Scripts** | `browser.scripts.add(js, RunAt)` devolve um `PageScript`; `remove()` vale a partir do próximo documento. `evaluate(js)` roda uma vez, agora; `addBridge(nome, objeto)` registra uma ponte |
| **O que o motor pergunta ao app** | `HyflexPolicy`: preferências por host, bloqueio de requisição, microfone, página inicial, processo de renderização perdido |
| **Tela** | `HyflexView` (`FrameLayout`): `attach`/`detach`, `pageView` (para foco e `layoutParams`), `bindVideoChrome`, `chromeClient` |

`navigation.load(input)` passa pela navegação segura (https antes, queda única para http lembrada
por host, ciente de motor de busca); `navigation.open(url)` não.

`RunAt` segue os content scripts do Chrome: `DOCUMENT_START` roda antes de qualquer script da
página (document-start do provedor da WebView, por reflexão; sem ele, no `COMMITTED`),
`DOCUMENT_END` no `DOM_READY` e `DOCUMENT_IDLE` (o padrão) no `IDLE`. `DOM_READY` e `LOADED` vêm do
navigation listener do provedor da WebView (por reflexão), quando ele existe; o sensor JS
(`bootstrap.js`) é a reserva e continua dando o `IDLE` e o `ROUTE_CHANGED`.

## O ponto de extensão: `HyflexGearhead`

Nenhum código deste pacote sabe que "carro" existe. Todo comportamento que muda por ambiente
passa por uma interface com corpo padrão vazio/neutro, injetada opcionalmente no construtor:

| Gancho | Para quê |
|---|---|
| `creationContext()` | em que `Context` a `WebView` nasce — o Chromium lê o display do contexto de criação |
| `configure(settings)` | ajustes extras de `WebSettings` |
| `hostWithoutScreen(view)` / `onAttachedToScreen(view, container, playback)` / `onViewDestroyed(view)` | mover a `WebView` entre tela real e uma janela própria quando não há tela |
| `onRenderModeChanged(view, mode)` | reagir a `FOREGROUND`/`BACKGROUND` |
| `admits(command)` | filtro de comandos, só onde o ambiente precisa dele |
| `onMediaElementEvent(event, position, playback)` | devolve uma `ScreenTransitionAction`; o `HyflexBrowser` executa a retomada no documento certo |
| `onDpadCenterOrTap` | entrada que só existe fora de toque de tela cheia |
| `allowsExternalApps`, `errorPageStyle` | propriedades que mudam a UI sem a lib decidir por que |

Quem usa escolhe o perfil: `HyflexBrowser(..., profile = HyflexProfile.ANDROID_AUTO)` monta por dentro o
`AndroidAutoHyflexGearhead` e seus sinais; o padrão, `PHONE`, não tem gearhead e o comportamento é o de um navegador comum — o celular não roda guard. O veredito de reprodução
(`media/PlaybackVerdict*`), o teclado, a proporção e o pedido de tela cheia (`PageControls.kt`)
são do navegador e valem para todos. Sinais do sistema entram por porta interna (`api/AudioOutputSignal`, `CarConnectionSignal`,
`CarModeExitSignal`), implementadas no próprio `:hyflex`. O fim do ambiente (carro desconectado ou
saída do modo carro) sai como `BrowserListener.onEnvironmentEnded()`, sem nome de carro. A composição é por delegação, não por herança — não
existe uma segunda classe `HyflexBrowser` para o carro.

## Regras que não dá para descobrir lendo por cima

- **Sem tela, a `WebView` não pode ficar sem janela.** O Chromium marca uma `WebView` já anexada
  como `hidden` ao desanexar (`IsClientVisible`), e a página pausa. Por isso tirar da tela sozinho
  não é suficiente para manter uma página tocando em segundo plano — é preciso um
  `hostWithoutScreen` que dê outra janela real ao view.
- **Erro é navegação virtual.** A tela de erro é tratada como uma transação pendente
  (`errorDocumentPending`); o próximo `onPageStarted` é marcado como documento de erro em vez de
  começar uma transação nova. Entradas de erro no histórico levam um marcador de título e são
  puladas por `goBack()`/`goForward()` — nunca dá para "voltar" para uma tela de erro.
  Popup (`onCreateWindow`) cria uma `WebView` descartável só para farejar a primeira URL que ela
  tenta carregar, destrói o popup e reabre essa URL pelo caminho normal — não existe uma segunda
  `WebView` de verdade por trás de "abrir em nova aba".
- **User agent é por destino, não por sessão.** `policy.prefersDesktop(pageHost)` é reavaliado a
  cada navegação, inclusive indo para trás/frente, porque hosts diferentes podem pedir UA
  diferente.
- **`RenderProcessGone` não resume sozinho.** A `WebView` é destruída e, se a política de
  recuperação permitir (com limite de taxa), recriada do zero e reabre a URL que perdeu (ou a
  `initialUrl()` da policy, se perdeu uma tela de erro) — não há resumo transparente de sessão.
- **O bootstrap entra no início do documento e recebe o id no commit.** `assets/hyflex/bootstrap.js`
  é registrado com `RunAt.DOCUMENT_START`, sem id; no `onPageStarted` o nativo entrega o id do
  documento (`__hyflexBoot.adopt`). Estágios reportados por um documento que já morreu (SPA que
  trocou de rota no meio) são descartados, não aplicados por engano ao documento novo.

## Testes

`app/hyflex/src/test/kotlin/proto/media/hyflex/` — políticas e máquinas de estado
puras (`SchemePolicy`, `RecoveryPolicy`, `NavigationTracker`, `DocumentLifecycle`,
`CarHostMachine`, `PlaybackVerdictRules`, `PlaybackVerdictObserver`, `ScreenTransitionGuard`,
`MediaElementTracker`, `MediaSessionCommands`, `AddressResolver`, `ExternalSchemePolicy`). O
`HyflexBrowser` em si depende de `android.webkit.WebView` de verdade e é testado no aparelho,
pelo `:hyflex-sample` (`npm run hyflex`).
