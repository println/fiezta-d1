# Fiezta Media player

The media app Android Auto sees: a `MediaBrowserServiceCompat` named "Fiezta Media" whose session
receives the car's media keys (steering wheel, card buttons, Bluetooth) and hands them to the app.
Package `proto.media.fiezta.player`.

It holds no media of its own and nothing plays here: it shows what it is told to show and hands
the car's keys and commands on. There is no browse tree. Today the player screens of
`docs/user-stories/player/01-player.md` are not served by it.

## Pieces

| Piece | What it is |
|---|---|
| `PlayerService` | the exported `MediaBrowserService` declared in this module's manifest, with its icon and the "Fiezta Media" name; it owns one `MediaSessionCompat`, always active |
| `PlayerKeyListener` | the port for raw keys: `onKey(event): Boolean`, registered with `PlayerService.addKeyListener` |
| `PlayerCommandListener` | the port for the card's and voice's commands (`onPlay`, `onPause`, `onSeekTo`, `onPlayFromSearch`…), registered with `PlayerService.addCommandListener` |
| `NowPlaying` | what the card shows: state, title, artist, artwork URL, duration, position, speed, when the position was measured, actions, error. `PlayerService.publish(nowPlaying)` |

`PlayerService` depends only on `com.android.support:support-media-compat`: no app code, no
browser, no Hyflex and no Daybreak. The app registers its listeners in `MyApplication`: keys go to
the car browser in front, or become a media `CarEvent` in the background; commands and what is
playing go through the app's Daybreak client (`PlayerMediaClient`).

## How a key flows

```
 car / Bluetooth ──► MediaSessionCompat ──► PlayerService ──► PlayerKeyListener(s) ──► app
 card / voice    ──►                                      └──► PlayerCommandListener(s) ──► app
```

- `onMediaButtonEvent` passes the raw `KeyEvent` on, so long presses and repeats reach the listeners
  as they happened (the wheel gestures are built from them).
- `onPlay`, `onPause`, `onStop`, `onSkipToNext`, `onSkipToPrevious`, `onFastForward`, `onRewind`
  (card buttons, voice) go to the command listeners; with none registered they become a synthetic
  key press, down then up, of the matching `KEYCODE_MEDIA_*`. `onSeekTo` and `onPlayFromSearch`
  only go to the command listeners.
- The same key can arrive twice (as a media button and through a callback): the last 32 keys are
  remembered by code, action and times, and a repeat is dropped.
- Next and previous keys nobody takes become a command: a tap is `onSkipToNext`/`onSkipToPrevious`
  on release, a hold is `onFastForward`/`onRewind` once, on the first repeat (`SkipKeyGesture`).
- Any other key nobody takes goes to `MediaSessionCompat`'s default handling.

## What it shows

- `publish` can be called from any thread; it is applied on the main thread, and kept for when the
  service starts.
- The metadata is set only when title, artist, duration or artwork change. An empty title shows
  "Fiezta Media".
- The artwork is downloaded off the main thread and cropped to a square of at most 256 px, as a
  bitmap: Android Auto draws the card around a square cover, ignores larger ones, and a published
  artwork URI would make it fetch the original instead.
- The playback state carries the position and the time it was measured (`elapsedRealtime`), so
  Android Auto moves the bar by itself. Play/pause, next and previous are always offered, or Android
  Auto stops sending the steering wheel's keys; the rest follow `NowPlaying.actions`.

## What stays out

The queue, the browse tree and the media server itself (`app/daybreak/`).
