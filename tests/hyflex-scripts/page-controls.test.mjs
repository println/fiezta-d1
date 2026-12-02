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
