# Fiezta Media player

The media app Android Auto sees: a `MediaBrowserServiceCompat` named "Fiezta Media" whose session
receives the car's media keys (steering wheel, card buttons, Bluetooth) and hands them to the app.
Package `proto.media.fiezta.player`.

It holds no media of its own. Nothing plays here, there is no browse tree and no real metadata: it
is a key hook with a media session around it. Today the player screens of
`docs/user-stories/player/01-player.md` are not served by it.

## Pieces

| Piece | What it is |
|---|---|
| `PlayerService` | the exported `MediaBrowserService` declared in this module's manifest, with its icon and the "Fiezta Media" name; it owns one `MediaSessionCompat`, always active |
| `PlayerKeyListener` | the port: `onKey(event): Boolean`, registered with `PlayerService.addKeyListener` |

`PlayerService` depends only on `com.android.support:support-media-compat`: no app code, no browser
and no Hyflex. The app registers its listener in `MyApplication` and decides where a key goes (the
car browser in front, or a media `CarEvent` when it plays in the background).

## How a key flows

```
 car / Bluetooth / card ──► MediaSessionCompat ──► PlayerService ──► PlayerKeyListener(s) ──► app
                                                         │
                                                         └── nobody took it: default
```

- `onMediaButtonEvent` passes the raw `KeyEvent` on, so long presses and repeats reach the listeners
  as they happened (the wheel gestures are built from them).
- `onPlay`, `onPause`, `onStop`, `onSkipToNext`, `onSkipToPrevious` (card buttons, voice) become a
  synthetic key press, down then up, of the matching `KEYCODE_MEDIA_*`.
- The same key can arrive twice (as a media button and through a callback): the last 32 keys are
  remembered by code, action and times, and a repeat is dropped.
- When no listener takes a key, the default only flips the published state between `PLAYING` and
  `PAUSED`, so the card button stays in step. The session starts as `PLAYING`.

## What stays out

Real playback state, metadata, queue and the media server (`app/daybreak/`) are not here. The
session advertises a fixed set of actions (play, pause, play/pause, stop, next, previous) so Android
Auto keeps sending them.
