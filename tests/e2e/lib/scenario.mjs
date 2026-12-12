import { before, after } from 'node:test';
import { pageSession } from './devtools.mjs';
import { CarSession } from './car.mjs';

export const BACKGROUND_SCREEN = '320x180';
export const TRUSTED_POSITION_STEP_SECONDS = 3;
export const OPENED_THE_CAR_SCREEN = /CarScreenLauncher: Requested the car screen/;

export const CAR_TOOLBAR = { x: 400, y: 200 };
export const CAR_SETTINGS = { x: 38, y: 358 };
export const ZOOM_IN = { x: 362, y: 225 };
export const ZOOM_RESET = { x: 257, y: 225 };
export const CLOSE_SETTINGS = { x: 391, y: 48 };

export function useCar({ playing = true, autoFullscreenOn = [] } = {}) {
  const scenario = {};
  before(async () => {
    scenario.car = await CarSession.start({ autoFullscreenOn });
    if (playing) await scenario.car.playFromCar();
  });
  after(() => scenario.car.stop());
  return scenario;
}

export const playingInBackground = (car, what) =>
  car.waitForMedia((m) => m.found && !m.paused && m.screen === BACKGROUND_SCREEN, { what });

export const cardIs = (car, state, what) => car.waitUntil(() => car.sessionState(), (s) => s.state === state, { what });

export const browserStateIs = (car, predicate, what) => car.waitUntil(() => car.browserState(), predicate, { timeout: 10_000, what });

export const slotNear = (car, seconds) => car.waitUntil(() => car.slot(),
  (s) => Math.abs(s.positionMillis / 1000 - seconds) <= TRUSTED_POSITION_STEP_SECONDS, { what: `the slot at ${seconds}s` });

export const tapCar = (car, { x, y }) => car.unit.tap(x, y);

export async function navigateTo(url) {
  const page = await pageSession(/youtube|./);
  await page.evaluate(`location.href = ${JSON.stringify(url)}`);
  page.close();
}

export async function carScreenInFront(car) {
  if ((await car.browserState()).presence !== 'FOREGROUND') await car.openCarScreen();
  return browserStateIs(car, (s) => s.presence === 'FOREGROUND', 'the car screen in front with focus');
}
