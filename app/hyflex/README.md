# Hyflex

A browser engine on top of Android's `WebView`. `HyflexBrowser` is the engine (no screen), `HyflexView` shows it. Nothing outside the library touches the raw `WebView`.

## Quick start

```kotlin
val browser = HyflexBrowser(context).apply {
    policy = MyPolicy          // optional: user agent, cookies, blocking, microphone
    searchUrl = { q -> "https://duckduckgo.com/?q=" + URLEncoder.encode(q, "UTF-8") }
}
hyflexView.attach(browser)     // HyflexView is a FrameLayout in your layout
browser.navigation.load("example.com")

// when done
browser.destroy()
```

`load` takes a URL or a search term: it tries `https` first, falls back to `http` once per host, and sends anything that is not a URL to `searchUrl`.

## Commands

| Group | Examples |
|---|---|
| `navigation` | `load`, `reload`, `stop`, `goBack`, `goForward`, `canGoBack` |
| `media` | `play`, `pause`, `seekBy`, `nextTrack`, `previousTrack` |
| `page` | `requestFullScreen`, `exitFullScreen`, `setAspectRatio`, `zoomBy`, `flushCookies` |
| `input` | `sendKey(keyCode)`, `dispatch(keyEvent)` (trusted keys, like a hardware key) |
| `scripts` | `add(js, RunAt)`, `evaluate(js)`, `addBridge(name, obj)` |

`media` works on any page: it uses the page's `navigator.mediaSession` handlers, or its main `<video>`/`<audio>` when there are none.

## Events

One listener per group, every method optional:

```kotlin
browser.navigation.addListener(object : NavigationListener {
    override fun onPageFinished(url: String?, isErrorDocument: Boolean) { … }
})
browser.page.addListener(…)     // PageListener: document stages, icon, unhandled keys
browser.media.addListener(…)    // MediaListener: media state, playback verdict
browser.addListener(…)          // BrowserListener: view created/destroyed, render mode
```

## Scripts

```kotlin
val script = browser.scripts.add("console.log('hi')", RunAt.DOCUMENT_START)
script.remove()
```

`RunAt` is `DOCUMENT_START`, `DOCUMENT_END` or `DOCUMENT_IDLE`. Scripts run again on every document.

## Customizing

- `policy: HyflexPolicy`: desktop mode per host, request blocking, third-party cookies, microphone.
- `texts: HyflexTexts` and `theme: HyflexTheme`: strings and colors of the error page.
- `cssVariables: Map<String, String>`: set on `:root` of every page at document start. Hyflex knows no names; use your own:
  ```kotlin
  browser.cssVariables = mapOf("--app-accent" to "#FA089D", "--app-gradient" to "linear-gradient(90deg, #FA089D, #02CCFE)")
  ```
  ```css
  .selected { background: var(--app-accent); }
  ```
- `videoPoster: () -> Bitmap?`: image shown while a video has no frame (transparent by default). Chromium caches it per renderer process.

## Android Auto

`HyflexBrowser(context, HyflexProfile.ANDROID_AUTO)` keeps the page alive without a screen (an off-screen window), uses the compact error page and asks before opening external apps.

## Fullscreen video

```kotlin
hyflexView.bindVideoChrome(nonVideoView, fullscreenContainer, loadingView)
```

The page's fullscreen requests land in `fullscreenContainer`. `page.requestFullScreen()` sends a real key first, because the page only accepts fullscreen after user activation.

## Design notes

### How others do it

| Project | Engine × screen | Events | Scripts |
|---|---|---|---|
| GeckoView | `GeckoSession` × `GeckoView.setSession()` | one delegate per subject | WebExtension |
| Mozilla android-components | `EngineSession` × `EngineView.render()` | a single `Observer` | WebExtension |
| androidx.webkit | — | `NavigationListener` | `addDocumentStartJavaScript` → `ScriptHandler.remove()` |
| CDP / Puppeteer | `Page` | `page.on(...)` | `addScriptToEvaluateOnNewDocument` → id → `remove...(id)` |
| Chrome extensions | — | — | `registerContentScripts({ runAt })` / `unregisterContentScripts` |

Hyflex follows GeckoView in engine × screen and per-subject events, `androidx.webkit` and CDP in the
handle with `remove()`, and Chrome in the `runAt` names.

### Where each document stage comes from

| Stage | Main source | Fallback (old WebView) |
|---|---|---|
| `COMMITTED` | `onPageStarted` | — |
| `DOM_READY` | `androidx.webkit` `NavigationListener` (DOMContentLoaded) | `bootstrap.js` (`readyState`) |
| `LOADED` | `NavigationListener` (load) / `onPageFinished` | `bootstrap.js` |
| `ROUTE_CHANGED` | `doUpdateVisitedHistory` without a new document | `bootstrap.js` (`navigation.currententrychange`, else `pushState`/`replaceState`/`popstate`/`hashchange`) |
| `IDLE` | `bootstrap.js`: 400 ms without DOM changes | — |

### Key input: one funnel

`browser.input` goes through `WebView.dispatchKeyEvent`, the path of a physical key, which Chromium
turns into a trusted `KeyboardEvent` (`isTrusted = true`, counts as user activation). A simulated
key and a real one look the same to the page, the screen's `onKey` and the Android Auto gearhead.
Others do the same: Windows `SendInput`, CEF `SendKeyEvent`, Electron `sendInputEvent`, CDP
`Input.dispatchKeyEvent`; GeckoView has no API and takes the key through `dispatchKeyEvent` too.
