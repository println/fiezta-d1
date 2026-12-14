import { test } from 'node:test';
import assert from 'node:assert/strict';
import { BACKGROUND_SCREEN, browserStateIs, tapCar, useCar } from './lib/scenario.mjs';

const VIDEO = { x: 400, y: 240 };

const scenario = useCar({ autoFullscreenOn: ['youtube.com'] });

test('CR-1: opening the car screen keeps playing, with the player in view', async () => {
  const { car } = scenario;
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

test('CR-31: the car screen goes fullscreen by itself once it is in front and the media plays', async () => {
  const { car } = scenario;
  const mark = await car.openCarScreen();
  await car.log.waitFor(/auto fullscreen \w+ -> ENTERED/, { from: mark, timeout: 30_000 });
  assert.deepEqual(car.linesSince(mark, /auto fullscreen \w+ -> GAVE_UP/), [], 'it never gave up');
  await browserStateIs(car, (s) => s.fullscreen && s.presence === 'FOREGROUND', 'the browser fullscreen and in front');
  const page = await car.page();
  await page.evaluate('document.exitFullscreen()', { userGesture: true });
  page.close();
  await browserStateIs(car, (s) => !s.fullscreen, 'the browser out of fullscreen');
});

test('CR-26: fullscreen lost to another screen comes back when the car screen returns, even after a touch on the video', async () => {
  const { car } = scenario;
  const entered = await car.openCarScreen();
  await car.log.waitFor(/auto fullscreen \w+ -> ENTERED/, { from: entered, timeout: 30_000 });
  tapCar(car, VIDEO);
  await car.openLauncher();
  await browserStateIs(car, (s) => !s.fullscreen, 'the browser out of fullscreen behind the launcher');
  const back = await car.openCarScreen();
  await car.log.waitFor(/auto fullscreen \w+ -> ENTERED/, { from: back, timeout: 30_000 });
  await browserStateIs(car, (s) => s.fullscreen && s.presence === 'FOREGROUND', 'the browser fullscreen again');
  await car.openLauncher();
});
