import { test } from 'node:test';
import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import { JSDOM } from 'jsdom';

const source = readFileSync(new URL('../../app/hyflex/src/main/assets/hyflex/bootstrap.js', import.meta.url), 'utf8');

function pageWithVideo() {
  return new JSDOM('<!doctype html><video id="clip" src="https://example.com/clip.mp4"></video>',
    { url: 'https://example.com/', runScripts: 'outside-only' }).window;
}

test('a script injected before the bootstrap takes over the Hyflex log', () => {
  const window = pageWithVideo();
  const lines = [];
  window.__hyflexLog = (level, message) => lines.push(`${level} ${message}`);
  window.eval(source);
  window.__hyflexMedia.pause();
  assert.ok(lines.some((line) => line.startsWith('debug media elected: video https://example.com/clip.mp4')), lines.join('\n'));
  assert.ok(lines.some((line) => line.startsWith('debug media command pause on the element')), lines.join('\n'));
});

test('the Hyflex log keeps the console of the page start when the site silences it later', () => {
  const window = pageWithVideo();
  const lines = [];
  window.console.debug = (message) => lines.push(message);
  window.eval(source);
  window.console.debug = () => {};
  window.__hyflexMedia.pause();
  assert.ok(lines.some((line) => line.startsWith('hyflex: media command pause')), lines.join('\n'));
});
