import { test } from 'node:test';
import assert from 'node:assert/strict';
import { setTimeout as sleep } from 'node:timers/promises';
import { spokenWav } from './lib/voice.mjs';
import { config } from './lib/config.mjs';
import { CAR_SETTINGS, CAR_TOOLBAR, CLOSE_SETTINGS, FULLSCREEN_TILE, browserStateIs, carScreenInFront, navigateTo, tapCar, useCar } from './lib/scenario.mjs';

const scenario = useCar();

test('CR-32: a page field opens the car keyboard, takes its text and closes it', async () => {
  const { car } = scenario;
  await carScreenInFront(car);
  const page = await car.page();
  await page.evaluate(`(() => {
    const field = document.createElement('input');
    field.id = 'e2e-field';
    document.body.prepend(field);
    field.focus();
    window.nativecallbacks.showKeyboard('fiezta');
  })()`);
  await browserStateIs(car, (s) => s.keyboardField === 'fiezta', 'the keyboard open on the field');
  await car.waitUntil(() => page.evaluate("document.getElementById('e2e-field').value"), (v) => v === 'fiezta', { timeout: 10_000, what: 'the keyboard text in the field' });
  await page.evaluate('window.nativecallbacks.hideKeyboard()');
  await browserStateIs(car, (s) => !('keyboardField' in s), 'the keyboard closed');
  await page.evaluate("document.getElementById('e2e-field').remove()");
  page.close();
});


async function onPage(car, expression) {
  const page = await car.page();
  try {
    return await page.evaluate(expression);
  } finally {
    page.close();
  }
}

const selectedVideo = (car) => onPage(car, `document.querySelector('.fiezta-list-selected')?.textContent.trim().slice(0, 80) ?? null`);

test('CR-31: a press of the wheel keys walks the videos of a YouTube list', async () => {
  const { car } = scenario;
  await carScreenInFront(car);
  await navigateTo('https://m.youtube.com/results?search_query=legiao+urbana');
  await car.waitUntil(() => car.browserState(), (s) => s.url?.includes('/results'), { what: 'the results page' });
  await car.waitUntil(() => onPage(car, 'document.querySelectorAll("ytm-video-with-context-renderer").length'),
    (count) => count > 1, { what: 'the videos of the results' });

  car.unit.key('media_next');
  const first = await car.waitUntil(() => selectedVideo(car), (title) => !!title, { what: 'the first video selected' });
  car.unit.key('media_next');
  const second = await car.waitUntil(() => selectedVideo(car), (title) => !!title && title !== first, { what: 'the next video selected' });
  car.unit.key('media_previous');
  await car.waitUntil(() => selectedVideo(car), (title) => title === first, { what: `the selection back on ${first}` });
  assert.ok(second);

  await car.wheel('MEDIA_NEXT', 'hold');
  await car.waitForMedia((m) => m.found && new URL(m.url).pathname === '/watch', { timeout: 30_000, what: 'the selected video opened' });
});

const QUICK_ITEMS = ['BACK', 'HOME', 'PLAY_PAUSE', 'FULL_SCREEN', 'SETTINGS'];
const VIDEO = { x: 400, y: 240 };

async function runQuickItem(car, item) {
  const mark = car.log.mark();
  await car.wheel('MEDIA_NEXT', 'tap+hold');
  await car.log.waitFor(/CarQuickMenu: quick menu opened/, { from: mark, timeout: 10_000 });
  for (const step of QUICK_ITEMS.slice(1, QUICK_ITEMS.indexOf(item) + 1)) {
    await car.wheel('MEDIA_NEXT');
    await car.log.waitFor(new RegExp(`CarQuickMenu: quick menu selected ${step}`), { from: mark, timeout: 10_000 });
  }
  await car.wheel('MEDIA_NEXT', 'hold');
  await car.log.waitFor(new RegExp(`CarQuickMenu: quick menu chose ${item}`), { from: mark, timeout: 10_000 });
}

const HUMAN_PAUSE_MILLIS = 10_000;

async function sayCommand(car, name, text, mediaCommand) {
  const wav = await spokenWav(name, text);
  await sleep(HUMAN_PAUSE_MILLIS);
  const mark = car.log.mark();
  await car.wheel('MEDIA_PREVIOUS', 'tap+hold');
  await car.log.waitFor(/Voice input from the (car|phone) microphone/, { from: mark, timeout: 10_000 });
  car.unit.speak(wav);
  const heard = await car.log.waitFor(/voice command heard/, { from: mark, timeout: 20_000 });
  const afterHeard = car.log.lines.indexOf(heard, mark);
  await car.log.waitFor(new RegExp(`\\] ${mediaCommand} CONFIRMED`), { from: afterHeard, timeout: 20_000 });
  await browserStateIs(car, (s) => s.voice === 'IDLE', 'the voice command closed');
}

async function screenIn(car, fullscreen) {
  await carScreenInFront(car);
  if (!(await car.media()).url?.startsWith(config.videoUrl)) await navigateTo(config.videoUrl);
  await car.waitForMedia((m) => m.found && !m.paused && m.time > 1, { what: 'the known video playing' });
  if ((await car.browserState()).fullscreen === fullscreen) return;
  await runQuickItem(car, 'FULL_SCREEN');
  await browserStateIs(car, (s) => s.fullscreen === fullscreen, fullscreen ? 'full screen' : 'out of full screen');
  if (fullscreen) tapCar(car, VIDEO);
}

for (const fullscreen of [false, true]) {
  const mode = fullscreen ? 'in full screen' : 'out of full screen';

  test(`CR-30: the quick actions pause and play ${mode}`, async () => {
    const { car } = scenario;
    await screenIn(car, fullscreen);
    await runQuickItem(car, 'PLAY_PAUSE');
    await car.waitForMedia((m) => m.paused, { timeout: 10_000, what: 'paused by the quick actions' });
    await runQuickItem(car, 'PLAY_PAUSE');
    await car.waitForMedia((m) => !m.paused, { timeout: 10_000, what: 'playing again by the quick actions' });
    assert.equal((await car.browserState()).fullscreen, fullscreen, 'the screen mode stayed');
  });

  test(`CR-29: the voice command modal pauses and plays ${mode}`, async () => {
    const { car } = scenario;
    await screenIn(car, fullscreen);
    await sayCommand(car, 'command-pause', 'Pausar', 'pause');
    await car.waitForMedia((m) => m.paused, { timeout: 10_000, what: 'paused by voice' });
    await sayCommand(car, 'command-play', 'Tocar', 'play');
    await car.waitForMedia((m) => !m.paused, { timeout: 10_000, what: 'playing again by voice' });
    assert.equal((await car.browserState()).fullscreen, fullscreen, 'the screen mode stayed');
  });
}

async function leaveFullscreen(car) {
  if (!(await car.browserState()).fullscreen) return;
  const page = await car.page();
  await page.evaluate('document.exitFullscreen()', { userGesture: true });
  page.close();
  await browserStateIs(car, (s) => !s.fullscreen, 'the browser out of fullscreen');
}

async function walkSettingsTo(car, key, tile) {
  const mark = car.log.mark();
  await car.wheel(key);
  await car.log.waitFor(new RegExp(`CarSettingsSelection: selected (car_settings_)?${tile}`), { from: mark, timeout: 10_000 });
}

const TILES_BEFORE_ZOOM_IN = ['fullscreen_auto_button', 'fullscreen_page_button', 'fullscreen_native_button', 'favorite_button',
  'home_button', 'desktop_button', 'adblock_button', 'zoom_out_button', 'zoom_reset_button', 'zoom_in_button'];

test('CR-33: the wheel walks the car settings opened from the quick actions, and its zoom buttons zoom the page', async () => {
  const { car } = scenario;
  await carScreenInFront(car);
  await leaveFullscreen(car);
  await browserStateIs(car, (s) => s.zoom === 100, 'the page at 100%');
  await runQuickItem(car, 'SETTINGS');
  await walkSettingsTo(car, 'MEDIA_NEXT', 'fullscreen_button');
  for (const tile of TILES_BEFORE_ZOOM_IN) await walkSettingsTo(car, 'MEDIA_NEXT', tile);
  await car.wheel('MEDIA_NEXT', 'hold');
  await browserStateIs(car, (s) => s.zoom === 110, 'the page at 110%');
  await walkSettingsTo(car, 'MEDIA_PREVIOUS', 'zoom_reset_button');
  await car.wheel('MEDIA_NEXT', 'hold');
  await browserStateIs(car, (s) => s.zoom === 100, 'the page back at 100%');
  for (const tile of [...TILES_BEFORE_ZOOM_IN.slice(0, 8).reverse(), 'fullscreen_button', 'settings_panel_close']) await walkSettingsTo(car, 'MEDIA_PREVIOUS', tile);
  const mark = car.log.mark();
  await car.wheel('MEDIA_NEXT', 'hold');
  await car.log.waitFor(/CarSettingsSelection: wheel pressed settings_panel_close/, { from: mark, timeout: 10_000 });
});

test('CR-33: a tap on full screen in the car settings puts the video in full screen', async () => {
  const { car } = scenario;
  await screenIn(car, false);
  tapCar(car, CAR_TOOLBAR);
  await sleep(1_000);
  tapCar(car, CAR_SETTINGS);
  await sleep(1_000);
  tapCar(car, FULLSCREEN_TILE);
  await browserStateIs(car, (s) => s.fullscreen, 'the browser in full screen');
  await leaveFullscreen(car);
  await car.openLauncher();
});
