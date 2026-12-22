import { test } from 'node:test';
import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import { JSDOM } from 'jsdom';

const gaps = (positions) => positions.slice(1).map((position, index) => position - positions[index]);

const source = readFileSync(new URL('../../app/hyflex/src/main/assets/hyflex/bootstrap.js', import.meta.url), 'utf8')
  .replace('__DOCUMENT_ID__', 'document-1');

function playingPage() {
  const window = new JSDOM('<!doctype html><video src="https://example.com/clip.mp4"></video>',
    { url: 'https://example.com/', runScripts: 'outside-only' }).window;
  const video = window.document.querySelector('video');
  let position = 0;
  Object.defineProperty(video, 'paused', { get: () => false });
  Object.defineProperty(video, 'readyState', { get: () => 4 });
  Object.defineProperty(video, 'currentTime', { get: () => position, set: (value) => { position = value; } });
  let now = 1_000_000;
  window.Date.now = () => now;
  const published = [];
  const promised = [];
  window.hyflexdoc = {
    onStage: () => {},
    onMediaEvent: () => {},
    onMediaState: (...args) => { published.push(args[3]); promised.push(args[10]); }
  };
  window.eval(source);
  const playFor = (seconds) => {
    for (let step = 0; step < seconds * 4; step++) {
      now += 250;
      position += 0.25;
      video.dispatchEvent(new window.Event('timeupdate', { bubbles: true }));
    }
  };
  return { published, promised, playFor };
}

test('the position goes out every half second at the start of a track, so restart or go back is decided on a fresh one', () => {
  const { published, playFor } = playingPage();
  published.length = 0;
  playFor(4);
  assert.deepEqual(gaps(published), [0.5, 0.5, 0.5, 0.5, 0.5, 0.5, 0.5]);
});

test('each reading says when the next one comes, and the next one comes then', () => {
  const { published, promised, playFor } = playingPage();
  published.length = 0;
  promised.length = 0;
  playFor(12);
  assert.deepEqual(gaps(published), promised.slice(0, -1));
  assert.equal(promised[0], 0.5);
  assert.equal(promised.at(-1), 2);
});

test('past the start of a track the position goes out every two seconds', () => {
  const { published, playFor } = playingPage();
  playFor(6);
  published.length = 0;
  playFor(6);
  assert.deepEqual(gaps(published), [2, 2]);
});
