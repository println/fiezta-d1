import { test, beforeEach } from 'node:test';
import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import { JSDOM } from 'jsdom';

const source = readFileSync(new URL('../../app/hyflex/src/main/assets/hyflex/bootstrap.js', import.meta.url), 'utf8');

let window;
let clip;

beforeEach(() => {
  window = new JSDOM('<!doctype html><video id="clip" src="clip.mp4"></video>',
    { url: 'https://example.com/', runScripts: 'outside-only' }).window;
  window.eval(source);
  clip = window.document.getElementById('clip');
});

function makePlayable() {
  clip.getBoundingClientRect = () => ({ width: 640, height: 360, top: 0 });
  Object.defineProperty(clip, 'readyState', { value: 4 });
  let requested = 0;
  clip.requestFullscreen = () => { requested++; return Promise.resolve(); };
  return () => requested;
}

test('enterFullscreen waits while there is no playable video', () => {
  assert.equal(window.__hyflexPage.enterFullscreen(), 'pending');
});

test('enterFullscreen asks the playable video for fullscreen', () => {
  const requests = makePlayable();
  assert.equal(window.__hyflexPage.enterFullscreen(), 'applied');
  assert.equal(requests(), 1);
});

test('exitFullscreen waits while the page is not fullscreen', () => {
  assert.equal(window.__hyflexPage.exitFullscreen(), 'pending');
});
