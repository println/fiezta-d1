import { test, before, after } from 'node:test';
import assert from 'node:assert/strict';
import { Sample } from './lib/sample.mjs';

let sample;

before(async () => {
  sample = await Sample.start();
});

after(() => sample.stop());

const TRACK_OF_ID = { undefined: 'Track A', B: 'Track B' };

function trackOfUrl(url) {
  const id = new URL(url).searchParams.get('v') ?? undefined;
  return TRACK_OF_ID[id];
}

function readingsWithUrl(events) {
  let url = null;
  const readings = [];
  for (const event of events) {
    const stage = event.match(/^stage \S+ \S+ (http\S+)/);
    if (stage) url = stage[1];
    const state = event.match(/^state (\S+) (\S+) \S+ title=(.*?) artist=/);
    if (state && url) readings.push({ presence: state[1], playback: state[2], title: state[3], url, urlTrack: trackOfUrl(url) });
  }
  return readings;
}

async function changeTrackAndCollect(query) {
  await sample.open(`/spa${query}`);
  await sample.evaluate(`document.getElementById('player').play()`);
  await sample.waitFor('state VIDEO PLAYING .* title=Track A');
  const from = sample.mark();
  await sample.evaluate(`changeTrack('Track B', 'B')`);
  await sample.waitFor('state VIDEO PLAYING .* title=Track B', { from });
  const readings = readingsWithUrl(sample.events(from));
  console.log(readings.map((r) => `${r.presence} ${r.playback} title=${r.title} url-track=${r.urlTrack}`).join('\n'));
  return readings;
}

function mismatched(readings) {
  return readings.filter((r) => r.title !== '' && r.title !== r.urlTrack);
}

test('no reading pairs the title of one track with the url of another, YouTube order', async () => {
  const readings = await changeTrackAndCollect('');
  assert.deepEqual(mismatched(readings), []);
});

test('a track change while playing buffers instead of pausing', async () => {
  const readings = await changeTrackAndCollect('');
  const between = readings.slice(0, readings.findIndex((r) => r.playback === 'PLAYING' && r.title === 'Track B'));
  assert.ok(between.some((r) => r.playback === 'BUFFERING' && r.title === ''), 'no BUFFERING without a title');
  assert.deepEqual(between.filter((r) => r.playback === 'PAUSED'), []);
});

test('opening a page publishes LOADING before its media', async () => {
  const from = sample.mark();
  await sample.open('/spa');
  await sample.waitFor('state NONE LOADING', { from });
  await sample.waitFor('stage LOADED', { from });
});

test('no reading pairs the title of one track with the url of another, metadata before the route', async () => {
  const readings = await changeTrackAndCollect('?order=metadata,title,empty,source,route');
  assert.deepEqual(mismatched(readings), []);
});
