# Daybreak

A media remote-control library, shaped like DLNA: one **renderer** plays, one **server** keeps the
session, many **clients** read the state and send commands. Pure Kotlin: no `android.*`, no `R`,
nothing from Fiezta. Package `proto.media.daybreak`.

The behaviour it answers to is `docs/user-stories/player/02-media-server.md` (MS-1 to MS-7). The
design and the reasoning are in `docs/plans/46-framework-de-midia-cliente-servidor.md`.

## Roles

| Role | How many | What it does |
|---|---|---|
| **renderer** | one | actually plays; runs commands and reports what happens |
| **server** | one | the entry point; holds the session and broadcasts to clients |
| **client** | many | reads the state and asks for things |

The **session** is the single source of truth. It is born when a renderer registers, belongs to
it while it stays registered, and decides nothing: it keeps the state, reconciles intent with
truth and routes. The ends decide.

## Three kinds of call

- **Procedure**, synchronous read: `server.state`, `handle.state`, `session.state`,
  `session.pendingCommand`.
- **Command**, client → session → renderer. The client calls a verb (`handle.pause()`);
  `MediaCommandDto` is what travels inside and reaches `MediaRenderer.execute`. Users never build one.
- **Event**, renderer → session → every client: `session.report(RendererEventDto)` goes in,
  `MediaEventDto.StateChanged` comes out.

## Contracts

The library implements none of them.

```kotlin
interface MediaRenderer { val id: String; fun execute(command: MediaCommandDto) }
interface MediaClient   { fun onConnected(handle: ClientHandle); fun onEvent(event: MediaEventDto) }
interface ClientHandle  { val state: MediaStateDto; fun play(); /* …ten verbs… */ fun disconnect() }
interface SessionStore  { fun load(rendererId: String): MediaSnapshotDto?; fun save(…); fun clear(…) }
interface MediaLog      { fun debug(message: String); fun error(message: String, cause: Throwable?) }
```

| Commands (`ClientHandle`) | `play`, `pause`, `stop`, `skipToNext`, `skipToPrevious`, `fastForward`, `rewind`, `seekTo(ms)`, `playFromSearch(query)`, `skipToQueueItem(id)` |
|---|---|
| **Renderer events** (`RendererEventDto`) | `Read(reading)`, `QueueRead(queue)`, `HistoryRead(entries)`, `AvailabilityChanged(ABSENT/STARTING/LOADING/READY)`, `Preparing(label)` (`null` ends it), `Failed(message)` (`null` clears it), `Interrupted(flag)` |
| **Renderer procedures** (`MediaSession`) | `report`, `expect(command)` (the renderer acted on its own, e.g. paused when leaving car mode: the optimistic echo applies without a command going back), `close` |

## The state

`MediaStateDto` is one object: `playback` (`NONE`, `CONNECTING`, `BUFFERING`, `PLAYING`, `PAUSED`,
`STOPPED`, `ERROR`), `renderer` (id and availability), `track`, `progress` (position, duration,
speed and `updatedAtMillis`), `capabilities` (the allowed `MediaAction`s), `queue`, `history`,
`audible` and `errorMessage`.

`playback` is decided in this order (`server/StateProjection`):

1. a failure → `ERROR`;
2. preparing (e.g. a voice search) or the renderer starting → `CONNECTING`;
3. the page has no track → `STOPPED` with an empty track (`NONE` before any reading);
4. a `play`/`pause` echo still within `ServerPolicy.commandTimeoutMillis` (2 s) → `PLAYING`/`PAUSED`;
5. stopped by a command → `STOPPED`;
6. interrupted with the renderer present → `CONNECTING`;
7. renderer absent → `PAUSED` with the last track (`NONE` without one);
8. renderer loading → `BUFFERING`;
9. otherwise what the reading says.

Capabilities: `PLAY`, `PAUSE`, `STOP`, `FAST_FORWARD`, `REWIND` and `PLAY_FROM_SEARCH` always;
`SKIP_TO_NEXT`/`SKIP_TO_PREVIOUS` only when the reading says so; `SKIP_TO_QUEUE_ITEM` with a
non-empty queue; `SEEK_TO` only with a known duration, a present renderer and nothing preparing.
A `seekTo` is optimistic: the requested position wins until the next reading.

## Rules you can't see by reading the code

- **Callbacks run holding the session's monitor.** `MediaClient.onEvent` and
  `MediaRenderer.execute` must not block: no network, disk or waiting on another thread inside.
  Re-entry from the same thread is fine; a client that throws is disconnected and the others still
  get the event. Server and session share one monitor, because two would deadlock.
- **Position is not an event.** The session broadcasts only when something besides the position
  changes; whoever wants the position reads `handle.state` and extrapolates from
  `progress.updatedAtMillis`. This is UPnP `AVTransport`'s moderated eventing.
- **Registering another `id` inherits nothing**: not the session, not the previous renderer's
  snapshot. Registering the same `id` again returns the same session.
- **A command with the renderer absent is dropped**, with no pending-intent queue. Bringing the
  player back is the renderer's job.
- **Stop is not pause.** `Stop` leaves the session in `STOPPED` until the page plays again or the
  track changes, not on the next paused reading.
- **Restarting the track is not a wire command.** The renderer gets `SkipToPrevious` and decides
  whether to go back or restart: it knows the position and the medium.
- **Only a snapshot is persisted** (`MediaSnapshotDto`: track, position, duration, queue), never the
  live state, so a cold start never claims to be playing. It is saved when the track has metadata;
  throttling is the store's job. A store that throws is logged and the session starts empty.
- **Log levels.** `error`: renderer failure, client throwing, store failure. `debug`: renderer
  registered or replaced, client connected or gone, command sent or dropped, availability change,
  preparing, session closed. Readings and state publishing are not logged.
- **Every default lives in `config/MediaDefaults`.** No loose numbers in the code.

## Where the decisions came from

Remote player control is a solved problem. These six were taken from open standards:

| What | From |
|---|---|
| Connecting delivers the whole state, and the subscriber exists **before** the first event | GENA: `SUBSCRIBE` answers with the `SID`, and the initial event with every evented variable comes after. Hence `onConnected(handle)` |
| Position is a query, not an event | `AVTransport`: continuously changing variables stay out of `LastChange`; the control point calls `GetPositionInfo` at its own pace |
| The possible actions are part of the state | `AVTransport`'s `CurrentTransportActions` and Spotify's `actions.disallows`, the same list inverted. Hence `CapabilitiesDto` is a `Set<MediaAction>` |
| The state says **when** it was measured | Spotify's `timestamp`, `PlaybackStateCompat`'s `updateTime`. Hence `MediaProgressDto.updatedAtMillis` |
| The state says **which** renderer is playing | Spotify's `device` object (`id`, `is_active`). Hence `RendererDto` |
| A broken subscriber does not blind the others | GENA: a failed `NOTIFY` does not stop delivery to the rest, and the failing subscription is dropped |

One active device at a time, with an id, is the Spotify Connect model, without moving state between
devices, which is left out on purpose.

- [UPnP Device Architecture 1.1](https://upnp.org/specs/arch/UPnP-arch-DeviceArchitecture-v1.1.pdf): discovery, control and GENA eventing
- [UPnP AVTransport:1 Service Template](https://upnp.org/specs/av/UPnP-av-AVTransport-v1-Service.pdf): `TransportState`, `LastChange`, `CurrentTransportActions`, `GetPositionInfo`
- [UPnP RenderingControl:1 Service Template](https://upnp.org/specs/av/UPnP-av-RenderingControl-v1-Service.pdf): volume and mute, not supported yet
- [Spotify Web API: Get Playback State](https://developer.spotify.com/documentation/web-api/reference/get-information-about-the-users-current-playback): the state object, `device`, `timestamp`, `actions.disallows`
- [Spotify Engineering: Spotify's Player API](https://engineering.atspotify.com/2022/04/spotifys-player-api): the Connect model, a device list and commands with a target

## Not there yet

- Shuffle and repeat (`AVTransport` `PlayMode`, Spotify `shuffle_state`/`repeat_state`), volume and
  mute (`RenderingControl`), and a "play this" command (`SetAVTransportURI`, `context_uri`). No
  scenario needs them: volume is the system's, because the renderer is local; shuffle and repeat are
  page controls; and nothing would send "play this" while the browse tree serves one item.
- **MS-4**: resuming after an interruption is decided by the renderer, not by the server. The
  session restores the last track, but never tells the renderer to play.

## Tests

`src/test/kotlin/proto/media/daybreak/`: 78 JUnit cases, with renderer, client, store, log and clock
doubles in `TestDoubles.kt`.
