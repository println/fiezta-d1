import { test } from 'node:test';
import assert from 'node:assert/strict';
import { setTimeout as sleep } from 'node:timers/promises';
import { shell } from './lib/adb.mjs';
import { config } from './lib/config.mjs';
import { PlaybackStateCompat } from './lib/car.mjs';
import { BACKGROUND_SCREEN, OPENED_THE_CAR_SCREEN, TRUSTED_POSITION_STEP_SECONDS, cardIs, navigateTo, playingInBackground, slotNear, useCar } from './lib/scenario.mjs';

const FOCUS_HELD_BY_THE_HEAD_UNIT_MILLIS = 5_000;

const scenario = useCar({ playing: false });

test('MS-2: play with the app cold creates the car browser and plays in the background', async () => {
  const { car } = scenario;
  const mark = await car.playFromCar();
  assert.ok(car.linesSince(0, /car browser created/i).length > 0, 'the browser was created for the media');
  await playingInBackground(car, 'playback in the background window');
  assert.deepEqual(car.linesSince(mark, OPENED_THE_CAR_SCREEN), []);
});

test('CR-2: with the car screen closed, the media keys go through the media server', async () => {
  const { car } = scenario;
  const mark = car.log.mark();
  car.unit.key('media_pause');
  await car.log.waitFor(/PlayerMediaClient: (\[[^\]]+\] )?player command pause/i, { from: mark, timeout: 10_000 });
  const paused = await car.waitForMedia((m) => m.paused, { timeout: 10_000, what: 'the pause' });
  await cardIs(car, PlaybackStateCompat.PAUSED, 'the card paused');
  await slotNear(car, paused.time);

  car.unit.key('media_play');
  await car.log.waitFor(/PlayerMediaClient: (\[[^\]]+\] )?player command play/i, { from: mark, timeout: 10_000 });
  await playingInBackground(car, 'playing again');

  const page = await car.page();
  const before = await page.media();
  const ending = car.log.mark();
  await page.seekToEnd(5);
  page.close();
  await car.waitForMedia((m) => m.url !== before.url && !m.paused && m.time > 1, { what: 'the next track after the end' });
  assert.deepEqual(car.linesSince(ending, /Execute (Pause|Stop)/), [], 'the end of a track is no pause');
});

test('CR-5, CR-6: the media keeps playing after the head unit takes the video and the nav focus', async () => {
  const { car } = scenario;
  for (const focus of ['video', 'nav']) {
    car.unit.focus(focus);
    await sleep(FOCUS_HELD_BY_THE_HEAD_UNIT_MILLIS);
    car.unit.focus(focus);
    await car.waitForMedia((m) => !m.paused, { timeout: 15_000, what: `playback after the ${focus} focus came back` });
  }
});

test.skip('PL-7: leaving the media for a page without media leaves the card paused on that media', async () => {
  const { car } = scenario;
  const before = await cardIs(car, PlaybackStateCompat.PLAYING, 'the card playing');
  await navigateTo('https://www.google.com');
  const paused = await cardIs(car, PlaybackStateCompat.PAUSED, 'the card paused after leaving the media');
  assert.equal(paused.description, before.description, 'the card still shows the media');
  assert.ok(!(await car.history()).some((entry) => JSON.stringify(entry).includes('google.com')), 'no page without media in the history');
  assert.ok(!(await car.slot()).uri.includes('google.com'), 'the slot keeps the media');
});

test('MS-4: losing the car while playing leaves the slot, and reconnecting resumes it in the background', async () => {
  const { car } = scenario;
  await car.playedAtLeast(3);
  const before = await car.media();
  await car.disconnectAbruptly();
  const slot = await car.waitUntil(() => car.slot(), (s) => s?.positionMillis > 0, { what: 'the slot saved' });
  assert.ok(slot.positionMillis / 1000 >= before.time - TRUSTED_POSITION_STEP_SECONDS, `slot ${slot.positionMillis}ms, was at ${before.time}s`);

  const mark = car.log.mark();
  await car.reconnect();
  await car.waitForMedia((m) => !m.paused && m.screen === BACKGROUND_SCREEN
    && m.time >= slot.positionMillis / 1000 - TRUSTED_POSITION_STEP_SECONDS, { what: 'playback from the slot after reconnecting' });
  assert.deepEqual(car.linesSince(mark, OPENED_THE_CAR_SCREEN), []);
});

test('MS-9: an app killed while playing comes back from the slot', async () => {
  const { car } = scenario;
  await car.playedAtLeast(3);
  const slot = await car.waitUntil(() => car.slot(), (s) => s?.positionMillis > 0, { what: 'a position saved while playing' });
  await shell(`am force-stop ${config.packageName}`);
  await car.playFromCar();
  const resumedFrom = slot.positionMillis / 1000 - TRUSTED_POSITION_STEP_SECONDS;
  await car.waitForMedia((m) => m.found && !m.paused && m.time >= resumedFrom, {
    timeout: 15_000, what: `playback resumed from the slot at ${slot.positionMillis}ms`
  });
});
