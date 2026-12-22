import { test, beforeEach } from 'node:test';
import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import { JSDOM } from 'jsdom';

const source = readFileSync(new URL('../../app/hyflex/src/main/assets/hyflex/media-session.js', import.meta.url), 'utf8');

let window;
let changes;

beforeEach(() => {
  window = new JSDOM('<!doctype html>', { url: 'https://example.com/page/', runScripts: 'outside-only' }).window;
  changes = 0;
  window.__hyflexOnMediaSessionChange = () => { changes++; };
  window.eval(source);
});

const run = (code) => window.eval(code);

test('installs navigator.mediaSession on the Navigator prototype', () => {
  assert.equal(run('Object.prototype.toString.call(navigator.mediaSession)'), '[object MediaSession]');
  assert.equal(run("Object.getOwnPropertyDescriptor(Navigator.prototype, 'mediaSession').get.name"), 'get mediaSession');
  assert.throws(() => run('Navigator.prototype.mediaSession'), /Illegal invocation/);
  assert.throws(() => run('new MediaSession()'), /Illegal constructor/);
});

test('running twice keeps the first session', () => {
  run('window.first = navigator.mediaSession');
  window.eval(source);
  assert.equal(run('window.first === navigator.mediaSession'), true);
});

test('MediaMetadata takes a dictionary and fills the defaults', () => {
  assert.deepEqual(JSON.parse(run('JSON.stringify((({ title, artist, album, artwork, chapterInfo }) => ({ title, artist, album, artwork, chapterInfo }))(new MediaMetadata()))')),
    { title: '', artist: '', album: '', artwork: [], chapterInfo: [] });
  assert.throws(() => run("new MediaMetadata('foobar')"), /dictionary/);
  assert.throws(() => run('MediaMetadata()'), /new/);
  assert.equal(run('MediaMetadata.length'), 0);
});

test('artwork is resolved against the page, frozen and validated', () => {
  run("window.metadata = new MediaMetadata({ artwork: [{ src: 'art.png', sizes: '96x96' }] })");
  assert.equal(run('metadata.artwork[0].src'), 'https://example.com/page/art.png');
  assert.equal(run('metadata.artwork[0].type'), '');
  assert.equal(run('Object.isFrozen(metadata.artwork)'), true);
  assert.throws(() => run('new MediaMetadata({ artwork: [{}] })'), /src/);
  assert.throws(() => run('new MediaMetadata({ artwork: 42 })'), /sequence/);
});

test('chapterInfo is read only', () => {
  run("window.metadata = new MediaMetadata({ chapterInfo: [{ title: 'One', startTime: 5 }] })");
  run("metadata.chapterInfo = []");
  assert.equal(run('metadata.chapterInfo[0].startTime'), 5);
});

test('metadata accepts only MediaMetadata or null and reports the change', () => {
  run("navigator.mediaSession.metadata = new MediaMetadata({ title: 'Song' })");
  assert.equal(run('navigator.mediaSession.metadata.title'), 'Song');
  assert.throws(() => run("navigator.mediaSession.metadata = { title: 'fake' }"), /MediaMetadata/);
  run('navigator.mediaSession.metadata = null');
  assert.equal(run('navigator.mediaSession.metadata'), null);
  assert.equal(changes, 2);
});

test('playbackState starts at none and ignores invalid values', () => {
  assert.equal(run('navigator.mediaSession.playbackState'), 'none');
  run("navigator.mediaSession.playbackState = 'playing'");
  run("navigator.mediaSession.playbackState = 'invalid'");
  assert.equal(run('navigator.mediaSession.playbackState'), 'playing');
});

test('setActionHandler stores the handler for Hyflex and rejects unknown actions', () => {
  run("navigator.mediaSession.setActionHandler('nexttrack', () => 'next')");
  assert.equal(run('window.__hyflexMediaHandlers.nexttrack()'), 'next');
  run("navigator.mediaSession.setActionHandler('nexttrack', null)");
  assert.equal(run("'nexttrack' in window.__hyflexMediaHandlers"), false);
  assert.throws(() => run("navigator.mediaSession.setActionHandler('invalid', null)"), /MediaSessionAction/);
  assert.throws(() => run("navigator.mediaSession.setActionHandler('play', 42)"), /function/);
  assert.throws(() => run("navigator.mediaSession.setActionHandler('play')"), /2 argument/);
  assert.equal(run("Object.keys(window).includes('__hyflexMediaHandlers')"), false);
});

test('setPositionState validates like Chrome', () => {
  run('navigator.mediaSession.setPositionState()');
  run('navigator.mediaSession.setPositionState({ duration: 60, position: 10, playbackRate: -2 })');
  for (const state of ['{ duration: -1 }', '{ duration: 10, position: -1 }', '{ duration: 10, position: 20 }',
    '{ duration: 10, playbackRate: 0 }', '{ position: 1 }']) {
    assert.throws(() => run(`navigator.mediaSession.setPositionState(${state})`), { name: 'TypeError' }, state);
  }
});

test('microphone and camera need their argument', () => {
  run('navigator.mediaSession.setMicrophoneActive(true)');
  run('navigator.mediaSession.setCameraActive(false)');
  assert.throws(() => run('navigator.mediaSession.setCameraActive()'), /1 argument/);
});
