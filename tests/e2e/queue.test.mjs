import { test } from 'node:test';
import assert from 'node:assert/strict';
import { MediaAction, PlaybackStateCompat } from './lib/car.mjs';
import { cardIs, navigateTo, useCar } from './lib/scenario.mjs';

const SINGLE_VIDEO = process.env.E2E_SINGLE_VIDEO_URL ?? 'https://m.youtube.com/watch?v=7eq2EGu9iJY';
const videoId = (url) => new URL(url).searchParams.get('v');

const scenario = useCar();

test('PL-2, CR-4, PL-5: the card, the sound and the history of what plays', async () => {
  const { car } = scenario;
  const session = await car.waitUntil(() => car.sessionState(),
    (s) => s.state === PlaybackStateCompat.PLAYING && s.actions & MediaAction.SEEK_TO && s.actions & MediaAction.SKIP_TO_NEXT,
    { what: 'the card playing with its controls' });
  assert.ok(session.actions & MediaAction.SEEK_TO, 'control over the position');
  assert.ok(session.actions & MediaAction.SKIP_TO_NEXT, 'forward button');
  assert.ok(!(session.actions & MediaAction.SKIP_TO_PREVIOUS), 'no back button: the first item of the mix has nothing before it');
  assert.match(session.customActions, /open_app|Fiezta/, 'button that opens Fiezta');
  assert.ok(session.description, 'what is playing is described');

  const media = await car.media();
  assert.equal(new URL(media.url).pathname, '/watch');
  assert.equal(media.muted, false, 'plays with sound');

  const id = new URL(media.url).searchParams.get('v');
  await car.waitUntil(() => car.history(), (h) => h.some((entry) => JSON.stringify(entry).includes(id)), {
    what: `${id} in the history`
  });
});

async function carScreenBehindThePlayer(car) {
  const mark = await car.openCarScreen();
  await car.log.waitFor(/auto fullscreen \w+ -> (ENTERED|GAVE_UP)/, { from: mark, timeout: 30_000 }).catch(() => {});
  const hidden = car.log.mark();
  await car.openLauncher();
  await car.log.waitFor(/LIFECYCLE\[.*\] onStop/, { from: hidden, timeout: 15_000 });
}

async function skipFromThePlayer(car, key) {
  const before = await car.media();
  car.unit.key(key);
  await car.waitForMedia((m) => m.found && videoId(m.url) !== videoId(before.url), { timeout: 20_000, what: `a new track after ${key}` });
  const start = (await car.waitForMedia((m) => m.found && !m.paused, { timeout: 20_000, what: `the track after ${key} playing` })).time;
  await car.waitForMedia((m) => !m.paused && m.time >= start + 2, { timeout: 20_000, what: `the track after ${key} advancing` });
  return { from: videoId(before.url), to: videoId((await car.media()).url) };
}

test('PL-3: next and previous from the player, with the car screen behind it, play on a mix', async () => {
  const { car } = scenario;
  await carScreenBehindThePlayer(car);
  const next = await skipFromThePlayer(car, 'media_next');
  const card = await cardIs(car, PlaybackStateCompat.PLAYING, 'the card playing the next track');
  assert.ok(card.actions & MediaAction.SKIP_TO_PREVIOUS, 'back button after next');
  await car.waitForMedia((m) => videoId(m.url) === next.to && !m.paused && m.time > 4, { what: 'the next track past 3 s' });
  car.unit.key('media_previous');
  await car.waitForMedia((m) => videoId(m.url) === next.to && m.time < 3, { timeout: 15_000, what: 'previous past 3 s restarts the track' });
  const previous = await skipFromThePlayer(car, 'media_previous');
  assert.equal(previous.to, next.from, 'previous at the start goes back to the track before');
});

test('PL-3: next from the player on a single video, with the car screen behind it, plays and keeps the back button', async () => {
  const { car } = scenario;
  await navigateTo(SINGLE_VIDEO);
  await car.waitForMedia((m) => m.found && !m.paused && videoId(m.url) === videoId(SINGLE_VIDEO), { what: 'the single video playing' });
  await car.waitUntil(() => car.sessionState(), (s) => s.actions & MediaAction.SKIP_TO_NEXT, { what: 'the next button for the single video' });
  await carScreenBehindThePlayer(car);
  const mark = car.log.mark();
  await skipFromThePlayer(car, 'media_next');
  assert.deepEqual(car.linesSince(mark, /play intent given up/), [], 'the next track never needed to give up');
  const card = await cardIs(car, PlaybackStateCompat.PLAYING, 'the card playing the next track');
  assert.ok(card.actions & MediaAction.SKIP_TO_PREVIOUS, 'back button after next');
});

test('PL-8: holding next with another screen in front moves the media forward on the same track', async () => {
  const { car } = scenario;
  await car.openLauncher();
  const before = await car.waitForMedia((m) => m.found && !m.paused && m.time > 3, { what: 'the track playing' });
  const heldAt = Date.now();
  await car.wheel('MEDIA_NEXT', 'hold');
  const movedPastPlayback = (m) => m.time - before.time > (Date.now() - heldAt) / 1000 + 2;
  const after = await car.waitForMedia((m) => !m.paused && movedPastPlayback(m), { timeout: 15_000, what: 'the media moved forward' });
  assert.equal(videoId(after.url), videoId(before.url), 'still the same track');
});
