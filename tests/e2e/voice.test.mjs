import { test } from 'node:test';
import assert from 'node:assert/strict';
import { spokenWav } from './lib/voice.mjs';
import { OPENED_THE_CAR_SCREEN, useCar } from './lib/scenario.mjs';

const scenario = useCar();

const PLAYER_SEARCH = /PlayerMediaClient: (\[[^\]]+\] )?player search/i;
const ASK_ATTEMPTS = 3;

async function askUntilTheSearchArrives(car, wav) {
  for (let attempt = 1; ; attempt++) {
    const mark = await car.ask(wav);
    const arrived = await car.log.waitFor(PLAYER_SEARCH, { from: mark, timeout: 30_000 }).catch(() => null);
    if (arrived) return mark;
    if (attempt === ASK_ATTEMPTS) throw new Error(`the assistant never passed the search on, after ${ASK_ATTEMPTS} attempts`);
    await car.openLauncher();
  }
}

test('CR-2: asking the assistant opens the first video and plays it, without the car screen', async () => {
  const { car } = scenario;
  const wav = await spokenWav('play-legiao-urbana', 'Toque Legião Urbana no Fiezta');
  const mark = await askUntilTheSearchArrives(car, wav);
  await car.log.waitFor(/VoiceSearch: Search \d+ result/, { from: mark, timeout: 60_000 });
  const media = await car.waitForMedia((m) => m.found && !m.paused && new URL(m.url).pathname === '/watch', {
    what: 'the searched video playing'
  });
  assert.ok(media);
  assert.deepEqual(car.linesSince(mark, OPENED_THE_CAR_SCREEN), [], 'the car screen stayed closed');
});
