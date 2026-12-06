# Daybreak

A media remote-control library, shaped like DLNA: one **renderer** plays, one **server** keeps the
session, many **clients** read the state and send commands. Pure Kotlin: no `android.*`, no `R`,
nothing from Fiezta. Package `proto.media.daybreak`.

The behaviour it answers to is `docs/user-stories/player/02-media-server.md` (MS-1 to MS-9). The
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
interface ClientHandle  { val state: MediaStateDto; fun play(); /* …ten verbs… */ }
interface SlotStore     { fun load(): MediaSnapshotDto?; fun save(snapshot); fun clear() }
interface HistoryStore  { fun load(): List<HistoryEntryDto>; fun append(entry); fun removeOlderThan(playedAtMillis) }
interface MediaLog      { fun debug(message: String); fun error(message: String, cause: Throwable?) }
```

| Commands (`ClientHandle`) | `play`, `pause`, `stop`, `skipToNext`, `skipToPrevious`, `fastForward`, `rewind`, `seekTo(ms)`, `skipToQueueItem(id)`, `open(uri)` (reaches the renderer as `Open(uri, positionMillis)`) |
|---|---|
| **Renderer events** (`RendererEventDto`) | `Read(reading)`, `QueueRead(queue)`, `AvailabilityChanged(ABSENT/STARTING/LOADING/READY)` |
| **Renderer procedures** (`MediaSession`) | `slot` (what to carry on with, read when starting), `report` |

## The state

`MediaStateDto` is one object: `playback` (`NONE`, `CONNECTING`, `BUFFERING`, `PLAYING`, `PAUSED`,
`STOPPED`), `renderer` (id and availability), `track`, `progress` (position, duration,
speed and `updatedAtMillis`), `capabilities` (the allowed `MediaAction`s), `queue` and `history`.

`playback` is decided in this order (`server/StateProjection`):

1. the renderer starting → `CONNECTING`;
2. no reading yet → `NONE` with an empty track;
3. a `play`/`pause` echo still within `ServerPolicy.commandTimeoutMillis` (2 s) → `PLAYING`/`PAUSED`;
4. stopped by a command → `STOPPED`;
5. renderer absent → `PAUSED` with the last track (`NONE` without one);
6. renderer loading → `BUFFERING`;
7. otherwise what the reading says.

Capabilities: `PLAY`, `PAUSE`, `STOP`, `FAST_FORWARD`, `REWIND` always;
`SKIP_TO_NEXT`/`SKIP_TO_PREVIOUS` only when the reading says so; `SKIP_TO_QUEUE_ITEM` with a
non-empty queue; `SEEK_TO` only with a known duration and a present renderer.
A `seekTo` is optimistic: the requested position wins until the next reading.

## Rules you can't see by reading the code

- **Callbacks run holding the session's monitor.** `MediaClient.onEvent` and
  `MediaRenderer.execute` must not block: no network, disk or waiting on another thread inside.
  Re-entry from the same thread is fine; a client that throws is dropped and the others still
  get the event. Server and session share one monitor, because two would deadlock.
- **Position is not an event.** The session broadcasts only when something besides the position
  changes; whoever wants the position reads `handle.state` and extrapolates from
  `progress.updatedAtMillis`. This is UPnP `AVTransport`'s moderated eventing.
- **The slot is the server's, not a renderer's.** Registering another `id` gets a new session that
  finds the slot; registering the same `id` again returns the same session.
- **A command with the renderer absent is dropped**, with no pending-intent queue. Bringing the
  player back is the renderer's job.
- **Stop is not pause.** `Stop` leaves the session in `STOPPED` until the page plays again or the
  track changes, not on the next paused reading.
- **Restarting the track is not a wire command.** The renderer gets `SkipToPrevious` and decides
  whether to go back or restart: it knows the position and the medium.
- **Only a snapshot is persisted** (`MediaSnapshotDto`: URI, track, position, duration, queue),
  never the live state, so a cold start never claims to be playing. It is saved when the track has
  metadata; throttling is the store's job. A store that throws is logged and the session starts
  empty.
- **The server never decides to play.** A starting renderer reads `session.slot` and decides:
  the car's resumes an `interrupted` media (position short of the duration, or no duration), the
  phone's shows it ready and waits. Pausing on purpose counts as interrupted.
- **History entries are plays, not tracks.** A URI that keeps playing for `HISTORY_MIN_PLAY_MILLIS`
  (20 s) adds an entry with the metadata shown at that moment (URI, track, duration, time), so an
  ad before the media does not become one; pausing and playing it again does not add another,
  playing it after another URI does. The time is the server's `wallClock`, not `clock`, so it survives a reboot. Newest first,
  kept `HISTORY_RETENTION_MILLIS` (90 days), pruned when the server starts.
  A failing history store is logged; the in-memory history still works.
- **Log levels.** `error`: client throwing, slot or history store failure. `debug`: renderer
  registered or replaced, client connected or gone, command sent or dropped, availability change,
  session closed. Readings and state publishing are not logged.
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
  mute (`RenderingControl`). No scenario needs them: volume is the system's, because the renderer is
  local; shuffle and repeat are page controls.

## Tests

`src/test/kotlin/proto/media/daybreak/`: 83 JUnit cases, with renderer, client, slot and history store, log and clock
doubles in `TestDoubles.kt`.
