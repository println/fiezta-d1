import { readFileSync, rmSync, writeFileSync } from 'node:fs';
import { tmpdir } from 'node:os';
import { join } from 'node:path';
import { setTimeout as sleep } from 'node:timers/promises';
import { bestMatch, decodePng, scaled } from './png.mjs';

const LAUNCHER_ICON = decodePng(readFileSync(new URL('../fixtures/fiezta-launcher-icon.png', import.meta.url)));
const BAR_ICON = scaled(LAUNCHER_ICON, 40);
const PLAYER_ICON = decodePng(readFileSync(new URL('../fixtures/player-fiezta-icon.png', import.meta.url)));
const PLAYER_ICON_SPOTS = [{ x: 205, y: 352 }, { x: 743, y: 352 }];
const PLAYER_SPOT_SLACK = 12;
const LAUNCHER_AREA = { left: 36, right: 764, top: 40, bottom: 380, step: 4 };
const BAR_AREA = { left: 200, right: 620, top: 420, bottom: 456, step: 2 };
const MATCHES_BELOW = 30;
const SPOT_SLACK = 4;
const SPOT_FILE = join(tmpdir(), 'fiezta-e2e-icon-spot.json');

export async function fieztaIconSpot(car) {
  const remembered = rememberedSpot();
  if (remembered) {
    if (remembered.place === 'launcher') await car.openLauncher();
    const settled = await settlesAt(car, remembered);
    if (settled) return settled;
    rmSync(SPOT_FILE, { force: true });
  }
  const found = await search(car);
  const settled = found && await settlesAt(car, found);
  if (settled) writeFileSync(SPOT_FILE, JSON.stringify(settled));
  return settled;
}

export async function playerFieztaIconSpot(car, timeout = 15_000) {
  const deadline = Date.now() + timeout;
  while (Date.now() < deadline) {
    for (const spot of PLAYER_ICON_SPOTS) {
      const match = await matchIn(car, PLAYER_ICON, around(spot, PLAYER_SPOT_SLACK));
      if (match) return { x: match.x, y: match.y };
    }
    await sleep(500);
  }
  return null;
}

async function search(car) {
  const onTheBar = await matchIn(car, BAR_ICON, BAR_AREA);
  if (onTheBar) return { place: 'bar', x: onTheBar.x, y: onTheBar.y };
  await car.openLauncher();
  const deadline = Date.now() + 15_000;
  while (Date.now() < deadline) {
    const onTheLauncher = await matchIn(car, LAUNCHER_ICON, LAUNCHER_AREA);
    if (onTheLauncher) return { place: 'launcher', x: onTheLauncher.x, y: onTheLauncher.y };
    await sleep(500);
  }
  return null;
}

async function settlesAt(car, spot, timeout = 10_000) {
  const icon = spot.place === 'bar' ? BAR_ICON : LAUNCHER_ICON;
  const area = { left: spot.x - SPOT_SLACK, right: spot.x + SPOT_SLACK, top: spot.y - SPOT_SLACK, bottom: spot.y + SPOT_SLACK, step: 2 };
  const deadline = Date.now() + timeout;
  let previous = null;
  while (Date.now() < deadline) {
    const match = await matchIn(car, icon, area);
    if (match && previous && match.x === previous.x && match.y === previous.y) return { ...spot, x: match.x, y: match.y };
    previous = match;
    await sleep(300);
  }
  return null;
}

async function matchIn(car, icon, area) {
  const match = bestMatch(await car.unit.screen(), icon, area);
  return match.difference < MATCHES_BELOW ? match : null;
}

function rememberedSpot() {
  try {
    return JSON.parse(readFileSync(SPOT_FILE, 'utf8'));
  } catch {
    return null;
  }
}

const around = ({ x, y }, slack) => ({ left: x - slack, right: x + slack, top: y - slack, bottom: y + slack, step: 1 });
