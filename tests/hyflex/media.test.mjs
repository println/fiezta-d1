import { test, before, after } from 'node:test';
import assert from 'node:assert/strict';
import { Sample } from './lib/sample.mjs';

let sample;

before(async () => {
  sample = await Sample.start();
});

after(() => sample.stop());

const player = `document.getElementById('player')`;

async function openMedia(path) {
  sample.closePage();
  await sample.open(path);
  await sample.evaluate(`new Promise((resolve) => {
    const media = ${player};
    if (media.readyState >= 1) resolve(true); else media.addEventListener('loadedmetadata', () => resolve(true));
  })`);
}

async function position() {
  return sample.evaluate(`${player}.currentTime`);
}

test('observeMedia reports the media of the page', async () => {
  await openMedia('/media');
  const from = await sample.command('observe');
  await sample.waitFor('media discovered', { from, timeout: 10_000 });
});

test('play and pause drive the element when the page has no media session', async () => {
  await openMedia('/media');
  let from = await sample.command('play');
  await sample.waitFor('media PLAYING', { from });
  assert.equal(await sample.evaluate(`${player}.paused`), false);
  from = await sample.command('pause');
  await sample.waitFor('media PAUSE', { from });
  assert.equal(await sample.evaluate(`${player}.paused`), true);
});

test('seekTo and seekBy move the position', async () => {
  await openMedia('/media');
  let from = await sample.command('seekTo', '20');
  await sample.waitFor('media SEEKED 20', { from });
  assert.equal(Math.round(await position()), 20);
  from = await sample.command('seekBy', '5');
  await sample.waitFor('media SEEKED 25', { from });
  from = await sample.command('seekBy', '-30');
  await sample.waitFor('media SEEKED 0', { from });
});

test('seekTo never goes below zero', async () => {
  await openMedia('/media');
  const from = await sample.command('seekTo', '-10');
  await sample.waitFor('media SEEKED 0', { from });
});

test('the page media session handlers win over the element', async () => {
  await openMedia('/media?session');
  await sample.evaluate(`new Promise((resolve) => {
    if (document.readyState === 'complete') resolve(true); else addEventListener('load', () => resolve(true));
  })`);
  let from = await sample.command('play');
  await sample.waitFor('media PLAYING', { from });
  from = await sample.command('seekTo', '10');
  await sample.waitFor('media SEEKED 10', { from });
  from = await sample.command('pause');
  await sample.waitFor('media PAUSE', { from });
  assert.deepEqual(await sample.evaluate('window.sessionCalls'), ['play', 'seekto', 'pause']);
});

test('playing to the end reports ended', async () => {
  await openMedia('/media');
  await sample.command('seekTo', '57');
  const from = await sample.command('play');
  await sample.waitFor('media ENDED', { from, timeout: 15_000 });
});

test('a new document resets the media of the previous one', async () => {
  await openMedia('/media');
  await sample.command('play');
  const from = await sample.command('open', '/lab');
  await sample.waitFor('stage IDLE', { from });
  assert.ok(!sample.events(from).some((event) => event === 'media PLAYING'), 'nothing plays on the new page');
});

test('the media of a page is announced without asking for it', async () => {
  const from = sample.mark();
  await openMedia('/media');
  await sample.waitFor('state AUDIO (PAUSED|LOADING) ', { from });
});

test('the media state says when it starts, pauses and ends', async () => {
  await openMedia('/media');
  let from = await sample.command('play');
  await sample.waitFor('state AUDIO PLAYING ', { from });
  from = await sample.command('pause');
  await sample.waitFor('state AUDIO PAUSED ', { from });
  await sample.command('seekTo', '58');
  from = await sample.command('play');
  await sample.waitFor('state AUDIO ENDED ', { from, timeout: 15_000 });
});

test('the page media session gives the title, the artist and the artwork', async () => {
  const from = sample.mark();
  await openMedia('/media?session');
  await sample.waitFor('state AUDIO \\w+ \\S+ title=Lab tone artist=Hyflex lab art=http://127\\.0\\.0\\.1:\\d+/art\\.png actions=\\S*nexttrack', { from });
});

test('next, previous and the relative seeks go to the page media session handlers', async () => {
  const from = sample.mark();
  await openMedia('/media?session');
  await sample.waitFor('state AUDIO \\w+ \\S+ title=Lab tone', { from });
  for (const [command, argument] of [['next'], ['previous'], ['seekBy', '10'], ['seekBy', '-10']]) {
    await sample.command(command, argument);
  }
  await new Promise((resolve) => setTimeout(resolve, 500));
  assert.deepEqual(await sample.evaluate('window.sessionCalls'), ['nexttrack', 'previoustrack', 'seekforward', 'seekbackward']);
});

test('a page without media session falls back to the page title, host and icon', async () => {
  const from = sample.mark();
  await openMedia('/media');
  await sample.waitFor(`state AUDIO \\w+ \\S+ title=Hyflex media lab artist=127\\.0\\.0\\.1:\\d+ art=http://127\\.0\\.0\\.1:\\d+/icon\\.png actions=play,pause,stop,seekto,seekbackward,seekforward$`, { from });
});

test('a video with picture is a video', async () => {
  const from = sample.mark();
  await openMedia('/media?src=/clip.mp4');
  await sample.waitFor('state VIDEO (PAUSED|PLAYING) \\S+/10 ', { from });
});

test('media whose source has not answered yet is loading', async () => {
  sample.closePage();
  const from = await sample.command('open', '/media?src=/hang/media');
  await sample.waitFor('state VIDEO LOADING ', { from });
});

test('stop pauses and goes back to the start', async () => {
  await openMedia('/media');
  await sample.command('seekTo', '20');
  await sample.command('play');
  const from = await sample.command('mediaStop');
  await sample.waitFor('state AUDIO PAUSED 0\\.0/', { from });
});

test('leaving a page with media announces that there is no media', async () => {
  await openMedia('/media');
  const from = await sample.command('open', '/lab');
  await sample.waitFor('state NONE IDLE', { from });
});

test('a media session registered while the page is still parsing is seen', async () => {
  const from = sample.mark();
  sample.closePage();
  await sample.command('open', '/media?session');
  await sample.waitFor('state AUDIO \\w+ \\S+ title=Lab tone artist=Hyflex lab', { from });
  assert.deepEqual(await sample.evaluate('window.sessionCalls'), []);
});

test('the playback verdict follows what the media really does', async () => {
  await openMedia('/media');
  let from = await sample.command('play');
  await sample.waitFor('verdict PLAYING', { from });
  from = await sample.command('pause');
  await sample.waitFor('verdict PAUSED_BY_PAGE', { from, timeout: 10_000 });
});
