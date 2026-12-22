import { test, before, after, beforeEach } from 'node:test';
import assert from 'node:assert/strict';
import { Sample, escape } from './lib/sample.mjs';

let sample;
let lab;

before(async () => {
  sample = await Sample.start();
  lab = escape(`${sample.origin}/lab`);
});

after(() => sample.stop());

beforeEach(async () => {
  await sample.open('/lab');
});

function documentIdOf(line) {
  return line.match(/stage COMMITTED (\w+)/)[1];
}

async function sameDocument(expression, url, options) {
  const from = sample.mark();
  await sample.evaluate(expression, options);
  await sample.waitFor(`stage ROUTE_CHANGED \\w+ ${url}$`, { from });
  await sample.waitFor(`url SAME_DOCUMENT ${url}$`, { from });
  assert.ok(!sample.events(from).some((event) => event.startsWith('started')), 'no new navigation starts');
  return from;
}

test('a new document goes through every stage of the lifecycle', async () => {
  const from = await sample.command('open', '/lab/fresh');
  for (const message of ['started #\\d+ APP COMMITTED', 'stage COMMITTED', 'url NEW_DOCUMENT', 'finished error=false',
    'stage DOM_READY', 'stage LOADED', 'stage IDLE', 'loading false']) {
    await sample.waitFor(message, { from });
  }
});

test('the document is ready before it counts as loaded', async () => {
  const from = await sample.command('open', '/lab/order');
  await sample.waitFor('stage IDLE', { from });
  const committed = await sample.waitFor(`stage COMMITTED \\w+ ${lab}/order$`, { from });
  const stages = sample.events(from)
    .map((event) => event.split(' '))
    .filter(([kind, , documentId]) => kind === 'stage' && documentId === documentIdOf(committed))
    .map(([, stage]) => stage);
  assert.deepEqual(stages, ['COMMITTED', 'DOM_READY', 'LOADED', 'IDLE']);
});

test('history.pushState changes the URL without a new document', async () => {
  await sameDocument(`history.pushState({}, '', '/lab/pushed')`, `${lab}/pushed`);
});

test('history.replaceState changes the URL without a new document', async () => {
  await sameDocument(`history.replaceState({}, '', '/lab/replaced')`, `${lab}/replaced`);
});

test('a hash change is the same document', async () => {
  await sameDocument(`location.hash = 'top'`, `${lab}#top`);
});

test('a Navigation API intercept is the same document', async () => {
  await sameDocument(`navigation.navigate('/lab/navapi-1'), true`, `${lab}/navapi-1`);
});

test('history.back() from the page is the same document', async () => {
  await sameDocument(`history.pushState({}, '', '/lab/one')`, `${lab}/one`);
  await sameDocument(`history.back()`, lab);
});

test('back and forward asked by the app are history traversals', async () => {
  await sameDocument(`history.pushState({}, '', '/lab/a')`, `${lab}/a`, { userGesture: true });
  await sameDocument(`history.pushState({}, '', '/lab/b')`, `${lab}/b`, { userGesture: true });
  let from = await sample.command('back');
  await sample.waitFor(`url HISTORY ${lab}/a$`, { from });
  from = await sample.command('forward');
  await sample.waitFor(`url HISTORY ${lab}/b$`, { from });
});

test('back from the app skips the entry a page pushed over without a gesture', async () => {
  await sample.open('/lab/quiet');
  await sameDocument(`history.pushState({}, '', '/lab/silent')`, `${lab}/silent`);
  sample.closePage();
  const from = await sample.command('back');
  await sample.waitFor(`url HISTORY ${lab}$`, { from });
});

test('a link to another page is a new document started by the page', async () => {
  const from = sample.mark();
  const first = sample.events(0).filter((event) => event.startsWith('stage COMMITTED')).at(-1);
  await sample.evaluate(`location.href = '/lab/other', true`);
  sample.closePage();
  await sample.waitFor(`started #\\d+ PAGE COMMITTED error=false ${lab}/other$`, { from });
  await sample.waitFor(`url NEW_DOCUMENT ${lab}/other$`, { from });
  const committed = await sample.waitFor('stage COMMITTED', { from });
  assert.notEqual(documentIdOf(committed), documentIdOf(first));
});

test('reload always loads a new document, every time', async () => {
  for (let attempt = 1; attempt <= 3; attempt++) {
    const from = await sample.command('reload');
    await sample.waitFor(`url RELOAD ${lab}$`, { from });
    await sample.waitFor(`stage COMMITTED \\w+ ${lab}$`, { from });
    await sample.waitFor('loading false', { from });
  }
});

test('reload after a same-document change reloads the current URL', async () => {
  await sameDocument(`history.pushState({}, '', '/lab/deep')`, `${lab}/deep`);
  sample.closePage();
  const from = await sample.command('reload');
  await sample.waitFor(`stage COMMITTED \\w+ ${lab}/deep$`, { from });
  await sample.waitFor('loading false', { from });
});

test('a host that does not exist fails as DNS, shows the error page and stops loading', async () => {
  sample.closePage();
  const from = await sample.command('navigate', 'http://nonexistent.invalid/');
  await sample.waitFor('failed #\\d+ dns http://nonexistent.invalid/', { from });
  await sample.waitFor('url NEW_DOCUMENT http://nonexistent.invalid/', { from });
  await sample.waitFor('finished error=true', { from });
  await sample.waitFor('loading false', { from });
});

test('back from the error page returns to the last good page', async () => {
  sample.closePage();
  let from = await sample.command('navigate', 'http://nonexistent.invalid/');
  await sample.waitFor('finished error=true', { from });
  from = await sample.command('back');
  await sample.waitFor(`url HISTORY ${lab}$`, { from });
  await sample.waitFor('loading false', { from });
});

test('an HTTP error status is reported as a failure', async () => {
  sample.closePage();
  const from = await sample.command('open', '/status/503');
  const failed = await sample.waitFor('failed #\\d+ http', { from });
  const transaction = failed.match(/#(\d+)/)[1];
  await sample.waitFor(`started #${transaction} APP COMMITTED`, { from });
  await sample.waitFor('finished error=false', { from });
  const otherTransactions = sample.events(from).filter((event) => event.startsWith('started') && !event.startsWith(`started #${transaction} `));
  assert.deepEqual(otherTransactions, [], 'the server page commits in the failed navigation');
});

test('the browser error page of Chromium gets no document stages', async () => {
  sample.closePage();
  const from = await sample.command('open', '/status/503');
  await sample.waitFor('finished error=false', { from });
  await new Promise((resolve) => setTimeout(resolve, 1_500));
  assert.deepEqual(sample.events(from).filter((event) => event.includes('chrome-error')), []);
});
