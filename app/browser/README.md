# Fiezta browser

`:browser` is Fiezta D1's browser, on the phone and in the car: Hyflex (`app/hyflex/`) set up with
Fiezta's plugins, search engines, settings, history, bookmarks and site data. It is split into a
shared core and one screen per environment, and the app depends only on `:browser`.
Package `proto.media.fiezta.browser`.

## Modules

```
                     :browser  (phone + car browser, what the app uses)
                    /         \
        :browser-phone       :browser-car
          (AndroidX)          (android.support, aauto-sdk)
                    \         /
                   :browser-core
                    /         \
               :hyflex       :plugins
```

| Module | Folder | What it holds |
|---|---|---|
| `:browser-core` | `core/` | `FieztaBrowser` and everything both screens share: settings, bookmarks (Realm), history (SQLite), site data, permissions, search suggestions, ad block, key handling, the plugin and search assets |
| `:browser-phone` | `phone/` | the phone screen: `PhoneBrowserFragment`, menu, site info, settings, history, bookmarks and plugin screens |
| `:browser-car` | `car/` | the car screen: `CarBrowserFragment`, toolbar, quick menu, fullscreen controls, keyboard, voice, dialogs, settings panel, safety warning |
| `:plugins` | `plugins/` | the per-site plugin engine (`support/plugins`) and the OpenSearch engines (`support/search`), pure Kotlin |
| `:browser` | `.` | the browser as a whole: it exposes the phone and car screens (and through them the core) to the app |

Dependencies point down only. `:browser-core` knows neither screen; `:plugins` knows nothing of
Android or Hyflex.

## The island rule

The car screen runs inside `CarActivity` of the unofficial `aauto-sdk`, which is bound to
`android.support.v4.app.FragmentManager`. So:

- `:browser-car` imports `android.support`, never `androidx`;
- `:browser-phone` imports `androidx`, never `android.support`;
- `:browser-core` and `:plugins` import neither.

Some duplication between the two screens (bookmarks, settings) is the price of this rule, not an
oversight.

## `FieztaBrowser`

`FieztaBrowser` is a `HyflexView` that owns its `HyflexBrowser` (`hyflex`). It is built only by
`FieztaBrowser.createPhone(context)` or `createCar(context)`; the two differ in the Hyflex profile
(`PHONE` or `ANDROID_AUTO`), the plugin environment (`PluginEnv.PHONE`/`CAR`), the home page and the
car's `nativecallbacks` bridge.

What it adds to Hyflex:

- **Policy, theme and texts.** `FieztaBrowserPolicy` answers `HyflexPolicy` from the settings
  (desktop mode, cookies, ad block per host, microphone through a `MicrophonePrompt` the screen
  provides). Theme, CSS variables and video posters come from the app's palette.
- **Plugins.** A `PluginInjector` follows Hyflex's document stages and injects the plugins that
  match the URL; the `fieztaplugins` bridge carries the page's handlers back. Steering-wheel moves
  reach plugins through `dispatchDpad`.
- **Search.** `searchEngines` is loaded from `assets/search/`; a query that is not a URL goes to the
  fallback engine.
- **Records.** Each finished page records its host (site data), a history entry and flushes cookies.
- **Keys.** `dispatchKey` offers the key to `keyHandlers` (a `KeyHandlerChain`) first and only then
  to the page.
- **Screen.** `showIn(slot)` attaches it to a screen; `removeFromScreen()` detaches it. The browser
  itself outlives the screen.

`BrowserTabs` tracks the two tabs (`PHONE`, `CAR`) so a URL can be sent from one to the other.

## The screens

Both are open classes the app subclasses; they hold UI only and talk to `FieztaBrowser`.

- **Phone.** `PhoneBrowserFragment` (AndroidX) is the Firefox Focus-style screen. What belongs to the
  app (warnings, app settings) comes back through `PhoneBrowserMenu`.
- **Car.** `CarBrowserFragment` (abstract, `android.support`) asks for the `FieztaBrowser` to show and
  the app info; `play`, `pause`, `saveState` and `onDpad` are the app's hooks. What only the screen
  can do comes back through `CarBrowserUi`.
- **Steering wheel.** Every wheel gesture becomes a `CarEvent` on the `CarEventBus`. The overlay that
  took focus (menu, dialog, keyboard) gets it; otherwise it goes to the browser, translated into a
  media event while something is playing.

## What stays out

Media sessions, the notification, the player service and the media server (`app/daybreak/`) are not
part of the browser. The browser plays; the app turns that into Android media.

## Tests

JUnit for the pure rules: `core/src/test/` (bookmarks, history days, permissions, settings, site
data, suggestions), `car/src/test/` (event bus, fullscreen, menu placement, toolbar, voice) and
`plugins/src/test/` (manifests, activation, injection, voice, search engines). End-to-end:
`app/samples/browser/`.
