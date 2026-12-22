# The queue

The queue and the playlist the player needs, kept apart while the user reviews them. The plugin
publishes the queue through `window.fieztaqueue`, Daybreak keeps it and the player publishes it to
Android Auto; the playlist screen is still always empty.

## PL-3 — The queue screen

**Tags:** `player` `media-server` `plugins` `site:youtube`

> **As a** driver
> **I want** a queue screen
> **So that** I see what is playing and what is around it.

> **Given** the queue screen
> **Then** it shows what is playing and marks it as the current one.

The queue is whatever fits what is playing:

- a set of tracks that stand together for now, like a CD;
- a queue of tracks thrown in to play one after the other;
- the tracks of a playlist, when a playlist is what is playing.

On YouTube:

- for a video or a short, the previous, the current and the next one — when the video that is
  playing offers forward and back at all;
- for a playlist, the whole playlist that is running.

Picking an item opens it.

**There.**

## PL-4 — The playlist screen

**Tags:** `player` `media-server` `plugins` `site:youtube`

> **As a** driver
> **I want** a playlist screen
> **So that** I can see the playlist that is running.

> **Given** a playlist is playing
> **Then** the playlist screen shows it;
> **and** once it stops playing, the playlist is gone from there.

On YouTube, videos and shorts have no playlist, so nothing shows for them.

**Not there.**
