import { test, beforeEach } from 'node:test';
import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import { JSDOM } from 'jsdom';

const source = readFileSync(new URL('../../app/hyflex/src/main/assets/hyflex/bootstrap.js', import.meta.url), 'utf8');

let window;
let calls;

beforeEach(() => {
  window = new JSDOM('<!doctype html><input id="field"><div id="editable" contenteditable="true"></div><video id="clip"></video>',
    { url: 'https://example.com/', runScripts: 'outside-only' }).window;
  calls = [];
  window.nativecallbacks = {
    showKeyboard: (text) => calls.push(['showKeyboard', text]),
    onFullScreenUnavailable: () => calls.push(['unavailable'])
  };
  window.eval(source);
});

const page = () => window.__hyflexPage;
const element = (id) => window.document.getElementById(id);
const settle = () => new Promise((resolve) => setTimeout(resolve, 600));

test('enterText fills the focused field and announces the change', () => {
  let changed = 0;
  element('field').addEventListener('change', () => changed++);
  element('field').focus();
  page().enterText('hello "car"');
  assert.equal(element('field').value, 'hello "car"');
  assert.equal(changed, 1);
});

test('sendEnter dispatches keydown and keyup on the focused field', () => {
  const keys = [];
  element('field').addEventListener('keydown', (event) => keys.push(`down ${event.key}`));
  element('field').addEventListener('keyup', (event) => keys.push(`up ${event.key}`));
  element('field').focus();
  page().sendEnter();
  assert.deepEqual(keys, ['down Enter', 'up Enter']);
});

test('showKeyboardIfInput asks for the keyboard only on a text field', async () => {
  element('field').value = 'typed';
  element('field').focus();
  page().showKeyboardIfInput();
  await settle();
  window.document.activeElement.blur();
  page().showKeyboardIfInput();
  await settle();
  assert.deepEqual(calls, [['showKeyboard', 'typed']]);
});

test('setAspectRatio fits the elected media', () => {
  element('clip').src = 'https://example.com/clip.mp4';
  page().setAspectRatio('cover');
  assert.equal(element('clip').style.objectFit, 'cover');
});

test('requestFullScreen reports when there is no playable video', () => {
  page().requestFullScreen();
  assert.deepEqual(calls, [['unavailable']]);
});

test('media commands answer who handled them', () => {
  assert.equal(window.__hyflexMedia.nextTrack(), 'none');
  element('clip').src = 'https://example.com/clip.mp4';
  window.HTMLMediaElement.prototype.pause = () => {};
  assert.equal(window.__hyflexMedia.pause(), 'element');
  assert.equal(window.__hyflexMedia.resumeIfInterrupted(), 'not interrupted');

  const withSession = new JSDOM('<!doctype html>', { url: 'https://example.com/', runScripts: 'outside-only' }).window;
  let played = 0;
  withSession.__hyflexMediaHandlers = { play: () => played++ };
  withSession.eval(source);
  assert.equal(withSession.__hyflexMedia.play(), 'session');
  assert.equal(played, 1);
});

test('seekTo moves the elected media even when the page has a seekto handler', () => {
  const withSession = new JSDOM('<!doctype html><video id="clip" src="https://example.com/clip.mp4"></video>',
    { url: 'https://example.com/', runScripts: 'outside-only' }).window;
  const sought = [];
  withSession.__hyflexMediaHandlers = { seekto: (details) => sought.push(details.seekTime) };
  withSession.eval(source);
  Object.defineProperty(withSession.document.getElementById('clip'), 'seekable', { value: { length: 1, start: () => 0, end: () => 600 } });
  assert.equal(withSession.__hyflexMedia.seekTo(134), 'applied');
  assert.equal(withSession.document.getElementById('clip').currentTime, 134);
  assert.deepEqual(sought, []);
});

test('seekTo falls back to the seekto handler when there is no media', () => {
  const withSession = new JSDOM('<!doctype html>', { url: 'https://example.com/', runScripts: 'outside-only' }).window;
  const sought = [];
  withSession.__hyflexMediaHandlers = { seekto: (details) => sought.push(details.seekTime) };
  withSession.eval(source);
  assert.equal(withSession.__hyflexMedia.seekTo(134), 'session');
  assert.deepEqual(sought, [134]);
});
