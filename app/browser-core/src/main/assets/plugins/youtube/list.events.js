(function() {
  var SELECTED = 'fiezta-list-selected';
  var SELECTED_COVER = 'fiezta-list-selected-cover';
  var PINK = 'var(--fiezta-primary)';
  var PURPLE = 'var(--fiezta-purple)';
  var FIEZTA_GRADIENT = 'var(--fiezta-gradient)';
  var LIGHT_TEXT = 'var(--fiezta-text)';
  var CARDS = 'ytm-rich-item-renderer, ytm-video-with-context-renderer, ytm-compact-radio-renderer, ytm-shorts-lockup-view-model';
  var VIDEO_LINKS =
    'ytm-video-with-context-renderer a.media-item-thumbnail-container[href*="/watch?v="],' +
    'ytm-rich-item-renderer ytm-compact-video-renderer a.YtmCompactMediaItemImage[href*="/watch?v="],' +
    'ytm-compact-radio-renderer a.media-item-thumbnail-container[href*="/watch?v="],' +
    'ytm-rich-item-renderer yt-lockup-view-model a.ytLockupViewModelContentImage[href*="/watch?v="]:not([href*="list="]),' +
    'ytm-rich-item-renderer yt-lockup-view-model a.ytLockupViewModelContentImage[href*="list=RD"],' +
    'ytm-shorts-lockup-view-model > a.shortsLockupViewModelHostEndpoint[href*="/shorts/"],' +
    'yt-lockup-view-model a.ytLockupViewModelContentImage[href*="&index="]';
  var LOAD_POLL_MS = 200;
  var LOAD_WAIT_MS = 5000;
  var selected = null;

  function videos() {
    return Array.prototype.slice.call(document.querySelectorAll(VIDEO_LINKS)).filter(function(link) {
      var box = link.getBoundingClientRect();
      return box.width > 0 && box.height > 0;
    });
  }

  function firstVisible(list) {
    for (var i = 0; i < list.length; i++) {
      var box = list[i].getBoundingClientRect();
      if (box.bottom > 0 && box.top < window.innerHeight) { return list[i]; }
    }
    return list[0] || null;
  }

  function paintOnce() {
    if (document.getElementById(SELECTED)) { return; }
    var style = document.createElement('style');
    style.id = SELECTED;
    style.textContent = '.' + SELECTED + ' { position: relative; background: ' + PURPLE + ' !important; } ' +
      '.' + SELECTED + ' * { color: ' + LIGHT_TEXT + ' !important; } ' +
      '.' + SELECTED_COVER + ' { position: relative; } ' +
      '.' + SELECTED_COVER + ', .' + SELECTED_COVER + ' * { border-radius: 0 !important; } ' +
      '.' + SELECTED + ' .media-item-details, .' + SELECTED + ' yt-lockup-metadata-view-model, ' +
      '.' + SELECTED + ' .YtmCompactMediaItemMetadata { padding-top: 8px !important; } ' +
      '.' + SELECTED_COVER + '::before { content: "\\25B6"; position: absolute; z-index: 1; ' +
      'top: 50%; left: 50%; width: 64px; height: 64px; margin: -32px 0 0 -32px; border-radius: 50%; ' +
      'display: flex; align-items: center; justify-content: center; padding-left: 5px; box-sizing: border-box; ' +
      'background: ' + PINK + '; color: ' + LIGHT_TEXT + '; font: 28px/1 sans-serif; pointer-events: none; } ' +
      '.' + SELECTED_COVER + ' img { border-bottom: 3px solid; border-image: ' + FIEZTA_GRADIENT + ' 1; box-sizing: border-box; } ' +
      'ytm-shorts-lockup-view-model > .' + SELECTED_COVER + '::after { content: ""; position: absolute; z-index: 2; ' +
      'bottom: 0; left: 0; right: 0; height: 3px; background: ' + FIEZTA_GRADIENT + '; pointer-events: none; }';
    document.documentElement.appendChild(style);
  }

  function cardOf(link) {
    return link.closest(CARDS) || link.closest('yt-lockup-view-model') || link;
  }

  function select(link) {
    if (selected) {
      cardOf(selected).classList.remove(SELECTED);
      selected.classList.remove(SELECTED_COVER);
    }
    selected = link;
    if (!link) { return; }
    paintOnce();
    cardOf(link).classList.add(SELECTED);
    link.classList.add(SELECTED_COVER);
    link.scrollIntoView({ block: 'center', inline: 'center' });
  }

  function move(step) {
    var list = videos();
    var index = list.indexOf(selected);
    if (!list.length) { loadMoreThenSelect(0); return; }
    if (index < 0) { select(firstVisible(list)); return; }
    if (index + step >= list.length) { loadMoreThenSelect(list.length); return; }
    select(list[Math.max(0, index + step)]);
  }

  function loadMoreThenSelect(loaded) {
    window.scrollBy(0, window.innerHeight);
    var waited = 0;
    var poll = function() {
      var list = videos();
      if (list.length > loaded) { select(list[loaded]); return; }
      waited += LOAD_POLL_MS;
      if (waited < LOAD_WAIT_MS) { window.setTimeout(poll, LOAD_POLL_MS); }
    };
    window.setTimeout(poll, LOAD_POLL_MS);
  }

  function open() {
    var link = selected && document.contains(selected) ? selected : null;
    select(null);
    if (link) { link.click(); }
  }

  fiezta.setAvailable({ next: true, previous: true });
  fiezta.on('nextClick', function() { move(1); });
  fiezta.on('previousClick', function() { move(-1); });
  fiezta.on('nextLongPress', open);
  fiezta.on('previousLongPress', open);
  fiezta.on('play', open);
  fiezta.on('pause', open);
})();
