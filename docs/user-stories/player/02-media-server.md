# The media server

The whole integration goes through the media server. It is here, next to the player, because
it is the piece that makes the player work at all — not an area of its own.

## MS-1 — One piece integrates the others

**Tags:** `media-server`

> **I want** one piece in the middle that translates commands and events both ways
> **So that** whatever plays the media and whatever drives it never have to know each other.

## MS-2 — The renderer is whatever plays the media

**Tags:** `media-server` `browser`

> **I want** the thing that actually plays the media to be a renderer of the server
> **So that** what plays can change without anything else changing.

The WebView is a renderer. There is only one renderer today.

## MS-3 — Clients are whatever drives the media

**Tags:** `media-server` `player`

> **I want** the things that drive the media to be clients of the server
> **So that** more than one of them can exist at the same time.

The player is a client. There can be many.

## MS-4 — The state lives in the server

**Tags:** `media-server`

> **I want** the state to be the server's
> **So that** whatever starts again finds it in one place.

> **Given** a renderer starts
> **Then** it asks the server what is in the slot (MS-9) and decides whether to carry on.

The server keeps the state and answers; the renderer decides. Once connected, the renderer takes
the server's commands.

**There.** The car's renderer reads the slot when it gets the browser and plays it when it was
interrupted.

## MS-5 — A renderer is also driven from inside

**Tags:** `media-server`

> **I want** what changes inside a renderer to reach the server
> **So that** the server stays the one place that knows the state.

> **Given** the media is changed from inside the renderer, by its own controls
> **Then** the server learns of it exactly as it would from a client's command.

**There.**

## MS-6 — The pieces talk through the server's contract

**Tags:** `media-server`

> **I want** the server to have a contract, and the pieces to talk only through it
> **So that** a renderer or a client can be replaced without touching anything else.

The contract is what a renderer must offer, what a client may ask, and the commands and events
that travel between them. Nothing crosses the server any other way.

## MS-7 — The media server is a library of its own

**Tags:** `media-server`

> **I want** the media server to be a library
> **So that** it can be used outside this app.

It knows nothing about this app: what it needs from the outside comes in through its own
contracts.

## v2

### MS-8 — The server keeps a media history

**Tags:** `media-server`

> **I want** the server to keep a history of what played
> **So that** I can go back to something and play it again.

> **Given** a media plays
> **Then** the server adds an entry with the media's URI, its metadata (title, artist, artwork,
> duration) and when it played.

> **Given** the same media plays again
> **Then** it is a new entry, with its own time, like a browser's history.

> **Given** an entry is older than 90 days
> **Then** the server drops it.

> **Given** the app is closed and opened again
> **Then** the history is still there.

> **Given** a client picks an entry
> **Then** the server tells the renderer to open that URI.

The history is the server's, not the renderer's. It stores what played, never the media itself.

**There.** The player's History tab lists it, and picking an entry opens its URI.

### MS-9 — One slot for what is playing

**Tags:** `media-server` `browser`

> **I want** the server to keep the media that is playing in one slot
> **So that** wherever I open it, the car or the phone, the same media is there, ready to play.

The slot holds one media: its URI, metadata, position, duration and queue. It belongs to the
server, not to a renderer, like Spotify's "now playing".

> **Given** another media starts playing
> **Then** it overwrites the slot; the previous one stays only in the history (MS-8), without
> its position.

> **Given** a renderer starts and asks the server for the slot
> **Then** it gets the media, its position and whether it was interrupted: it did not reach its
> end, or it has no duration.

> **Given** the car's renderer starts and the slot's media was interrupted
> **Then** it plays it from the saved position.

> **Given** the phone's renderer starts
> **Then** it shows the slot's media, ready to play, and plays only when asked.

The server never decides to play: each renderer does. A new renderer no longer starts empty.

**Partly there.** The car's renderer plays the slot when it was interrupted. There is no phone
renderer yet, so the phone scenario is not met.
