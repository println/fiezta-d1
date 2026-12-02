import { test, before, after } from 'node:test';
import assert from 'node:assert/strict';
import { Sample } from './lib/sample.mjs';

let sample;

before(async () => {
  sample = await Sample.start();
});

after(() => sample.stop());

async function runsOnNextDocument() {
  const from = await sample.command('open', '/lab');
  await sample.waitFor('stage IDLE', { from });
  return sample.evaluate('window.scriptRuns || []');
}

test('a script added at document start runs before the page is parsed, on every document', async () => {
  await sample.command('addScript', 'DOCUMENT_START');
  assert.deepEqual(await runsOnNextDocument(), ['DOCUMENT_START loading']);
  assert.deepEqual(await runsOnNextDocument(), ['DOCUMENT_START loading']);
  await sample.command('removeScript', 'DOCUMENT_START');
});

test('scripts added at document end and idle run once the document gets there', async () => {
  await sample.command('addScript', 'DOCUMENT_END');
  await sample.command('addScript', 'DOCUMENT_IDLE');
  const runs = await runsOnNextDocument();
  assert.equal(runs.length, 2);
  assert.match(runs[0], /^DOCUMENT_END (interactive|complete)$/);
  assert.match(runs[1], /^DOCUMENT_IDLE (interactive|complete)$/);
  await sample.command('removeScript', 'DOCUMENT_END');
  await sample.command('removeScript', 'DOCUMENT_IDLE');
});

test('a removed script no longer runs on the next document', async () => {
  await sample.command('addScript', 'DOCUMENT_START');
  await sample.command('removeScript', 'DOCUMENT_START');
  assert.deepEqual(await runsOnNextDocument(), []);
});
