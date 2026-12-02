# hyflex

Wrapper de `android.webkit.WebView` com o contrato de navegador estendido. Quem usa a lib chama
nela o que chamaria numa `WebView` (`loadUrl`, `reload`, `goBack`, `evaluateJavascript`, `url`,
`title`, histórico...) mais os esteroides (media session, zoom, teclado do carro, captura de
página) — e **nunca recebe a `WebView` crua**. Zero `androidx`, zero `R`, zero import do app.

## `HyflexView` é o único ponto de entrada

Como a `WebView`: o construtor só pede o `Context` (e o perfil, que é fixo), e o resto é
propriedade com padrão, sobrescrita só onde se quer customizar.

```kotlin
val browser = HyflexView(context)                        // ou HyflexView(context, HyflexProfile.ANDROID_AUTO)
browser.searchUrl = { query -> "https://duckduckgo.com/?q=$query" } // padrão: Google
browser.host = MyHost          // padrão: nada bloqueado, sem modo desktop, sem cookies de terceiros
browser.texts = MyTexts        // padrão: DefaultHyflexTexts (inglês, tema escuro)
browser.delegate = MyDelegate  // padrão: sem página inicial, pergunta do microfone pelo diálogo padrão
browser.windowMode = WindowMode.SAME_TAB
browser.allowUniversalFileAccess = false
browser.observe(listener)
browser.attach(container, activity)
browser.navigate("example.com")
```

Configure antes do `attach`: a `WebView` é criada nele, e `allowUniversalFileAccess` e
`delegate.initialUrl()` são lidos nesse momento. `host`, `texts`, `delegate`, `searchUrl` e
`windowMode` são lidos a cada uso.

`create()`/`attach(container, windowContext)`/`detach()`/`destroy()` põem e tiram o wrapper da
tela; a única concessão de tipo é `screenView: View?` (nunca `WebView`) — o que só a tela real
resolve (cadeia de foco por id, listeners de toque/tecla, `layoutParams`). `navigate(input)`
passa pela navegação segura (https antes, queda única para http lembrada por host, ciente de
motor de busca); `open(url)`/`loadUrl(url)` não. `observe(listener)` assina eventos de navegação,
loading, estágio de documento, eventos do elemento de mídia, veredito de reprodução e render mode.
`playback` é o veredito de reprodução; `observeCommand(kind, origin)` registra um comando e devolve se o perfil o aceitou.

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
| `onMediaElementEvent(event, position, playback)` | devolve uma `GuardAction`; a `HyflexView` executa a retomada pelo `ScriptHost` do documento |
| `onDpadCenterOrTap` | entrada que só existe fora de toque de tela cheia |
| `allowsExternalApps`, `errorPageStyle` | propriedades que mudam a UI sem a lib decidir por que |

Quem usa escolhe o perfil: `HyflexView(..., profile = HyflexProfile.ANDROID_AUTO)` monta por dentro o
`AndroidAutoHyflexGearhead` e seus sinais; o padrão, `PHONE`, não tem gearhead e o comportamento é o de um navegador comum — o celular não roda guard. O veredito de reprodução
(`media/PlaybackVerdict*`), o teclado, a proporção e o pedido de tela cheia (`PageControls.kt`)
são do navegador e valem para todos. Sinais do sistema entram por porta interna (`api/AudioOutputSignal`, `CarConnectionSignal`,
`CarModeExitSignal`), implementadas no próprio `:hyflex`. O fim do ambiente (carro desconectado ou
saída do modo carro) sai como `HyflexListener.onEnvironmentEnded()`, sem nome de carro. A composição é por delegação, não por herança — não
existe uma segunda classe `HyflexView` para o carro.

## Regras que não dá para descobrir lendo por cima

- **Sem tela, a `WebView` não pode ficar sem janela.** O Chromium marca uma `WebView` já anexada
  como `hidden` ao desanexar (`IsClientVisible`), e a página pausa. Por isso `detach()` sozinho
  não é suficiente para manter uma página tocando em segundo plano — é preciso um
  `hostWithoutScreen` que dê outra janela real ao view.
- **Erro é navegação virtual.** A tela de erro é tratada como uma transação pendente
  (`errorDocumentPending`); o próximo `onPageStarted` é marcado como documento de erro em vez de
  começar uma transação nova. Entradas de erro no histórico levam um marcador de título e são
  puladas por `goBack()`/`goForward()` — nunca dá para "voltar" para uma tela de erro.
  Popup (`onCreateWindow`) cria uma `WebView` descartável só para farejar a primeira URL que ela
  tenta carregar, destrói o popup e reabre essa URL pelo caminho normal — não existe uma segunda
  `WebView` de verdade por trás de "abrir em nova aba".
- **User agent é por destino, não por sessão.** `host.prefersDesktop(pageHost)` é reavaliado a
  cada navegação, inclusive indo para trás/frente, porque hosts diferentes podem pedir UA
  diferente.
- **`RenderProcessGone` não resume sozinho.** A `WebView` é destruída e, se a política de
  recuperação permitir (com limite de taxa), recriada do zero e reabre a URL que perdeu (ou a
  `initialUrl()` do delegate, se perdeu uma tela de erro) — não há resumo transparente de sessão.
- **O bootstrap é por documento, não por página.** `assets/hyflex/bootstrap.js` é injetado a
  cada `onPageStarted` com um id de documento embutido; estágios reportados por um documento que
  já morreu (SPA que trocou de rota no meio) são descartados, não aplicados por engano ao
  documento novo.

## Testes

`app/hyflex/src/test/kotlin/proto/media/hyflex/` — políticas e máquinas de estado
puras (`SchemePolicy`, `RecoveryPolicy`, `NavigationTracker`, `DocumentLifecycle`,
`AutoHostMachine`, `PlaybackVerdictRules`, `PlaybackVerdictObserver`, `ScreenTransitionGuard`,
`MediaElementTracker`, `MediaSessionCommands`, `AddressResolver`, `ExternalSchemePolicy`). Não há
teste de `HyflexView` em si — depende de `android.webkit.WebView` de verdade, fora do alcance do
JUnit puro.
