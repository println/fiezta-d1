# What the car screen can do

Every option below that the phone also sets is one setting, not a copy: changing it on the
phone reaches the car screen while it is open, and changing it on the car screen reaches the
phone's settings screen. See PH-8.

## CR-7 — Zoom

**Tags:** `browser` `phone`

> **As a** driver
> **I want** to zoom the page
> **So that** I can read it from the driver's seat.

> **And** it can be changed from the phone in real time.

**There.**

## CR-8 — Bookmark a page from the car

**Tags:** `browser`

> **As a** driver
> **I want** to bookmark the page I am on
> **So that** I can come back to it without typing.

> **And** the bookmark is shared with the phone.

**There.** The car's settings panel carries the button, and it shows whether the page already
is a bookmark.

## CR-9 — Browse the bookmarks on the car screen

**Tags:** `browser`

> **As a** driver
> **I want** a screen that lists my bookmarks
> **So that** I can open one with a tap.

> **And** the list is shared with the phone.

**There.**

## CR-10 — Make a bookmark the home page in one tap

**Tags:** `browser`

> **As a** driver
> **I want** to set the home page from the bookmarks screen with one tap
> **So that** I do not have to go through settings.

**There.** Each row has the button, the current home page is marked, and setting it confirms
with a message.

## CR-11 — Show the bookmarks bar

**Tags:** `browser` `phone`

> **As a** driver
> **I want** to turn the bookmarks bar on and off
> **So that** I choose between quick access and screen space.

> **And** it can be changed from the phone in real time.

**There.**

## CR-12 — Search by voice and by text, on YouTube, Google, Bing and DuckDuckGo

**Tags:** `browser` `voice`

> **As a** driver
> **I want** to search from the car screen, by voice or by typing, on YouTube, Google, Bing and
> DuckDuckGo
> **So that** I find what I want without the phone.

> **Given** the search screen
> **Then** the engines sit in a column that scrolls up and down, the search box stands out at
> the top, and below it a voice tile and a keyboard tile start each mode; the tile of the mode
> in use is highlighted, and the voice panel opens over the tiles.
> **And** the engine column and the voice tile follow the steering wheel (CR-19).

> **Given** the search screen
> **When** I tap an engine
> **Then** the column scrolls to bring it to the middle.

> **Given** the search screen listening by voice
> **Then** it listens through the car's own microphone when the phone runs Android 13 or later and
> the car offers recording, so I speak from the seat as I would to the assistant.
> **And** otherwise it listens through the phone's microphone, as before, with nothing to set.
> **And** it listens in the app's language, even when the phone is set to another one.
> **And** it stops listening after 10 seconds without a phrase and says it did not understand.

**There.** Closing the voice panel goes back to the tiles instead of opening the keyboard.
The car microphone is **there on the DHU** (2026-12-01): the search screen listened through the
car microphone in pt-BR, and "início", "recarregar" and "tela cheia" ran; not yet tried in the car.

## CR-25 — Edit the address of the page

**Tags:** `browser`

> **As a** driver
> **I want** to see the address of the page that is open and change it
> **So that** I go somewhere close to where I am without typing the whole address again.

> **Given** the search screen
> **Then** a URL tile, half the size of an engine's, sits above the engines, always first.
> **When** I tap it
> **Then** the search box shows the address of the page that is open, with the keyboard up,
> **and** confirming goes to what is in the box.
> **And** voice is not offered while the URL tile is picked: the microphone and the voice tile
> are gone, and listening stops if it was on.

> **Given** the URL tile is picked
> **When** I tap an engine
> **Then** the box is emptied and voice is offered again.

**There, not seen on the car yet.** The screen never opens on the URL tile; it has to be
tapped.

## CR-13 — Choose where the toolbar sits

**Tags:** `browser` `phone`

> **As a** driver
> **I want** to put the toolbar where it suits me
> **So that** it does not sit on the wrong side of the screen.

> **Given** the toolbar settings
> **Then** it can sit on the driver side, the default (CR-19), or on the left, the right, the top
> or the bottom, and those four win over the driver side.
> **And** it can be changed from the phone in real time.

**There.**

## CR-14 — Hide the toolbar

**Tags:** `browser` `phone`

> **As a** driver
> **I want** to hide the toolbar
> **So that** the page gets the whole screen.

> **And** it can be changed from the phone in real time.

**There.**

## CR-15 — The buttons on the car toolbar

**Tags:** `browser`

> **As a** driver
> **I want** the toolbar to carry the actions I use while driving
> **So that** each one is a single tap away.

> **Given** the car screen
> **Then** the toolbar has home, reload, back, search and settings.

**There.** Home goes to the home page set in PH-9 / CR-10, back walks the history, and the
search button opens the search screen already listening, with the engine that fits the site;
the same screen takes typed text and offers the other engines, and it is also reachable from
settings.

## CR-19 — Keep the controls on the driver's side

**Tags:** `browser` `phone`

> **As a** driver
> **I want** the car screen to follow the side the steering wheel is on
> **So that** the buttons I use while driving are close to me, not on the passenger's side.

> **Given** the toolbar is set to the driver side, the default
> **When** the car says the steering wheel is on the right
> **Then** the toolbar sits on the right, and the screen mirrors: with the toolbar on top or at
> the bottom its buttons run from the driver's side, the settings panel opens on the driver's
> side and the bookmarks bar goes to the passenger's side; the fullscreen controls mirror too.

> **Given** the search screen, on either side
> **Then** the voice tile sits on the driver's side, because voice is the search used while
> driving.
> **And** the engines sit in a column on the driver's side, one large tile each, so an engine
> can be picked with one tap while driving.

> **Given** the settings on the phone
> **Then** the steering wheel side can be set to automatic, the default, to the left or to the
> right; the car settings do not have it.
> **And** left and right override what the car says, so the right-hand layout can be tried in a
> car with the steering wheel on the left, and everything that follows the steering wheel
> follows the side chosen.
> **And** it applies live: changing it on the phone mirrors the open car screen at once,
> without reconnecting the car.

> **Given** the video is in full screen and its controls are showing
> **Then** they sit in the top corner on the driver's side, with Exit at the end nearest the
> driver.
> **And** the aspect ratios read Contain, Fill, Cover on either side.

**There.** With the setting on automatic, a car that does not say keeps the last side it learned; with none learned,
the wheel is taken to be on the left, which is exactly the layout from before the option existed.

## CR-20 — Drag the full-screen controls out of the way

**Tags:** `browser`

> **As a** driver
> **I want** to drag the full-screen controls out of the way
> **So that** they do not cover the part of the video I am watching.

> **Given** the video is in full screen and its controls are showing
> **Then** the controls carry a handle at the end away from Exit, big enough for a finger.
> **When** I drag the handle
> **Then** the controls follow my finger anywhere inside the video area and never leave it.
> **And** while I hold the handle nothing changes state: neither the controls nor the toolbar hide.
> Only when I let go do both start counting down to hide, together.
> **And** a tap on the video shows or hides the controls and the toolbar together, never one
> each way.
> **And** when they hide, the controls slide out through the edge of the video nearest to them,
> and come back in from there.
> **And** if the controls end up over anything else on the screen, such as the toolbar coming
> back, they jump out to the nearest free spot in the video area.
> **And** the buttons still only react to a tap.
> **And** the controls come back where I left them the next time the video goes full screen, even
> after the car reconnects or the app restarts, like the menu bubble; changing the driver side or
> the toolbar position sends them back to the driver's corner.

**Built, not yet confirmed.** Waiting for the user's check on the DHU; not tried in the car.

## CR-26 — Automatic full screen for media

**Tags:** `browser`

> **As a** driver
> **I want** to turn on automatic full screen for media
> **So that** media stays in full screen by itself, and the screen tells me with "auto
> fullscreen".

> **Given** automatic full screen is on for the site open and the car screen is open
> **When** media plays there and its position really moves forward
> **Then** it goes full screen by itself
> **and** the screen says "auto fullscreen".
> **And** the same happens when the car screen is opened with media already playing.

> **Given** automatic full screen is on for YouTube and was never turned on for Twitch
> **Then** YouTube goes full screen by itself and Twitch behaves as it does today.
> **When** I put a Twitch video in full screen and turn the option on there
> **Then** from then on Twitch goes full screen by itself too, with no plugin for Twitch.
> **And** a site is the whole domain: `www.youtube.com` and `m.youtube.com` share the choice.

> **And** once on for a site, it applies to any media that plays there: a YouTube short goes
> full screen like any other video. Telling kinds of media apart is left for later.

> **Given** automatic full screen is on
> **When** I leave full screen while the car screen is open (Exit, the settings panel, the car's
> back key, a touch on the player's own button)
> **Then** it stays out for that video, until the page is reloaded, the next video plays, or I
> put it back in full screen myself.
> **And** a full screen left with nothing from me does not count, on any site: another screen
> taking the car (map, call, launcher), closing the car screen, or the page leaving by itself.
> Coming back to the car screen puts the video back in full screen.

> **Given** media plays and the car screen opens without focus, such as from the Fiezta icon on
> the car's player
> **Then** it still goes full screen by itself, with no touch on the screen and no notice asking
> for one.

> **Given** automatic full screen is on and the video is in full screen
> **When** the media ends
> **Then** full screen is left as it is today, and is not put back
> **and** it comes back only when media plays again, such as the next video.

> **Given** the media on the page cannot go full screen, such as audio with no video
> **Then** nothing changes and there is no notice.

> **Given** the video is in full screen and its controls are showing (CR-19, CR-20)
> **Then** they carry a button that turns automatic full screen on and off for the site open, and
> shows whether it is on there.
> **When** I turn it off there
> **Then** the video stays in full screen until I leave it, and is no longer put back.

> **And** that button is the only place to turn it on or off: neither the car's settings panel
> nor the phone has it.
> **And** deleting the site's data on the phone (PH-14) forgets it.

**Built, not yet confirmed.** Seen on the DHU with YouTube: it waits about 3 s of steady
playback, so a video paused sooner never goes full screen, then enters with the notice, comes back
when the page leaves full screen while playing, stays out while paused, and the button turns it
off. After Exit it stays out while the video plays and comes back by itself after a reload
or on the next video. Not tried in the
car. The button reuses the full-screen icon.

## CR-22 — The settings panel closes by itself

**Tags:** `browser`

> **As a** driver
> **I want** the settings panel to close when I stop using it
> **So that** it does not stay over the page if I forget it open.

> **Given** the settings panel is open
> **When** a minute goes by with no touch and no steering wheel key on it
> **Then** it closes, and the toolbar goes back to hiding by itself if it is set to (CR-14).
> **And** every touch or key on the panel starts the minute again.
> **And** a screen opened from the panel, such as bookmarks or search, does not close by itself.

**Built, not yet confirmed.** Not tried on the DHU or in the car.

## CR-23 — Each site has its colour on the bookmarks bar

**Tags:** `browser`

> **As a** driver
> **I want** every bookmark of a site to carry that site's colour
> **So that** I find a site on the bar by its colour, without reading.

> **Given** the bookmarks bar on the car screen
> **Then** all the bookmarks of one domain have the same colour, whatever their titles.
> **And** the colour is the accent of the site's icon, never its white, black or grey: red for
> YouTube, purple for Twitch, blue for Facebook.
> **And** a site whose icon has many colours and none that stands out, such as Google, is white,
> with dark initials.
> **And** a bright accent is dimmed so the white initials stay readable.
> **And** the colour is learned when the site is opened on the car screen and the bar picks it up
> at once; until then, or when the icon has no accent, the domain gets a colour of the app's own
> palette, always the same one.

**Built, not yet confirmed.** Seen on the emulator learning YouTube and Google; not tried in the
car. The phone's bookmark list keeps its colours by initials.

## CR-27 — A link to another app opens on the phone

**Tags:** `browser` `phone`

> **As a** driver
> **I want** a link that needs another app to open on my phone
> **So that** a call, a map or a music app link is not a dead end on the car screen.

> **Given** a page on the car screen
> **When** I follow a link with a scheme that is not the web's, such as `tel:`, `geo:`,
> `spotify:` or `intent://`
> **Then** the car asks "Open on the phone?", with Cancel and Open, Open already selected.
> **And** Open puts a notification on the phone and the car says "Tap the
> notification on the phone"; Android does not let an app open another app on the phone while
> its screen is on the car.
> **And** a tap on the notification opens the link: in the app that handles it, or, for an
> `intent://` link whose app is missing, its fallback page in the phone's default browser; when
> nothing on the phone can open it, the phone says so.
> **And** when Fiezta notifications are off on the phone, the car asks to allow them.
> **And** Cancel or Back closes the question and the page stays as it was.
> **And** a tap outside the question does nothing: it stays open until I answer it.
> **And** with no car screen, the link is ignored.

**There on the DHU** (2026-12-02): `tel:` opened the dialer and `geo:` opened Maps from the
notification. Not tried in the car.

## CR-28 — Simple voice commands

**Tags:** `voice` `browser`

> **As a** driver
> **I want** to say a short command to the Fiezta microphone
> **So that** I go home, reload or go full screen without touching the screen.

> **Given** the Fiezta microphone is listening on the car screen
> **When** the whole phrase I say is a command — "início" (home), "recarregar" or "atualizar"
> (reload), "tela cheia" (full screen) in pt-BR, or one of the English phrases ("home",
> "reload", "refresh", "full screen"…), accepted in any language of the app
> **Then** the screen closes and the app opens the home page, reloads the page or puts the video
> in full screen.
> **And** case, accents, punctuation and a slip of one or two letters in a longer phrase
> ("tela cheio") do not matter; a short phrase must be exact.
> **And** the command may come from any of the recognizer's alternatives, not only the first.
> **And** any other phrase, even one that contains a command ("tela cheia do vídeo"), is a search
> in the selected engine, as before.

**There on the DHU** (2026-12-01, real voice through the car microphone). Covered by
`VoiceCommandsTest`; not tried in the car. Reloading a video page keeps the video where it was.

## CR-29 — Voice commands from the steering wheel

**Tags:** `wheel` `voice` `browser`

> **As a** driver
> **I want** the home, reload and full screen buttons of the car screen to work by voice as well
> as by touch, with a gesture on the steering wheel keys to start listening
> **So that** I use them without reaching for the screen.

> **Given** the Fiezta D1 browser is open on the car screen and in focus, whether a video is
> playing, paused or nothing is open
> **When** on the steering wheel I press `|<` and then press and hold it
> **Then** the Voice command modal, over the page, says "Fale o comando" and Fiezta D1 listens through the car's
> microphone (CR-12); the modal closes when the command runs, with its close button, with the
> car's Back key, with a press of `|<`, which works as Back, or by itself after 8 seconds, with
> a cyan bar at its top that empties until then and fills again whenever it hears me speak; a press of `>|` does nothing while
> it is open.
> **And** the gesture is on `|<` because most cars keep their own voice key on the left of the
> wheel; the same gesture on `>|` opens Quick actions (CR-30).
> **And** it is a command of the car browser itself, not of the site, so it works on any page,
> with or without a plugin, and no plugin ever receives it.
> **And** when the browser is not in focus on the car screen (the map in front, another app, no
> screen), Fiezta D1 works like any music app, Spotify for one: the keys only play, pause and go
> to the next or previous one, and there are no extra commands — the gesture starts nothing.
> **And** a single press or a single long press of `|<` and `>|` keeps doing what CR-2 says.
> **And** what I say is a command when it starts with a command verb in the imperative — "volta"
> (back), "toca"/"continua" (play), "pausa"/"para" (pause), "aumenta"/"maximiza" (full screen),
> "sai"/"reduz"/"diminui" (leave full screen) — or has "início" (home) or "tela cheia" (full
> screen) anywhere ("volta pra página anterior", "pausa aí", "vai pro início"); anything else,
> like the name of a song or a band ("O Rappa", "Raimundos Mulher de Fases"), is a voice search,
> which already works well and does not change; the buttons keep working by touch as before.
> **And** a phrase that is no command is a search, as in CR-28.
> **And** when it ends, playback goes on as it was, unless the command changed it.
> **And** I never have to touch the microphone icon on the screen.

**Built, not yet confirmed.** Seen on the DHU with a steering wheel test panel: the gesture opens
the modal and the commands run; full screen by voice failed once with the car window out of focus
(the `F10` that grants the page its user activation was dropped), not yet tried in the car. To tell "press, then press and hold" from a single press,
the app has to wait a moment after a press before going to the next or previous one.

## CR-30 — Quick actions from the steering wheel

**Tags:** `wheel` `browser`

> **As a** driver
> **I want** a steering wheel gesture to open a small menu of quick actions that I walk with the
> wheel keys
> **So that** I reach back, home, play/pause, full screen and the settings without speaking and without touching the screen.

> **Given** the Fiezta D1 browser is open on the car screen and in focus, whether a video is
> playing, paused or nothing is open
> **When** on the steering wheel I press `>|` and then press and hold it
> **Then** the Quick actions modal, over the page, the same size and style as the Voice command modal of CR-29 but in the blue of
> the active buttons, shows, in rows of four, the items back, home, play/pause and full screen, as icons, with settings in the row below — with
> more items it grows taller, never wider; back goes back like the car's Back key and play/pause
> plays or pauses what is on the page. The Voice command modal keeps the purple
> and its close button, which can be tapped.
> **And** an item can also be tapped on the screen.
> **And** a press of `|<` or `>|` moves to the item on the left or on the right.
> **And** holding `|<` or `>|` runs the selected item; on a wheel that has a play/pause key, that
> key runs it too.
> **And** the modal closes when an item runs, with the car's
> Back key, or by itself after 8 seconds without a key, with a pink bar at its top that empties
> until then and fills again at every key.
> **And** when it closes, playback goes on as it was, unless the item changed it.
> **And** a chosen item, like a spoken command of CR-29, shows "Aplicando: <item>…" at the top of
> the screen and runs a moment later; full screen is a toggle — it enters full screen, or leaves
> it when the video is already in full screen — and works even when the car window has no focus.
> **And** like CR-29, it is a command of the car browser, not of the site, and out of focus the
> keys work as in any music app.

**Built, not yet confirmed.** Seen on the DHU with the steering wheel test panel: the modal opens,
walks, runs home and full screen; not tried in the car.


## CR-31 — Walk a YouTube video list with the steering wheel

**Tags:** `wheel` `site:youtube`

> **As a** driver
> **I want** to walk the videos of a YouTube list with the wheel keys and open one
> **So that** I pick a video from the home page, search results or a channel without touching the
> screen.

> **Given** the Fiezta D1 browser is open on the car screen and in focus, on the YouTube home
> page, a search results page, a playlist page or the Videos tab of a channel
> **When** I press `|<` or `>|` on the steering wheel
> **Then** the first press selects the first video visible on the screen, its whole card turning
> Fiezta purple with light text, a thin line in the Fiezta gradient (pink, lilac, cyan) along the bottom of the thumbnail and a big ▶ in a
> pink circle in the middle of the thumbnail, and each press after it moves the selection to the previous or next
> video, scrolling the page to it.
> **And** videos, Shorts and mixes count, one stop each (its thumbnail), a shelf that scrolls
> sideways following the selection; playlists, channels and ads are skipped.
> **And** the order is the page's: top to bottom on a single-column list; left, right, next row on
> a two-column grid.
> **And** the videos are one single queue: past the last video loaded, `>|` scrolls the page down,
> waits for YouTube to load more and selects the next one, so no press is lost.
> **And** holding `|<` or `>|`, or the play/pause key, opens the selected video.
> **And** it is a behaviour of the page, not a command of the browser: the YouTube plugin does it
> (`assets/plugins/youtube/list/wheel-navigation.js`), like the keys on a video page, and Quick actions and
> the Voice command modal (CR-29, CR-30) are untouched — the gestures still open them.

**Built, not yet confirmed.** Covered by the plugin tests (`tests/plugins/youtube-list.test.mjs`),
home, results and channel grid; seen on the DHU on results and a channel, not yet in the car.
