import { test } from 'node:test';
import assert from 'node:assert/strict';
import { playerFieztaIconSpot } from './lib/fiezta-icon.mjs';
import { browserStateIs, tapCar, useCar } from './lib/scenario.mjs';

const scenario = useCar({ autoFullscreenOn: ['youtube.com'] });

const MEDIA_CARD = { x: 637, y: 173 };
const VIDEO_CENTER = { x: 400, y: 240 };
const QUICK_ITEMS = ['BACK', 'HOME', 'PLAY_PAUSE', 'FULL_SCREEN'];

async function chooseFullScreen(car) {
  const mark = car.log.mark();
  await car.wheel('MEDIA_NEXT', 'tap+hold');
  await car.log.waitFor(/CarQuickMenu: quick menu opened/, { from: mark, timeout: 10_000 });
  for (const step of QUICK_ITEMS.slice(1)) {
    await car.wheel('MEDIA_NEXT');
    await car.log.waitFor(new RegExp(`CarQuickMenu: quick menu selected ${step}`), { from: mark, timeout: 10_000 });
  }
  await car.wheel('MEDIA_NEXT', 'hold');
  await car.log.waitFor(/CarQuickMenu: quick menu chose FULL_SCREEN/, { from: mark, timeout: 10_000 });
}

test('CR-26: the car screen opened from the player without focus goes fullscreen with no touch, shows its controls on a touch, and the quick actions toggle it', async () => {
  const { car } = scenario;
  await car.playedAtLeast(3);
  tapCar(car, MEDIA_CARD);
  const icon = await playerFieztaIconSpot(car);
  assert.ok(icon, 'the Fiezta icon on the player');
  const mark = car.log.mark();
  tapCar(car, icon);
  const opened = await car.waitForForeground((c) => c.startsWith('stream.qorvanel.media/'), mark, 15_000);
  assert.ok(opened, 'the player icon opened the car screen');
  await car.log.waitFor(/auto fullscreen \w+ -> ENTERED/, { from: mark, timeout: 30_000 });
  await browserStateIs(car, (s) => s.fullscreen && s.presence !== 'FOREGROUND', 'fullscreen with the car window out of focus');

  const touched = car.log.mark();
  tapCar(car, VIDEO_CENTER);
  await car.log.waitFor(/FullscreenControls: controls shown/, { from: touched, timeout: 10_000 });
  await browserStateIs(car, (s) => s.fullscreen, 'still full screen after the touch');

  await chooseFullScreen(car);
  await browserStateIs(car, (s) => !s.fullscreen, 'out of full screen by the quick actions');
  await chooseFullScreen(car);
  await browserStateIs(car, (s) => s.fullscreen, 'full screen again by the quick actions');
  await car.openLauncher();
});

test('CR-26: holding next in full screen moves the video forward and keeps it in full screen', async () => {
  const { car } = scenario;
  await car.playedAtLeast(3);
  tapCar(car, MEDIA_CARD);
  const icon = await playerFieztaIconSpot(car);
  assert.ok(icon, 'the Fiezta icon on the player');
  const mark = car.log.mark();
  tapCar(car, icon);
  await car.waitForForeground((c) => c.startsWith('stream.qorvanel.media/'), mark, 15_000);
  await car.log.waitFor(/auto fullscreen \w+ -> ENTERED/, { from: mark, timeout: 30_000 });
  const before = await car.waitForMedia((m) => m.found && !m.paused, { what: 'the video playing in full screen' });
  const heldAt = Date.now();
  await car.wheel('MEDIA_NEXT', 'hold');
  const movedPastPlayback = (m) => m.time - before.time > (Date.now() - heldAt) / 1000 + 2;
  const after = await car.waitForMedia((m) => !m.paused && movedPastPlayback(m), { timeout: 15_000, what: 'the video moved forward' });
  assert.equal(after.url, before.url, 'still the same video');
  await browserStateIs(car, (s) => s.fullscreen, 'still full screen after holding next');
  await car.openLauncher();
});
