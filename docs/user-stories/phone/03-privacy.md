# Privacy

## PH-5 — Tracker/ad blocking per site

**Tags:** `phone` `browser`

> **As a** phone user
> **I want** to turn tracker/ad blocking on for any site on its own
> **So that** I block where it helps and allow where the site breaks.

> **Given** a page is open
> **When** blocking is turned on for that site
> **Then** the choice is saved and shared with the car;
> **and** going back to the same site offers the same switch, so it can be turned off there.

**Today.** The switch is in the site panel behind the shield. It takes effect on the page at
once, and the panel counts what was blocked since the page started loading. Blocking is on by
default; the per-host choice overrides it either way, and the car reads the same value.

## PH-14 — Manage site data

**Tags:** `phone` `browser`

> **As a** phone user
> **I want** a screen that manages what sites stored on the device
> **So that** I can see and remove it.

> **Given** the site data screen
> **Then** each row says how many cookies the site holds and whether it kept web storage.
> **When** I tap a row
> **Then** a detail of that site opens, with its cookies, its web storage and every preference
> of use kept for it, each shown as its name and its value.

> **Given** the site data screen
> **When** I delete a site, or all of them
> **Then** the preferences of use kept for that site go too: tracker/ad blocking (PH-5), desktop
> mode and automatic full screen (CR-26).
> **And** those preferences belong to the whole site, so deleting `www.youtube.com` also clears
> them for `m.youtube.com`.

**Built, not yet confirmed.** The screen is reachable from the site panel and from Settings →
privacy. It lists every host, ordered by how much it stored, can be filtered by host, and deletes
one site or all of them, each behind a confirmation. The detail is a dialog. Not looked at on
the phone yet.

## PH-15 — Manage the privacy options

**Tags:** `phone` `browser`

> **As a** phone user
> **I want** one place that holds the privacy options
> **So that** I decide what the browser is allowed to do.

> **Given** the privacy settings
> **Then** these can be turned on and off, all on by default:
>
> | Option | Default |
> | --- | --- |
> | Allow third-party cookies | on |
> | Block trackers and ads | on |
> | Search suggestions | on |
>
> **and** the site data screen (PH-14) is reached from there.

> **Given** "Allow third-party cookies" is off
> **Then** no third party can write a cookie in Fiezta D1, on the phone or in the car.

> **Given** "Block trackers and ads" is off
> **Then** ads and trackers go through on every site;
> **and** the per-site choice (PH-5) stops working: it is frozen in the site panel, keeps its
> value, and comes back as it was when the option is turned on again.

> **Given** "Search suggestions" is off
> **Then** nothing I type in the address bar leaves the phone until I confirm it.

**Partly there.** The three switches are there and default to on, and the cookies and search
suggestions switches hold on the phone and in the car. Not met yet: "Block trackers and ads" is
only the default for sites never touched, not a master switch.
