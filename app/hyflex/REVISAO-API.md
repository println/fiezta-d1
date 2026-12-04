# Revisão da API do Hyflex

Objetivo: quem abre o Hyflex pela primeira vez entende em minutos o que instanciar, o que
mandar, o que escutar e como pôr JavaScript na página. Esta é a revisão, já aplicada.

## O modelo

```
              comandos                         eventos
  app  ───────────────────►  HyflexBrowser  ───────────────►  listeners (Kotlin)
                                  │
                       scripts (add/remove)
                                  │
                                  ▼
                        página (WebView) ◄── sensor (bootstrap.js)
                                  │
                       HyflexView (opcional: só a tela)
```

- **`HyflexBrowser`** é o motor: funciona sem tela, recebe os comandos, emite os eventos e
  guarda os scripts.
- **`HyflexView`** é só a tela: `attach(browser)` e `detach()`.
- O app responde ao que o motor pergunta por **uma** interface, `HyflexPolicy`.

```kotlin
val browser = HyflexBrowser(context, HyflexProfile.ANDROID_AUTO).apply {
    policy = AppPolicy(context)
    texts = AppTexts(context)
}
browser.navigation.addListener(myNavigationListener)
browser.scripts.add(source, RunAt.DOCUMENT_START)
browser.navigation.load("https://youtube.com")
browser.media.play()
hyflexView.attach(browser)
```

## Comandos, agrupados por assunto

Hoje são 50 métodos soltos na `HyflexView`. A proposta é agrupá-los em grupos com nome:

| Grupo | Conteúdo hoje |
|---|---|
| `browser.navigation` | `navigate`, `loadUrl` (×2), `loadData`, `loadDataWithBaseURL`, `open`, `reload`, `stopLoading`, `goBack`/`goForward`/`canGo*`, `goToHistoryEntry`, `clearHistory`, `pinToHttps`, `url`, `title`, `history`, `loading`, `session` |
| `browser.media` | `mediaPlay`/`Pause`/`Stop`/`SeekTo`/`SeekBy`/`NextTrack`/`PreviousTrack`, `observeMedia`, `markMediaInterrupted`, `resumeMediaIfInterrupted`, `playback`, `observeCommand` |
| `browser.page` | `enterKeyboardText`, `sendKeyboardEnter`, `scrollActiveElementIntoView`, `setAspectRatio`, `requestFullScreen`, `exitFullScreen`, `isVideoFullscreen`, `zoomBy`, `setInitialScale`, `capturePage`, `clearFormData`, `flushCookies` |
| `browser.input` | `sendKey(keyCode, metaState)` (aperta e solta), `dispatch(KeyEvent)` (evento cru) |
| `browser.scripts` | `add(source, runAt)` → `PageScript.remove()`, `evaluate(js)` e `addBridge(name, obj)` |
| `HyflexView` | `attach`/`detach`, `requestFocus`, `hasFocus`, `setOnKeyListener`, `setBackgroundColor`, `bindVideoChrome`/`unbindVideoChrome`, `screenView` |

Com isso somem os prefixos repetidos (`mediaPlay` vira `media.play()`) e cada grupo cabe
numa tela.

## Eventos, divididos por assunto

O `HyflexListener` tem 20 eventos num balde só. Proposta:

| Listener | Eventos |
|---|---|
| `NavigationListener` | `onStarted`, `onUrlChanged`, `onFinished`, `onFailed`, `onLoadingChanged`, `onSchemeFallback`, `onExternalLinkBlocked`, `onMainFrameRequested` |
| `DocumentListener` | `onStage(stage, documentId, url)` |
| `MediaListener` | `onStateChanged`, `onElementEvent`, `onPlaybackVerdict` |
| `LifecycleListener` | `onViewCreated`/`Destroying`/`Destroyed`/`Recreated`, `onRenderModeChanged`, `onEnvironmentEnded` |
| `PageListener` | `onIconReceived`, `onUnhandledKeyEvent` |

Cada grupo de comandos tem o seu listener (`browser.navigation.addListener(...)`), então
o lugar onde se manda e o lugar onde se escuta têm o mesmo nome.

## Ciclo do documento: o Kotlin observa, o JS só é reserva

O androidx.webkit 1.14+ tem `NavigationListener`/`WebNavigationClient`, que avisa em Kotlin,
só no frame principal e no máximo uma vez por página:

- o início, os redirecionamentos e o fim da navegação;
- `onPageDomContentLoadedEventFired`, `onPageLoadEventFired` e a primeira pintura.

O `:hyflex` não usa `androidx`, então o acesso é por reflexão ao provedor da WebView (feature
`NAVIGATION_LISTENER`), como o document-start. Com isso:

| Estado | Fonte principal | Reserva (WebView antiga) |
|---|---|---|
| `COMMITTED` | `onPageStarted` | — |
| `DOM_READY` | `NavigationListener` (DOMContentLoaded) | sensor JS (`readyState`) |
| `LOADED` | `NavigationListener` (load) / `onPageFinished` | sensor JS |
| `ROUTE_CHANGED` | `doUpdateVisitedHistory` sem documento novo | sensor JS |
| `IDLE` | sensor JS (regra nossa: 400 ms sem mudança no DOM) | — |

`STARTING` e `STARTED` saem do ciclo: eram o sensor relatando o próprio nascimento. O
início do documento passa a ser um momento de **script**, e não um estado.

## Scripts: o momento segue os nomes do Chrome

`browser.scripts.add(source, runAt)` com
`runAt = DOCUMENT_START | DOCUMENT_END | DOCUMENT_IDLE`, como nos content scripts do Chrome:

- `DOCUMENT_START` roda antes de qualquer script da página, pelo document-start do provedor.
  Sem ele, roda no `COMMITTED`.
- `DOCUMENT_END` roda no `DOM_READY`.
- `DOCUMENT_IDLE` roda no `IDLE`, e é o padrão.

`add` devolve um `PageScript`. Seu `remove()` vale a partir do próximo documento: não desfaz
o que o script já fez na página atual, como o `ScriptHandler` do androidx.webkit e o
`removeScriptToEvaluateOnNewDocument` do CDP.

## Como os outros fazem

| Projeto | Motor × tela | Eventos | Scripts |
|---|---|---|---|
| GeckoView | `GeckoSession` × `GeckoView.setSession()` | um delegate por assunto | WebExtension |
| Mozilla android-components | `EngineSession` × `EngineView.render()` | um `Observer` único | WebExtension |
| androidx.webkit | — | `NavigationListener` | `addDocumentStartJavaScript` → `ScriptHandler.remove()` |
| CDP / Puppeteer | `Page` | `page.on(...)` | `addScriptToEvaluateOnNewDocument` → id → `remove...(id)` |
| Extensões do Chrome | — | — | `registerContentScripts({ runAt })` / `unregisterContentScripts` |

O Hyflex segue o GeckoView em motor × tela e nos eventos por assunto, o androidx.webkit e o
CDP no handle com `remove()`, e o Chrome nos nomes do `runAt`.

## Entrada de teclas: um funil só, como o Chrome

`browser.input` entrega uma tecla à página pelo mesmo caminho da tecla física:
`WebView.dispatchKeyEvent`, que no Chromium passa pelo `ImeAdapter` e vira um `KeyboardEvent`
confiável (`isTrusted = true`, conta como ação do usuário). A tecla simulada (sample, teste,
volante convertido pelo app) e a real do carro ou do joystick não se distinguem na página, e o
`onKey` da tela e o gearhead do carro também a veem. Sem `WebView`, o comando não faz nada.

```kotlin
browser.input.sendKey(KeyEvent.KEYCODE_DPAD_DOWN)
browser.input.sendKey(KeyEvent.KEYCODE_TAB, KeyEvent.META_SHIFT_ON)
browser.input.dispatch(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_ENTER))
```

| Quem | Injeção de tecla |
|---|---|
| Windows | `SendInput(INPUT[])`: código + `KEYEVENTF_KEYUP`; apertar = down + up |
| CEF | `CefBrowserHost::SendKeyEvent(CefKeyEvent)`: tipo, código, modificadores |
| Electron | `webContents.sendInputEvent({ type, keyCode, modifiers })` |
| CDP / Puppeteer | `Input.dispatchKeyEvent`: entra no mesmo `RenderWidgetHost` da tecla real |
| GeckoView | sem API: é uma `View`, a tecla entra pelo `dispatchKeyEvent` |

O Hyflex segue o mesmo desenho com os tipos do Android: o código é `KeyEvent.KEYCODE_*`, os
modificadores são o `metaState` e o evento cru é o próprio `KeyEvent`. Texto não é tecla: fica
em `page.enterText`. O pedido de tela cheia usa `input.sendKey(KEYCODE_F10)` para ganhar a
ativação transitória que o `requestFullscreen()` exige.

## O que o motor pergunta ao app

Hoje `HyflexHost` e `HyflexDelegate` dividem o papel sem critério. Os dois viram uma
interface só, a `HyflexPolicy`, toda com padrão:

| Hoje | Proposta |
|---|---|
| `HyflexHost.prefersDesktop`, `stripWebViewMarker`, `thirdPartyCookiesAllowed`, `isDebuggable` | `HyflexPolicy` (preferências) |
| `HyflexHost.isRequestBlocked`, `microphoneAllowed`, `rememberMicrophoneAllowed` | `HyflexPolicy` (decisões) |
| `HyflexDelegate.initialUrl`, `fallbackUrl`, `onRenderProcessGone`, `askMicrophone`, `pageSpeechRecognizer` | `HyflexPolicy` (respostas) |
| `HyflexHost.onRequestBlocked` | sai: é evento, vai para `NavigationListener.onRequestBlocked` |

A aparência fica separada: `HyflexTexts` perde o `theme()` e passa a ser só texto, e o
`HyflexTheme` vira propriedade própria (`browser.theme`).

## Nomes internos que enganam

| Hoje | Proposta | Por quê |
|---|---|---|
| `ScriptHost` | `PageScripts` | não hospeda nada, roda e guarda scripts |
| `KeepsPageVisible` | apagar ou incorporar ao gearhead | só o gearhead implementa |
| `GuardAction` | `ScreenTransitionAction` | é a saída do `ScreenTransitionGuard` |
| `AutoHostMachine` / `AutoHostState` | `CarHostMachine` / `CarHostState` | "Auto" sozinho não diz nada |
| `GearheadEvidence.kt` | `CarSignals.kt` | o arquivo guarda os sinais do carro |
| `PopupsAndExternalApps` | `WindowsAndExternalApps` | trata janelas novas, não só popups |
| `JavascriptCallback` (bridge `nativecallbacks`) | `PageCallbacks` | o nome descreve a técnica, não o papel |
| `api/BrowserSession.kt` (4 tipos) | um tipo por arquivo | o nome do arquivo esconde três dos quatro tipos |
| `PageControls.kt` | entra em `browser.page` | |
| `webviewsetup/BrowserClients` | `webviewsetup/WebViewClients` | são os clients da WebView |

## Ordem sugerida

1. `HyflexBrowser` e `HyflexView` separados; comandos em grupos (`navigation`, `media`,
   `page`, `scripts`).
2. `browser.scripts.add/remove` com `runAt`; o `PluginInjector` passa a usá-lo; o ciclo
   ganha o `NavigationListener` nativo; `STARTING`/`STARTED` saem.
3. Listeners por assunto; `HyflexPolicy`; tema fora dos textos.
4. Renomeações internas.

Cada passo compila e passa nos testes sozinho. O Fiezta acompanha em cada passo
(`CarPlayer`, `WebViewPhoneFragment`, `BrowserMenuPopup`, `CarSettingsPanel`,
`TweaksScreen`, `shared/hyflex/`), assim como o sample e o README do Hyflex.
