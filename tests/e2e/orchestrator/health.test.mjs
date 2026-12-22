import { test } from 'node:test';
import assert from 'node:assert/strict';
import { degradation, withBaseline } from './health.mjs';

const healthy = { memAvailableMb: 5000, load5: 2, appPssMb: 300, androidAutoPssMb: 400 };
const baseline = { appPssMb: 300, androidAutoPssMb: 400 };

test('a healthy emulator has no degradation', () => {
  assert.deepEqual(degradation(healthy, baseline), []);
});

test('low memory, high load and grown processes each degrade the emulator', () => {
  assert.equal(degradation({ ...healthy, memAvailableMb: 1000 }, baseline).length, 1);
  assert.equal(degradation({ ...healthy, load5: 7 }, baseline).length, 1);
  assert.equal(degradation({ ...healthy, appPssMb: 700 }, baseline).length, 1);
  assert.equal(degradation({ ...healthy, androidAutoPssMb: 900 }, baseline).length, 1);
});

test('a killed or frozen app degrades the emulator', () => {
  assert.equal(degradation(healthy, baseline, ['lowmemorykiller: Kill stream.qorvanel.media']).length, 1);
});

test('a process not running yet is not a degradation, and its first reading becomes the baseline', () => {
  assert.deepEqual(degradation({ ...healthy, appPssMb: NaN }, baseline), []);
  assert.deepEqual(withBaseline({ appPssMb: NaN, androidAutoPssMb: 400 }, healthy), baseline);
});
