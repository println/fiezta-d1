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
  let time = 0;
  Object.defineProperty(clip, 'currentTime', { get: () => time, set: (value) => { time = value; } });
});

function seekableUpTo(end) {
  Object.defineProperty(clip, 'seekable', {
    value: end === null ? { length: 0 } : { length: 1, start: () => 0, end: () => end }
  });
}

test('a seek inside the seekable range is applied', () => {
  seekableUpTo(600);
  assert.equal(window.__hyflexMedia.seekTo(300), 'applied');
  assert.equal(clip.currentTime, 300);
});

test('a seek past the seekable range goes as far as it can', () => {
  seekableUpTo(120);
  assert.equal(window.__hyflexMedia.seekTo(300), 'partial');
  assert.equal(clip.currentTime, 120);
});

test('a seek with nothing seekable yet waits', () => {
  seekableUpTo(null);
  assert.equal(window.__hyflexMedia.seekTo(300), 'pending');
  assert.equal(clip.currentTime, 0);
});
