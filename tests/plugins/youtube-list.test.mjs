import test from 'node:test';
import assert from 'node:assert/strict';
import { startPage } from './harness.mjs';

const ROW_HEIGHT = 100;

const RESULTS = `
  <ytm-video-with-context-renderer><ytm-media-item>
    <a class="media-item-thumbnail-container" href="/watch?v=one">one</a><a href="/@band">band</a>
  </ytm-media-item></ytm-video-with-context-renderer>
  <ytm-shorts-lockup-view-model><a class="shortsLockupViewModelHostEndpoint" href="/shorts/short">short</a></ytm-shorts-lockup-view-model>
  <ytm-compact-playlist-renderer><a href="/watch?v=list&list=PL1">playlist</a></ytm-compact-playlist-renderer>
  <ytm-video-with-context-renderer><ytm-media-item>
    <a class="media-item-thumbnail-container" href="/watch?v=two">two</a>
  </ytm-media-item></ytm-video-with-context-renderer>`;

const CHANNEL = `
  <ytm-rich-item-renderer><ytm-compact-video-renderer>
    <a class="YtmCompactMediaItemImage" href="/watch?v=left">left</a>
    <a class="YtmCompactMediaItemMetadataContent" href="/watch?v=left">title</a>
  </ytm-compact-video-renderer></ytm-rich-item-renderer>
  <ytm-rich-item-renderer><ytm-compact-video-renderer>
    <a class="YtmCompactMediaItemImage" href="/watch?v=right">right</a>
  </ytm-compact-video-renderer></ytm-rich-item-renderer>`;

const HOME = `
  <ytm-rich-item-renderer><yt-lockup-view-model>
    <a class="ytLockupViewModelContentImage" href="/watch?v=first">first</a>
    <a class="ytLockupMetadataViewModelTitle" href="/watch?v=first">title</a>
  </yt-lockup-view-model></ytm-rich-item-renderer>
  <ytm-rich-item-renderer><yt-lockup-view-model>
    <a class="ytLockupViewModelContentImage" href="/watch?v=mix&list=RD1">mix</a>
  </yt-lockup-view-model></ytm-rich-item-renderer>
  <ytm-shorts-lockup-view-model><a class="shortsLockupViewModelHostEndpoint" href="/shorts/short">short</a></ytm-shorts-lockup-view-model>
  <ytm-rich-item-renderer><yt-lockup-view-model>
    <a class="ytLockupViewModelContentImage" href="/watch?v=second">second</a>
  </yt-lockup-view-model></ytm-rich-item-renderer>`;

function listPage(url, html) {
  const page = startPage({ url });
  const { window, document } = page;
  document.body.innerHTML = html;
  Object.defineProperty(window, 'innerHeight', { value: 400 });
  Array.from(document.querySelectorAll('a')).forEach((link, row) => {
    link.getBoundingClientRect = () => ({
      width: 100, height: ROW_HEIGHT, left: 0, right: 100, top: row * ROW_HEIGHT, bottom: (row + 1) * ROW_HEIGHT
    });
    link.scrollIntoView = () => {};
  });
  page.opened = [];
  Array.from(document.querySelectorAll('a')).forEach((link) => link.addEventListener('click', (event) => {
    event.preventDefault();
    page.opened.push(link.getAttribute('href'));
  }));
  page.load('youtube', 'list.events.js');
  page.press = (event) => page.fiezta.dispatch(event);
  page.selected = () => Array.from(document.querySelectorAll('.fiezta-list-selected')).map((card) => (card.matches('a') ? card : card.querySelector('a')).getAttribute('href'));
  return page;
}

test('on search results the wheel keys stop at video and short thumbnails, in page order', () => {
  const page = listPage('https://m.youtube.com/results?search_query=band', RESULTS);
  page.press('nextClick');
  assert.deepEqual(page.selected(), ['/watch?v=one'], 'the first key selects the first visible video');
  page.press('nextClick');
  assert.deepEqual(page.selected(), ['/shorts/short'], 'a short is a stop too');
  page.press('nextClick');
  assert.deepEqual(page.selected(), ['/watch?v=two'], 'playlists and the channel link are skipped');
  let scrolled = 0;
  page.window.scrollBy = (_x, y) => { scrolled += y; };
  page.press('nextClick');
  assert.deepEqual(page.selected(), ['/watch?v=two'], 'the last video stays selected');
  assert.ok(scrolled > 0, 'the page scrolls so YouTube loads more videos');
  page.press('previousClick');
  assert.deepEqual(page.selected(), ['/shorts/short']);
  page.close();
});

for (const key of ['nextLongPress', 'previousLongPress', 'play', 'pause']) {
  test(`${key} opens the selected video`, () => {
    const page = listPage('https://m.youtube.com/results?search_query=band', RESULTS);
    page.press('nextClick');
    page.press('nextClick');
    page.press('nextClick');
    page.press(key);
    assert.deepEqual(page.opened, ['/watch?v=two']);
    assert.deepEqual(page.selected(), []);
    page.close();
  });
}

test('opening with nothing selected does nothing', () => {
  const page = listPage('https://m.youtube.com/results?search_query=band', RESULTS);
  page.press('play');
  assert.deepEqual(page.opened, []);
  page.close();
});

test('the channel videos grid is walked left, right, then the next row', () => {
  const page = listPage('https://m.youtube.com/@band/videos', CHANNEL);
  page.press('nextClick');
  assert.deepEqual(page.selected(), ['/watch?v=left']);
  page.press('nextClick');
  assert.deepEqual(page.selected(), ['/watch?v=right'], 'one stop per video, the title link does not count');
  page.close();
});

test('the home feed is one queue of videos, mixes and shorts', () => {
  const page = listPage('https://m.youtube.com/', HOME);
  page.press('nextClick');
  assert.deepEqual(page.selected(), ['/watch?v=first']);
  page.press('nextClick');
  assert.deepEqual(page.selected(), ['/watch?v=mix&list=RD1']);
  page.press('nextClick');
  assert.deepEqual(page.selected(), ['/shorts/short']);
  page.press('nextClick');
  assert.deepEqual(page.selected(), ['/watch?v=second']);
  page.close();
});

test('past the last loaded video the next one YouTube loads is selected, like a single queue', async () => {
  const page = listPage('https://m.youtube.com/results?search_query=band', RESULTS);
  page.window.scrollBy = () => {
    const more = page.document.createElement('ytm-video-with-context-renderer');
    more.innerHTML = '<ytm-media-item><a class="media-item-thumbnail-container" href="/watch?v=three">three</a></ytm-media-item>';
    const link = more.querySelector('a');
    link.getBoundingClientRect = () => ({ width: 100, height: 100, left: 0, right: 100, top: 500, bottom: 600 });
    link.scrollIntoView = () => {};
    page.document.body.appendChild(more);
  };
  ['one', 'short', 'two', 'three'].forEach(() => page.press('nextClick'));
  await page.waitFor(() => page.selected()[0] === '/watch?v=three');
  page.close();
});

test('a page with no video loaded yet scrolls and selects the first one that arrives', async () => {
  const page = listPage('https://m.youtube.com/', '');
  page.window.scrollBy = () => {
    const more = page.document.createElement('ytm-rich-item-renderer');
    more.innerHTML = '<yt-lockup-view-model><a class="ytLockupViewModelContentImage" href="/watch?v=late">late</a></yt-lockup-view-model>';
    const link = more.querySelector('a');
    link.getBoundingClientRect = () => ({ width: 100, height: 100, left: 0, right: 100, top: 0, bottom: 100 });
    link.scrollIntoView = () => {};
    page.document.body.appendChild(more);
  };
  page.press('nextClick');
  await page.waitFor(() => page.selected()[0] === '/watch?v=late');
  page.close();
});

test('the selected card is painted pink with a play tag', () => {
  const page = listPage('https://m.youtube.com/results?search_query=band', RESULTS);
  page.press('nextClick');
  const css = page.document.getElementById('fiezta-list-selected').textContent;
  assert.match(css, /cover::before \{ content: "\\25B6"/);
  page.close();
});

test('a playlist page is walked video by video', () => {
  const page = listPage('https://m.youtube.com/playlist?list=PL1', `
    <yt-lockup-view-model><a class="ytLockupViewModelContentImage" href="/watch?v=a&list=PL1&index=1">a</a></yt-lockup-view-model>
    <yt-lockup-view-model><a class="ytLockupViewModelContentImage" href="/watch?v=b&list=PL1&index=2">b</a></yt-lockup-view-model>`);
  page.press('nextClick');
  assert.deepEqual(page.selected(), ['/watch?v=a&list=PL1&index=1']);
  page.press('nextClick');
  assert.deepEqual(page.selected(), ['/watch?v=b&list=PL1&index=2']);
  page.close();
});
