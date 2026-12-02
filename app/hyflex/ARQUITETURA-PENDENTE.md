# Pendências de arquitetura do `:hyflex`

Análise com a skill clean-architecture em 2026-12-02 (nota 6/10). Arquivo temporário: sai
quando os itens acabarem.

- [x] **1. O núcleo define a porta; `gearhead/` é feature e a implementa.** Foram para `api/`:
  `HyflexGearhead`, `KeepsPageVisible`, `ScreenTransitionAction` e `PlaybackSnapshot` (com
  `PlaybackVerdict`, `AudioOutputState`, `ObservedCommand` e `ObservedCommandKind`). Os sinais
  da feature (`AudioOutputSignal`, `CarConnectionSignal`, `CarModeExitSignal`) continuam em
  `gearhead/`. Nada fora de `gearhead/` importa `gearhead/`; só o app importa, ao montar o
  carro. Fica em aberto renomear `HyflexGearhead`, porque o nome da porta ainda cita o carro.
- [x] **2. Pacote `api/` com os tipos de contrato.** `HyflexListener`, `HyflexDelegate`,
  `HyflexTexts`, `ErrorAction`, `HyflexHost`, `HyflexProfile`, `HyflexTheme`, `BrowserSession`,
  `LoadingState`, `HistoryEntry`, `BrowserHistory` e `RenderGoneResponse` saíram da raiz. Os
  ciclos da raiz com `error/`, `history/`, `recovery/`, `permission/`, `external/` e
  `internal/` acabaram. Ainda há ciclo de `api/` com `gearhead/` (`PlaybackSnapshot` ↔
  `HyflexConfig`) e com `presentation/` (`RenderMode` ↔ `HyflexListener`): o item 1 resolve o
  primeiro, e mover `RenderMode` para `api/` resolve o segundo.
- [ ] **3. Tirar a montagem de dentro do `HyflexView`.** Com 654 linhas, ele é fachada e raiz
  de composição ao mesmo tempo: cria `PreferencesSchemeStore`, `FailureRecovery`,
  `PageMicrophone` e `WebViewClients`. A montagem vai para uma fábrica e a fachada só delega.
- [ ] **4. Tirar o adaptador de `navigation/`.** `PreferencesSchemeStore`
  (`SharedPreferences`) está em `navigation/SchemeMemory.kt`, junto da porta `SchemeStore` e
  da regra. `HistoryNavigator` e `PageSpeechBridge` têm a mesma mistura de Android com regra.
- [x] **5. Screaming architecture nas pastas.** Os nomes das pastas passam a dizer o que o
  navegador faz. Só muda pasta e `package`, sem lógica; as classes mantêm o nome (inclusive
  `HyflexGearhead`/`AndroidAutoHyflexGearhead`). Feito:
  - `error/` → `errorpage/`
  - `document/` → `pagescripts/`
  - `video/` → `media/fullscreen/`
  - `permission/` + `speech/` → `microphone/`
  - `external/` → `externalapps/`
  - `capture/` → `pagecapture/`
  - `presentation/` → `rendering/`
  - `internal/` → `webviewsetup/`
  - `recovery/` → `navigation/recovery/`
  - `gearhead/` → `androidauto/`
  - Ficam como estão: `api/`, `navigation/`, `history/`, `media/` e a raiz.
  - A camada dentro de cada assunto (ex.: `navigation/android/`) fica para o item 4.
- [ ] **6. Reavaliar o ciclo de vida da navegação.** Revisão e pesquisa em 2026-12-02.

  **O que o Hyflex faz hoje.** A navegação é reconstruída a partir de `onPageStarted`,
  `onPageCommitVisible` e `onPageFinished` (`NavigationTracker`), e os estágios do documento vêm
  do `bootstrap.js` (`DocumentLifecycle`). A troca no mesmo documento só chega por
  `doUpdateVisitedHistory` (→ `onVisitedHistoryUpdated`) e por `ROUTE_CHANGED`, que o
  `bootstrap.js` tira de `history.pushState`/`replaceState` + `popstate` + `hashchange`.

  **O que a pesquisa trouxe de novo:**
  - O Chromium deixou de chamar `onPageFinished` para a History API de propósito
    (codereview.chromium.org/68763012). A troca de hash, ao contrário, chama
    `onPageFinished` (codereview.chromium.org/970883002). São duas regras diferentes para
    "mesmo documento", e o Hyflex trata as duas como `ROUTE_CHANGED`.
  - **`androidx.webkit` tem o ciclo de vida oficial** (`NavigationListener`, estável na 1.16):
    `onNavigationStarted` (inclusive no mesmo documento) → `onNavigationRedirected`* →
    `onNavigationCompleted`; e, por página, `onPageDomContentLoadedEvent`, `onPageLoadEvent`,
    `onFirstContentfulPaintMillis`, `onPageDeleted`. O `Navigation` traz `isSameDocument`,
    `isReload`, `isBack`/`isForward`, `isRestore`, `wasInitiatedByPage`, `didCommit`,
    `didCommitErrorPage`, `getStatusCode` e um `Page` que identifica o documento.
    `WebViewCompat.navigate` devolve o `Navigation` para casar com os callbacks. É praticamente
    o que `NavigationTracker` + `DocumentLifecycle` reconstroem à mão.
  - **Conflito com a regra do pacote:** o `:hyflex` não pode importar `androidx`. Para usar o
    `NavigationListener` sem violar isso, ele entraria por porta (ex.: `NavigationSignal`
    em `api/`) implementada em `shared/hyflex/`, com o caminho atual como queda quando
    `WebViewFeature.NAVIGATION_LISTENER` não existir no WebView do aparelho.
  - **Navigation API da página** (`navigation.navigate()` com `intercept`, Chrome 102+): muda a
    URL sem chamar `history.pushState`, então o gancho do `bootstrap.js` não vê, e o
    `ROUTE_CHANGED` se perde. O evento `currententrychange` cobre os dois casos. O
    `doUpdateVisitedHistory` nativo continua vendo.
  - **Back-forward cache:** com BFCache, voltar pode restaurar a mesma página sem documento novo
    (`Page` igual, `pageshow` com `persisted`). O `DocumentLifecycle` gera `documentId` novo a
    cada `onPageStarted`; hoje o BFCache do WebView vem desligado, então não quebra, mas o
    modelo não prevê esse caso.

  **Aplicado em 2026-12-02:**
  1. [x] `HyflexListener.onUrlChanged(url, kind)` com `UrlChangeKind` = `NEW_DOCUMENT` |
     `SAME_DOCUMENT` | `HISTORY` | `RELOAD` substituiu `onVisitedHistoryUpdated`. Não dispara para
     documento de erro. Celular e carro usam só ele para a URL.
  2. [x] `NavigationTransaction.sameDocument`: `NavigationTracker.onUrlCommitted` registra a troca
     no mesmo documento como transação já `SUCCEEDED`, fora da recuperação, e não aborta uma
     navegação em andamento. `HISTORY` vem de `expectHistoryTraversal()`, chamado pelo
     `HistoryNavigator`. Coberto por `NavigationTrackerTest`.
  3. [x] `bootstrap.js` usa `navigation.currententrychange` quando existe; sem Navigation API,
     cai no gancho de `pushState`/`replaceState`/`popstate`/`hashchange`.
  4. [ ] **Porta para o `NavigationListener` do `androidx.webkit` — avaliado, não feito.** Ganho:
     identidade de página do Chromium (`Page`), `isSameDocument`/`isBack`/`isRestore` sem
     heurística, status HTTP e erro por navegação, e `onPageDeleted` para BFCache. Custo:
     dependência nova `androidx.webkit` (≥ 1.16) no app, uma porta em `api/` implementada em
     `shared/hyflex/`, e o caminho atual mantido como queda quando o WebView do aparelho não
     tiver `WebViewFeature.NAVIGATION_LISTENER` (celular do carro é lento e pode ter WebView
     velho). Decisão do dono.
- [ ] **7. Achados do `:hyflex-sample` (2026-12-02).**
  - [x] `ROUTE_CHANGED` chegava com a URL antiga: `onDocumentStage` lia `webView.url` antes de o
    WebView atualizar. O `bootstrap.js` agora manda `location.href` em `hyflexdoc.onStage`.
  - [x] Em navegação com erro, `doUpdateVisitedHistory` chega depois de `onPageFinished` e da
    falha; o `onUrlCommitted` classificava como `SAME_DOCUMENT` e sobrescrevia a transação
    `FAILED`. Agora a transação guarda `urlCommitted` e a primeira URL dela é sempre
    `NEW_DOCUMENT`. Coberto por teste.
  - [ ] `LOADED` (nativo, `onPageFinished`) chega antes de `DOM_READY` (JS) em página pequena:
    a ordem `COMMITTED → DOM_READY → LOADED` do diagrama não é garantida. Decidir se o
    `DocumentLifecycle` emite `DOM_READY` implícito antes de `LOADED`.
  - [ ] A página de erro do próprio Chromium (`chrome-error://chromewebdata/`) comita por um
    instante e o `bootstrap.js` roda nela (`DOM_READY`/`LOADED` com essa URL), antes da tela de
    erro do Hyflex. Plugins podem ser injetados nela.
  - [ ] Na queda https → http, o `doUpdateVisitedHistory` da tentativa https chega depois da
    transação http começar e sai como `SAME_DOCUMENT` com a URL https. Inofensivo para a barra
    (a http vem logo depois), mas a classificação está errada.
  - [ ] Troca de hash chama `onPageFinished` (confirmado; regra do Chromium), e `history.back()`
    feito pela página sai como `SAME_DOCUMENT`, não `HISTORY`: `HISTORY` só marca a travessia
    pedida pelo app.
- [ ] **8. Suíte de testes do Hyflex (2026-12-02) — estado para retomar.**
  - Feito: `:hyflex-sample` aceita comandos por intent (`am start -n
    proto.media.hyflex.sample/.SampleActivity --es command <navigate|open|back|forward|reload|stop|play|pause|seekTo|seekBy|observe> --es argument <x>`)
    e loga tudo com a tag `HyflexSample` (inclui `loading true/false`, `media <EVENTO> <pos>`,
    `media discovered`). `LabServer` serve `/lab*` (lab.html), `/media` (media.html; `?session`
    registra media session), `/tone.wav` (60 s gerados), `/slow*` (4 s), `/hang*` (nunca responde),
    `/status/<código>`.
  - Feito: suíte em `tests/hyflex/` (`npm run hyflex`, precisa de `ANDROID_SDK` e do APK do sample
    já compilado): `navigation.test.mjs` (13), `loading.test.mjs` (6, cobre "fica carregando",
    "não abre", "reload não força") e `media.test.mjs` (7). `tests/e2e/lib/devtools.mjs`
    `pageSession` ganhou o parâmetro `packageName`.
  - **Pendente:** a primeira execução da suíte não terminou nesta sessão. Rodar de novo e anotar
    quem falha. Falhas esperadas: "the document is ready before it counts as loaded" (achado 3)
    e "a page that never answers gives up on its own" (o Hyflex não tem timeout próprio; provável
    causa do "fica carregando direto").
  - Feito: testes JUnit com a ordem real dos callbacks (`navigation/DeviceCallbackOrderTest.kt`,
    7 casos) e o caso `LOADED` antes de `DOM_READY` no `DocumentLifecycleTest`. Passam.
  - **Pendente:** testes JUnit do `MediaElementTracker` com as sequências de eventos reais que a
    suíte de mídia mostrar.
  - Nada commitado. Branch `feature/v1.4.0/webviewex-rework`.
  - Primeira execução (2026-12-02): quase tudo caiu no `beforeEach`, esperando
    `url NEW_DOCUMENT .../lab`. Abrir a mesma URL em que já se está chega como `RELOAD`. Corrigido
    em `tests/hyflex/lib/sample.mjs` (`open` aceita `NEW_DOCUMENT|RELOAD`); falta rodar de novo.
    Avaliar se navegar para a mesma URL deve mesmo ser `RELOAD` (o Chromium marca `isReload`).
  - Segunda execução (2026-12-02): 18/27. Corrigido: `LabServer` sem `Range` (seek ia a 0, "ended"
    nunca chegava); `HistoryNavigator.goBack` usa `WebView.goBack()` quando não há entrada de erro
    a pular, porque `goBackOrForward` não anda para a entrada que uma página empilhou sem gesto
    (teste "back from the app skips the entry a page pushed over without a gesture"). Em aberto:
    `navigator.mediaSession` não existe no WebView (o teste dos handlers não vale); status HTTP de
    erro não vira falha (sem `onReceivedHttpError`); `reload()` durante carregamento recarrega a
    página anterior; voltar da tela de erro mira a URL que falhou (`ErrorEntrySkipping` não marca o
    par atual) e cai de novo no erro; sem timeout próprio; `LOADED` antes de `DOM_READY`.
    `gradlew test` pelo Git Bash quebra porque o `PATH` tem uma aspa solta (`GitHub CLI"`).
  - Status HTTP de erro do documento principal (`onReceivedHttpError`) vira `HttpStatus` e chega a
    `onNavigationFailed`, sem tela de erro nem nova tentativa: a página que o servidor mandou fica e
    comita na mesma transação. Resolvido o item "status HTTP de erro não vira falha" acima.
  - Voltar da tela de erro: o título com `hyflex-error:` da tela corrente às vezes ainda não está na
    lista de histórico quando o Voltar chega, e o par (URL que falhou + tela de erro) não era pulado.
    `ErrorEntrySkipping.markCurrent` marca a entrada corrente quando `currentDocumentIsError`.
    Resolvido o item "voltar da tela de erro" acima.
