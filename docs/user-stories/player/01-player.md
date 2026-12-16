# The player

The player is not a feature that was asked for. It exists because a media session was the way
to have Android Auto accept the app at all, and the way the assistant reaches YouTube without
the car screen. These stories say what it must be, now that it is there.

## PL-1 — The player is like Spotify's

**Tags:** `player`

> **As a** driver
> **I want** the player to work the way Spotify's does
> **So that** I already know how to use it without learning anything.

Spotify is the reference for the whole player: the same screens, in the same places, doing the
same things.

## PL-2 — The now playing screen

**Tags:** `player` `media-server`

> **As a** driver
> **I want** a now playing screen like Spotify's
> **So that** everything I need while a track plays is on one screen.

> **Given** something is playing
> **Then** the screen has:
>
> - a button that opens the queue screen (PL-3);
> - a button that opens Fiezta D1, the browser;
> - control over the position in the video or track;
> - an image;
> - forward and back buttons.

**There.** The button that opens Fiezta D1 is the palm tree at the right of the controls; the
queue button shows when the page has a queue, see [the queue](03-queue.md).

## PL-5 — History

**Tags:** `player` `media-server`

> **As a** driver
> **I want** a history of what was played
> **So that** I can go back to something without searching for it again.

**There, and it does what I want.**

## PL-6 — The home screen

**Tags:** `player` `media-server`

> **As a** driver
> **I want** a home screen
> **So that** the two things I reach for are the first ones I see.

> **Given** the home screen
> **Then** it shows the link to Fiezta D1, the browser,
> **and** what is playing now.

**There, and it does what I want.**

## PL-7 — The player only shows media

**Tags:** `player` `media-server` `browser`

> **As a** driver
> **I want** the player to show only pages that have media
> **So that** the sites I just browse, like google.com, do not show up as if they were playing.

> **Given** a page with no media, like google.com
> **Then** the player shows nothing as playing: no title, no image, nothing on the home screen,
> nothing in the history.

A page is media when media plays on it — by itself when I open it, or because I told it to play.
Having media that *could* play is not enough. A YouTube channel's videos page, like
`https://www.youtube.com/@ancap_su/videos`, is full of videos, but they only preview when
touched and nothing starts when I open it: it does not show up in the player.

> **Given** a page with media that does not start by itself
> **When** I open it
> **Then** it does not show up in the player;
> **and** once I make it play, it does.

> **Given** something is playing
> **When** I go to a page with no media
> **Then** it is as if I had pressed pause: the player keeps that media, paused where it was;
> **and** when the car connects again, it plays on from there, as any interrupted media does
> (MS-9).

**There, and it does what I want.**

## PL-8 — The steering wheel buttons with another screen in front

**Tags:** `player` `media-server`

> **As a** driver
> **I want** the next and previous buttons on the steering wheel to work the same with the map
> in front
> **So that** I can move inside a song without opening Fiezta.

> **Given** something is playing and another screen, like the map, is in front of Fiezta
> **When** I press and release next (or previous)
> **Then** it goes to the next (or previous) item.

> **Given** the same
> **When** I hold next (or previous)
> **Then** the media keeps moving forward (or back) while the key is held, stops when it is
> released, and stays on the same item.

How the player, the WebView and the media server fit together is in
[the media server](02-media-server.md).
