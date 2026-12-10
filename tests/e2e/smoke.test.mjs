import { test, before, after } from 'node:test';
import assert from 'node:assert/strict';
import { setTimeout as sleep } from 'node:timers/promises';
import { shell } from './lib/adb.mjs';
import { config } from './lib/config.mjs';
import { pageSession } from './lib/devtools.mjs';
import { CarSession, MediaAction, PlaybackStateCompat } from './lib/car.mjs';
import { spokenWav } from './lib/voice.mjs';

const BACKGROUND_SCREEN = '320x180';
const TRUSTED_POSITION_STEP_SECONDS = 3;
const FOCUS_HELD_BY_THE_HEAD_UNIT_MILLIS = 5_000;
const OPENED_THE_CAR_SCREEN = /CarScreenLauncher: Requested the car screen/;

let car;

before(async () => {
  car = await CarSession.start();
});

after(() => car.stop());

function playingInBackground(what) {
  return car.waitForMedia((m) => m.found && !m.paused && m.screen === BACKGROUND_SCREEN, { what });
}

function cardIs(state, what) {
  return car.waitUntil(() => car.sessionState(), (s) => s.state === state, { what });
}

async function navigateTo(url) {
  const page = await pageSession(/./);
  await page.evaluate(`location.href = ${JSON.stringify(url)}`);
  page.close();
}

const slotNear = (seconds) => car.waitUntil(() => car.slot(),
  (s) => Math.abs(s.positionMillis / 1000 - seconds) <= TRUSTED_POSITION_STEP_SECONDS, { what: `the slot at ${seconds}s` });

test('MS-2: play with the app cold creates the car browser and plays in the background', async () => {
  const mark = await car.playFromCar();
  assert.ok(car.linesSince(0, /car browser created/i).length > 0, 'the browser was created for the media');
  await playingInBackground('playback in the background window');
  assert.deepEqual(car.linesSince(mark, OPENED_THE_CAR_SCREEN), []);
});

test('PL-2, CR-4, PL-5: the card, the sound and the history of what plays', async () => {
  const session = await cardIs(PlaybackStateCompat.PLAYING, 'the card playing');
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

test('CR-2: with the car screen closed, the media keys go through the media server', async () => {
  const mark = car.log.mark();
  car.unit.key('media_pause');
  await car.log.waitFor(/PlayerMediaClient: (\[[^\]]+\] )?player command pause/i, { from: mark, timeout: 10_000 });
  const paused = await car.waitForMedia((m) => m.paused, { timeout: 10_000, what: 'the pause' });
  await cardIs(PlaybackStateCompat.PAUSED, 'the card paused');
  await slotNear(paused.time);

  car.unit.key('media_play');
  await car.log.waitFor(/PlayerMediaClient: (\[[^\]]+\] )?player command play/i, { from: mark, timeout: 10_000 });
  await playingInBackground('playing again');

  const page = await car.page();
  const before = await page.media();
  const ending = car.log.mark();
  await page.seekToEnd(5);
  page.close();
  await car.waitForMedia((m) => m.url !== before.url && !m.paused && m.time > 1, { what: 'the next track after the end' });
  assert.deepEqual(car.linesSince(ending, /Execute (Pause|Stop)/), [], 'the end of a track is no pause');
});

test('CR-5, CR-6: the media keeps playing after the head unit takes the video and the nav focus', async () => {
  for (const focus of ['video', 'nav']) {
    car.unit.focus(focus);
    await sleep(FOCUS_HELD_BY_THE_HEAD_UNIT_MILLIS);
    car.unit.focus(focus);
    await car.waitForMedia((m) => !m.paused, { timeout: 15_000, what: `playback after the ${focus} focus came back` });
  }
});

test('CR-1: opening the car screen keeps playing, with the player in view', async () => {
  await car.playedAtLeast(3);
  const before = await car.media();
  const mark = await car.openCarScreen();
  await car.waitForMedia((m) => m.screen !== BACKGROUND_SCREEN && !m.paused && m.time > before.time + 2, {
    what: `playback on the car screen past ${before.time}s`
  });
  assert.deepEqual(car.linesSince(mark, /Execute (Pause|Stop)/), [], 'nothing paused it on the way');
  await car.waitUntil(() => car.playerInView(), (p) => p.found && p.visible, { what: 'the player in view' });
  await car.openLauncher();
});

const CAR_TOOLBAR = { x: 400, y: 200 };
const CAR_SETTINGS = { x: 38, y: 358 };
const ZOOM_IN = { x: 362, y: 225 };
const ZOOM_RESET = { x: 257, y: 225 };
const CLOSE_SETTINGS = { x: 391, y: 48 };

const tapCar = ({ x, y }) => car.unit.tap(x, y);

function browserStateIs(predicate, what) {
  return car.waitUntil(() => car.browserState(), predicate, { timeout: 10_000, what });
}

test('CR-31: the car screen goes fullscreen by itself once it is in front and the media plays', async () => {
  const mark = await car.openCarScreen();
  await car.log.waitFor(/auto fullscreen \w+ -> ENTERED/, { from: mark, timeout: 30_000 });
  assert.deepEqual(car.linesSince(mark, /auto fullscreen \w+ -> GAVE_UP/), [], 'it never gave up');
  await browserStateIs((s) => s.fullscreen && s.presence === 'FOREGROUND', 'the browser fullscreen and in front');
  const page = await car.page();
  await page.evaluate('document.exitFullscreen()', { userGesture: true });
  page.close();
  await browserStateIs((s) => !s.fullscreen, 'the browser out of fullscreen');
});

test('CR-32: a page field opens the car keyboard, takes its text and closes it', async () => {
  const page = await car.page();
  await page.evaluate(`(() => {
    const field = document.createElement('input');
    field.id = 'e2e-field';
    document.body.prepend(field);
    field.focus();
    window.nativecallbacks.showKeyboard('fiezta');
  })()`);
  await browserStateIs((s) => s.keyboardField === 'fiezta', 'the keyboard open on the field');
  await car.waitUntil(() => page.evaluate("document.getElementById('e2e-field').value"), (v) => v === 'fiezta', { timeout: 10_000, what: 'the keyboard text in the field' });
  await page.evaluate('window.nativecallbacks.hideKeyboard()');
  await browserStateIs((s) => !('keyboardField' in s), 'the keyboard closed');
  await page.evaluate("document.getElementById('e2e-field').remove()");
  page.close();
});

test('CR-33: the zoom buttons of the car settings zoom the page', async () => {
  if ((await car.browserState()).presence !== 'FOREGROUND') await car.openCarScreen();
  const state = await browserStateIs((s) => s.zoom === 100, 'the page at 100%');
  if (state.fullscreen) {
    const page = await car.page();
    await page.evaluate('document.exitFullscreen()', { userGesture: true });
    page.close();
    await browserStateIs((s) => !s.fullscreen, 'the browser out of fullscreen');
  }
  tapCar(CAR_TOOLBAR);
  await sleep(1_000);
  tapCar(CAR_SETTINGS);
  await sleep(1_000);
  tapCar(ZOOM_IN);
  await browserStateIs((s) => s.zoom === 110, 'the page at 110%');
  tapCar(ZOOM_RESET);
  await browserStateIs((s) => s.zoom === 100, 'the page back at 100%');
  tapCar(CLOSE_SETTINGS);
  await car.openLauncher();
});

test.skip('PL-7: leaving the media for a page without media leaves the card paused on that media', async () => {
  const before = await cardIs(PlaybackStateCompat.PLAYING, 'the card playing');
  await navigateTo('https://www.google.com');
  const paused = await cardIs(PlaybackStateCompat.PAUSED, 'the card paused after leaving the media');
  assert.equal(paused.description, before.description, 'the card still shows the media');
  assert.ok(!(await car.history()).some((entry) => JSON.stringify(entry).includes('google.com')), 'no page without media in the history');
  assert.ok(!(await car.slot()).uri.includes('google.com'), 'the slot keeps the media');
});

test('CR-2: asking the assistant opens the first video and plays it, without the car screen', async () => {
  const wav = await spokenWav('play-legiao-urbana', 'Toque Legião Urbana no Fiezta');
  const mark = await car.ask(wav);
  await car.log.waitFor(/PlayerMediaClient: (\[[^\]]+\] )?player search/i, { from: mark, timeout: 30_000 });
  await car.log.waitFor(/VoiceSearch: Search \d+ result/, { from: mark, timeout: 60_000 });
  const media = await car.waitForMedia((m) => m.found && !m.paused && new URL(m.url).pathname === '/watch', {
    what: 'the searched video playing'
  });
  assert.ok(media);
  assert.deepEqual(car.linesSince(mark, OPENED_THE_CAR_SCREEN), [], 'the car screen stayed closed');
});

test('MS-4: losing the car while playing leaves the slot, and reconnecting resumes it in the background', async () => {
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
  await car.playedAtLeast(3);
  const slot = await car.waitUntil(() => car.slot(), (s) => s?.positionMillis > 0, { what: 'a position saved while playing' });
  await shell(`am force-stop ${config.packageName}`);
  await car.playFromCar();
  const resumedFrom = slot.positionMillis / 1000 - TRUSTED_POSITION_STEP_SECONDS;
  await car.waitForMedia((m) => m.found && !m.paused && m.time >= resumedFrom, {
    timeout: 15_000, what: `playback resumed from the slot at ${slot.positionMillis}ms`
  });
});
