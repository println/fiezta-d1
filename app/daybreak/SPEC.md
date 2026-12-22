# Daybreak Specification

Reference: UPnP AVTransport:3, Standardized DCP, 2013-03-31 (`UPnP-av-AVTransport-v3-Service-20130331.pdf`). Today's Daybreak behaviour (README, "The state") stays as it is; DLNA only inspires what is missing.

## DLNA mapping

| AVTransport:3 | Section | Daybreak today | Status |
|---|---|---|---|
| `NO_MEDIA_PRESENT` | §5.2.2 | `NONE` | equal |
| `STOPPED` | §5.2.2 | `STOPPED` | equal |
| `PLAYING` | §5.2.2 | `PLAYING` | equal |
| `PAUSED_PLAYBACK` | §5.2.2 | `PAUSED` | equal |
| `TRANSITIONING` | §5.4.2.3, §5.4.11.3 | `CONNECTING` (renderer starting), `BUFFERING` (renderer loading or reading buffering) | equal |
| `TransportStatus` `OK` / `ERROR_OCCURRED` | §5.2.3 | none | missing |
| Load failure → `STOPPED` | §5.4.2.3 | stays `CONNECTING` / `BUFFERING` | missing |
| `CurrentTrackURI` | §5.2.19 | `MediaTrackDto.identity` only | missing |
| Unknown duration → `"00:00:00"` | §5.2.16, §5.2.17 | no duration, no `SEEK_TO` | missing: backward seek on live media (DB-LIVE-01) |
| `CurrentTransportActions` (live: `Play,Stop`) | §5.2.28, B.1 | `capabilities` | equal |
| Position not evented, polled | §5.3.2 | `progress` with `updatedAtMillis` | equal |

## Missing, from DLNA (proposal, not implemented)

- **DB-ERR-01**: IF the renderer reports a playback error THEN Daybreak SHALL publish an error status alongside the state (§5.2.3).
- **DB-ERR-02**: IF the media fails to load THEN Daybreak SHALL publish `STOPPED` (§5.4.2.3).
- **DB-URI-01**: The track SHALL carry the URI of the media it describes (§5.2.19).
- **DB-LIVE-01**: WHILE the media is live, Daybreak SHALL offer seeking backward only, never past the live edge.
## Needed from the renderer (Hyflex)

- the elected element's `error` event.
