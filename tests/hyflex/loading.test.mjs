import { test, before, after, beforeEach } from 'node:test';
import assert from 'node:assert/strict';
import { Sample, escape } from './lib/sample.mjs';

let sample;

before(async () => {
  sample = await Sample.start();
});

after(() => sample.stop());

beforeEach(async () => {
  sample.closePage();
  await sample.open('/lab');
});

test('a slow page shows loading and then stops loading', async () => {
  const from = await sample.command('open', '/slow/page');
  await sample.waitFor('loading true', { from });
  await sample.waitFor(`url NEW_DOCUMENT ${escape(sample.origin)}/slow/page$`, { from, timeout: 20_000 });
  await sample.waitFor('loading false', { from, timeout: 20_000 });
});

test('reload while a slow page loads still ends loaded', async () => {
  const from = await sample.command('open', '/slow/reloaded');
  await sample.waitFor('loading true', { from });
  await sample.command('reload');
  await sample.waitFor(`url \\w+ ${escape(sample.origin)}/slow/reloaded$`, { from, timeout: 20_000 });
  await sample.waitFor('loading false', { from, timeout: 20_000 });
});

test('stop loading ends a page that never answers', async () => {
  const from = await sample.command('open', '/hang/stop');
  await sample.waitFor('loading true', { from });
  await sample.command('stop');
  await sample.waitFor('loading false', { from, timeout: 5_000 });
});

test('opening another page replaces a page that never answers', async () => {
  const from = await sample.command('open', '/hang/replaced');
  await sample.waitFor('loading true', { from });
  await sample.command('open', '/lab/after-hang');
  await sample.waitFor(`url NEW_DOCUMENT ${escape(sample.origin)}/lab/after-hang$`, { from });
  await sample.waitFor('loading false', { from });
});

test('a page that never answers gives up on its own instead of loading forever', async () => {
  const from = await sample.command('open', '/hang/forever');
  await sample.waitFor('loading true', { from });
  await sample.waitFor('failed #\\d+ timeout', { from, timeout: 60_000 });
  await sample.waitFor('loading false', { from });
});

test('loading never stays on after the page finished', async () => {
  const from = await sample.command('open', '/lab/settled');
  await sample.waitFor('stage IDLE', { from });
  await new Promise((resolve) => setTimeout(resolve, 2_000));
  const loadingEvents = sample.events(from).filter((event) => event.startsWith('loading'));
  assert.equal(loadingEvents.at(-1), 'loading false');
});
