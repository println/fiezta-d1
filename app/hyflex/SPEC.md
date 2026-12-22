# Hyflex Media State Specification

What `MediaListener.onMediaStateChanged` delivers (`api/MediaState.kt`), as decided today by
`assets/hyflex/bootstrap.js` (`electMedia`, `presenceOf`, `playbackOf`, `mediaSnapshot`,
`publishMediaState`) and parsed by `media/MediaStateReading.kt`.

## The elected element

Every reading describes one `<video>` or `<audio>`: the elected element.

- The previous elected element is kept while it is still in the document and has not ended,
  even if it lost its source.
- Otherwise the largest audible one (playing, not muted, volume > 0), then the largest with data
  (`readyState > 0`), then the largest with a source.
- No element → presence `NONE`.

## Presence

| Value | Means | Rule |
|---|---|---|
| `NONE` | no media element in the document | nothing elected |
| `VIDEO` | the elected element is a video | `<video>` with a picture (`videoWidth > 0`), or with no data yet (`readyState === 0`) |
| `AUDIO` | the elected element is audio | `<audio>`, or a `<video>` with data and no picture |

With `NONE` the rest of the state is empty (`MediaState.none`). A document that is still
loading publishes `NONE` with playback `LOADING` (`MediaState.loading`).

## Playback

Checked in this order:

| Value | Means | Rule |
|---|---|---|
| `LOADING` | the document is loading, no element yet | published by Kotlin when a document commits (presence `NONE`), until the page's first reading |
| `IDLE` | no element to play | nothing elected |
| `ENDED` | the element reached its end | `ended` |
| `BUFFERING` | between tracks while playing | the elected element was emptied while `PLAYING` or `BUFFERING`; until its `playing` event or a Hyflex `pause`/`stop` |
| `BUFFERING` | asked to play, waiting for data | not paused, `readyState < 3` |
| `PLAYING` | playing with enough data | not paused, `readyState >= 3` |
| `LOADING` | paused, fetching its first data | paused, `readyState === 0`, `networkState === NETWORK_LOADING` |
| `PAUSED` | anything else that is paused | paused |

An element emptied while paused is still `PAUSED`.

## Position and duration

- `positionSeconds`: `currentTime`, never negative.
- `durationSeconds`: the element's duration when finite and > 0; otherwise `null` (unknown,
  live media included). `null` between tracks.
- `nextSample`: seconds until the next reading while `PLAYING` (0.5 s in the first 5 s of the
  track, then 2 s); 0 otherwise.

## Metadata

| Field | Source, in order |
|---|---|
| `title` | `mediaSession.metadata.title` → `document.title` |
| `artist` | `mediaSession.metadata.artist` → the page host |
| `album` | `mediaSession.metadata.album` |
| `artworkUrl` | the last `mediaSession.metadata.artwork` → the page icon |

After a route change the metadata and `document.title` found at that moment belong to the
previous track: they are not published (title empty, no host or page icon fallback) until the
page sets new ones. They become current again if the same element plays on for 1 s of position
without being emptied (the route was not a track change), or on a Hyflex `pause`/`stop`.

A page that sets the next track's metadata **before** changing the route still publishes that
title with the previous URL: Hyflex cannot tell it from a title change inside the same track.

## Actions

`play`, `pause`, `stop`, `seekto`, `seekbackward`, `seekforward` whenever an element is elected,
plus every action the page registered with `mediaSession.setActionHandler`.

## When a reading is published

- When the route changes (`pushState`, `replaceState`, `popstate`, `hashchange`, Navigation API).
- On the element events `emptied`, `loadstart`, `loadedmetadata`, `seeked`, `waiting`,
  `playing`, `pause`, `ended`, `canplay`, `timeupdate`, captured on the document.
- When the page sets `mediaSession.metadata` or an action handler.
- Only if something besides the position changed (presence, playback, duration, metadata,
  actions), or a `seeked`, or the `nextSample` promised while `PLAYING` is due.

## Opening a media

Implemented (Plano 95): HF-OPEN-01 (`LOADING` while the document loads), HF-OPEN-02
(`BUFFERING` between tracks, no duration, no previous metadata) and HF-OPEN-03 (the title
published while playing belongs to the current route), as described above.

Out of scope for now: an ad that plays is media like any other and is published as `PLAYING`
with the ad's metadata.
