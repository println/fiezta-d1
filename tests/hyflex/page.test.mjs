import { test, before, after } from 'node:test';
import assert from 'node:assert/strict';
import { Sample } from './lib/sample.mjs';

let sample;

before(async () => {
  sample = await Sample.start();
});

after(() => sample.stop());

const sleep = (millis) => new Promise((resolve) => setTimeout(resolve, millis));

async function openForm(focusId) {
  await sample.open('/form');
  await sample.evaluate(`document.getElementById('${focusId}').focus(); true`);
}

async function eventually(expression, expected) {
  let actual;
  for (let attempt = 0; attempt < 20; attempt++) {
    actual = await sample.evaluate(expression);
    if (JSON.stringify(actual) === JSON.stringify(expected)) return;
    await sleep(250);
  }
  assert.deepEqual(actual, expected);
}

test('typed text fills the focused field and announces the change', async () => {
  await openForm('field');
  await sample.command('type', 'hello "car"');
  await eventually(`document.getElementById('field').value`, 'hello "car"');
  assert.equal(await sample.evaluate('window.changes'), 1);
});

test('typed text fills a focused contenteditable', async () => {
  await openForm('editable');
  await sample.command('type', 'notes');
  await eventually(`document.getElementById('editable').innerText`, 'notes');
});

test('enter sends keydown and keyup to the focused field', async () => {
  await openForm('field');
  await sample.command('enter');
  await eventually('window.keys', ['keydown Enter', 'keyup Enter']);
});

test('the aspect ratio fits the elected video', async () => {
  const from = sample.mark();
  await sample.open('/media?src=/clip.mp4');
  await sample.waitFor('state VIDEO ', { from });
  await sample.command('aspect', 'cover');
  await eventually(`document.getElementById('player').style.objectFit`, 'cover');
});

test('full screen reports when the page has no video to show', async () => {
  await sample.open('/form');
  const from = await sample.command('fullscreen');
  await sample.waitFor('fullscreen unavailable', { from, timeout: 10_000 });
});

test('full screen opens the video of the page', async () => {
  const from = sample.mark();
  await sample.open('/media?src=/clip.mp4');
  await sample.waitFor('state VIDEO ', { from });
  const asked = await sample.command('fullscreen');
  await eventually(`document.fullscreenElement && document.fullscreenElement.id`, 'player');
  assert.ok(!sample.events(asked).includes('fullscreen unavailable'));
  await sample.evaluate('document.exitFullscreen().then(() => true)');
});
