import { test } from 'node:test';
import assert from 'node:assert/strict';
import { spokenWav } from './lib/voice.mjs';
import { OPENED_THE_CAR_SCREEN, useCar } from './lib/scenario.mjs';

const scenario = useCar();

test('CR-2: asking the assistant opens the first video and plays it, without the car screen', async () => {
  const { car } = scenario;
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
