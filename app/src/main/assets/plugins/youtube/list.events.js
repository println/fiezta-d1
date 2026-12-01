(function() {
  var SELECTED = 'fiezta-list-selected';
  var PINK = '#FA089D';
  var PURPLE = '#6825B0';
  var LIGHT_TEXT = '#FCFCFC';
  var CARDS = 'ytm-rich-item-renderer, ytm-video-with-context-renderer, ytm-compact-radio-renderer, ytm-shorts-lockup-view-model';
  var VIDEO_LINKS =
    'ytm-video-with-context-renderer a.media-item-thumbnail-container[href*="/watch?v="],' +
    'ytm-rich-item-renderer ytm-compact-video-renderer a.YtmCompactMediaItemImage[href*="/watch?v="],' +
    'ytm-compact-radio-renderer a.media-item-thumbnail-container[href*="/watch?v="],' +
    'ytm-rich-item-renderer yt-lockup-view-model a.ytLockupViewModelContentImage[href*="/watch?v="]:not([href*="list="]),' +
    'ytm-rich-item-renderer yt-lockup-view-model a.ytLockupViewModelContentImage[href*="list=RD"],' +
    'ytm-shorts-lockup-view-model > a.shortsLockupViewModelHostEndpoint[href*="/shorts/"]';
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
    style.textContent = '.' + SELECTED + ' { position: relative; background: ' + PURPLE + ' !important; border-radius: 12px; } ' +
      '.' + SELECTED + ' * { color: ' + LIGHT_TEXT + ' !important; } ' +
      '.' + SELECTED + '::before { content: "\\25B6"; position: absolute; z-index: 20; top: 0; left: 0; ' +
      'padding: 7px 16px 7px 12px; background: ' + PINK + '; color: ' + LIGHT_TEXT + '; font: 700 16px/1 sans-serif; ' +
      'pointer-events: none; } ' +
      '.' + SELECTED + '::after { content: ""; position: absolute; z-index: 20; top: 0; left: 0; right: 0; ' +
      'height: 3px; background: ' + PINK + '; pointer-events: none; }';
    document.documentElement.appendChild(style);
  }

  function cardOf(link) {
    return link.closest(CARDS) || link;
  }

  function select(link) {
    if (selected) { cardOf(selected).classList.remove(SELECTED); }
    selected = link;
    if (!link) { return; }
    paintOnce();
    cardOf(link).classList.add(SELECTED);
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
