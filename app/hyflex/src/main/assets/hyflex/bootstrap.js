(function() {
  var documentId = '__DOCUMENT_ID__';
  if (location.protocol === 'chrome-error:') { return; }
  if (window.__hyflexBoot) {
    if (documentId) { window.__hyflexBoot.adopt(documentId); }
    return;
  }
  if (!documentId && window.top !== window) { return; }

  var nativeConsole = {};
  ['debug', 'info', 'warn', 'error'].forEach(function(level) { nativeConsole[level] = console[level].bind(console); });
  if (!window.__hyflexLog) {
    window.__hyflexLog = function(level, message) { (nativeConsole[level] || nativeConsole.debug)('hyflex: ' + message); };
  }

  function log(level, message) {
    try { window.__hyflexLog(level, message); } catch (e) {}
  }

  var IDLE_QUIET_MILLIS = 400;
  var IDLE_MAX_WAIT_MILLIS = 8000;
  var bridge = window.hyflexdoc;
  var reported = {};
  var pending = [];
  var once = {};

  function report(stage) {
    if (!bridge || (stage !== 'route' && reported[stage])) { return; }
    if (!documentId) {
      if (stage !== 'route' && pending.indexOf(stage) < 0) { pending.push(stage); }
      return;
    }
    reported[stage] = true;
    try { bridge.onStage(documentId, stage, location.href); } catch (e) {}
    if (stage === 'route') { onTrackChange('route'); }
  }

  function trackReadyState() {
    var state = document.readyState;
    if (state === 'interactive' || state === 'complete') { report('domReady'); startIdleWatch(); }
    if (state === 'complete') { report('loaded'); publishMediaState(); }
  }

  var idleTimer = null;
  var idleWatching = false;
  function startIdleWatch() {
    if (idleWatching) { return; }
    idleWatching = true;
    var observer = new MutationObserver(scheduleIdle);
    observer.observe(document.documentElement, { childList: true, subtree: true });
    var hardStop = setTimeout(function() { finishIdle(observer); }, IDLE_MAX_WAIT_MILLIS);
    function finishIdle(activeObserver) {
      clearTimeout(idleTimer);
      clearTimeout(hardStop);
      activeObserver.disconnect();
      report('idle');
    }
    function scheduleIdle() {
      clearTimeout(idleTimer);
      idleTimer = setTimeout(function() { finishIdle(observer); }, IDLE_QUIET_MILLIS);
    }
    scheduleIdle();
  }

  function hookRoutes() {
    if (window.navigation && typeof window.navigation.addEventListener === 'function') {
      window.navigation.addEventListener('currententrychange', function() { report('route'); });
      return;
    }
    ['pushState', 'replaceState'].forEach(function(name) {
      var original = history[name];
      history[name] = function() {
        var result = original.apply(this, arguments);
        report('route');
        return result;
      };
    });
    window.addEventListener('popstate', function() { report('route'); });
    window.addEventListener('hashchange', function() { report('route'); });
  }

  var DEFAULT_WAIT_MILLIS = 10000;

  function waitUntil(condition, timeoutMillis) {
    return new Promise(function(resolve) {
      var initial = condition();
      if (initial) { resolve(initial); return; }
      var observer = new MutationObserver(function() {
        var value = condition();
        if (value) { finish(value); }
      });
      var timer = setTimeout(function() { finish(null); }, timeoutMillis || DEFAULT_WAIT_MILLIS);
      function finish(value) {
        observer.disconnect();
        clearTimeout(timer);
        resolve(value);
      }
      observer.observe(document.documentElement, { childList: true, subtree: true });
    });
  }

  function waitFor(selector, timeoutMillis) {
    return waitUntil(function() { return document.querySelector(selector); }, timeoutMillis);
  }

  window.__hyflex = {
    get documentId() { return documentId; },
    waitFor: waitFor,
    waitUntil: waitUntil,
    once: function(key, fn) {
      if (once[key]) { return false; }
      once[key] = true;
      fn();
      return true;
    }
  };

  var mediaActionHandlers = window.__hyflexMediaHandlers || {};
  window.__hyflexOnMediaSessionChange = function() { publishMediaState(); };

  if (!window.__hyflexMediaHandlers && navigator.mediaSession && navigator.mediaSession.setActionHandler) {
    var originalSetActionHandler = navigator.mediaSession.setActionHandler.bind(navigator.mediaSession);
    navigator.mediaSession.setActionHandler = function(action, handler) {
      if (handler) { mediaActionHandlers[action] = handler; } else { delete mediaActionHandlers[action]; }
      publishMediaState();
      return originalSetActionHandler(action, handler);
    };
  }

  function area(media) { var rect = media.getBoundingClientRect(); return rect.width * rect.height; }

  function largest(list) { return list.reduce(function(best, media) { return (!best || area(media) > area(best)) ? media : best; }, null); }

  function electMedia() {
    var current = window.__hyflexActiveMedia;
    if (current && document.contains(current) && !current.ended) { return current; }
    var all = Array.prototype.slice.call(document.querySelectorAll('video, audio'));
    function audible(media) { return !media.paused && !media.muted && media.volume > 0; }
    var elected = largest(all.filter(audible)) ||
      largest(all.filter(function(media) { return media.readyState > 0; })) ||
      largest(all.filter(function(media) { return media.currentSrc || media.src; }));
    if (elected) {
      log('debug', 'media elected: ' + elected.tagName.toLowerCase() + ' ' + (elected.currentSrc || elected.src || 'no source').slice(0, 80) +
        ' at ' + elected.currentTime + 's of ' + elected.duration + 's, paused=' + elected.paused + ', candidates=' + all.length);
    }
    window.__hyflexActiveMedia = elected;
    return elected;
  }

  function command(action, details, onElement) {
    var handler = mediaActionHandlers[action];
    if (handler) {
      log('debug', 'media command ' + action + ' handled by the page session');
      handler(details);
      return 'session';
    }
    var media = onElement && electMedia();
    if (!media) {
      log('debug', 'media command ' + action + ' found no handler and no media');
      return 'none';
    }
    log('debug', 'media command ' + action + ' on the element at ' + media.currentTime + 's');
    onElement(media);
    return 'element';
  }

  window.__hyflexMedia = {
    element: electMedia,
    play: function() { return command('play', undefined, function(media) { media.play(); }); },
    pause: function() { endTransition('pause'); previousTrack = null; return command('pause', undefined, function(media) { media.pause(); }); },
    seekTo: function(seconds) {
      var media = electMedia();
      if (!media) { return command('seekto', { action: 'seekto', seekTime: seconds }); }
      var ranges = media.seekable;
      if (!ranges || ranges.length === 0) { return 'pending'; }
      var end = ranges.end(ranges.length - 1);
      if (seconds > end) {
        media.currentTime = end;
        return 'partial';
      }
      media.currentTime = seconds;
      return 'applied';
    },
    seekBy: function(seconds) {
      var action = seconds < 0 ? 'seekbackward' : 'seekforward';
      if (mediaActionHandlers[action]) { return command(action, { action: action, seekOffset: Math.abs(seconds) }); }
      var media = electMedia();
      return window.__hyflexMedia.seekTo(Math.max(0, (media ? media.currentTime : 0) + seconds));
    },
    stop: function() { endTransition('stop'); previousTrack = null; return command('stop', undefined, function(media) { media.pause(); media.currentTime = 0; }); },
    nextTrack: function() { return command('nexttrack'); },
    previousTrack: function() { return command('previoustrack'); },
    markInterrupted: function() {
      window.__hyflexInterrupted = true;
      return window.__hyflexMedia.pause();
    },
    resumeIfInterrupted: function() {
      if (!window.__hyflexInterrupted) { return 'not interrupted'; }
      window.__hyflexInterrupted = false;
      return window.__hyflexMedia.play();
    },
    observe: function() {
      window.__hyflex.waitUntil(electMedia, 30000).then(function(media) {
        if (media && window.nativecallbacks) { window.nativecallbacks.onVideoDiscovered(); }
      });
      return 'observing';
    }
  };

  var MEDIA_EVENTS = ['emptied', 'loadstart', 'loadedmetadata', 'seeked', 'waiting', 'playing', 'pause', 'ended', 'timeupdate', 'canplay'];
  var TIME_UPDATE_INTERVAL_MILLIS = 2000;
  var TRACK_START_INTERVAL_MILLIS = 500;
  var TRACK_START_SECONDS = 5;
  var lastTimeUpdate = 0;

  function timeUpdateDue() {
    var now = Date.now();
    if (now - lastTimeUpdate < TIME_UPDATE_INTERVAL_MILLIS) { return false; }
    lastTimeUpdate = now;
    return true;
  }

  function reportMedia(event) {
    var media = event.target;
    if (!documentId || !bridge || !media || !bridge.onMediaEvent || !/^(VIDEO|AUDIO)$/.test(media.tagName)) { return; }
    if (event.type === 'emptied') { onTrackChange('emptied'); }
    if (event.type === 'playing') { endTransition('playing'); }
    if (event.type === 'timeupdate') { keepTrackIfItPlayedOn(media); }
    if (event.type !== 'timeupdate' || timeUpdateDue()) {
      try { bridge.onMediaEvent(documentId, event.type, media.currentTime || 0); } catch (e) {}
    }
    publishMediaState(event.type === 'seeked');
  }

  var ELEMENT_ACTIONS = ['play', 'pause', 'stop', 'seekto', 'seekbackward', 'seekforward'];
  var lastMediaKey = null;
  var lastPlayback = 'idle';
  var transition = false;
  var previousTrack = null;
  var SAME_TRACK_PLAYED_SECONDS = 1;

  function onTrackChange(cause) {
    if (cause === 'route') {
      var media = window.__hyflexActiveMedia;
      previousTrack = {
        metadata: navigator.mediaSession && navigator.mediaSession.metadata,
        title: document.title,
        media: media,
        position: media ? media.currentTime : 0
      };
      log('debug', 'route changed to ' + location.href + ': the previous track metadata is no longer used');
    } else {
      if (previousTrack) { previousTrack.media = null; }
      if (transition || (lastPlayback !== 'playing' && lastPlayback !== 'buffering')) {
        publishMediaState();
        return;
      }
      transition = true;
      log('debug', 'media emptied while ' + lastPlayback + ': buffering until it plays');
    }
    publishMediaState();
  }

  function keepTrackIfItPlayedOn(media) {
    if (!previousTrack || previousTrack.media !== media || media.paused) { return; }
    if (media.currentTime - previousTrack.position < SAME_TRACK_PLAYED_SECONDS) { return; }
    previousTrack = null;
    log('debug', 'the same media played on after the route change: its metadata is current');
  }

  function endTransition(cause) {
    if (!transition) { return; }
    transition = false;
    log('debug', 'track change ended by ' + cause);
  }

  function freshMetadata() {
    var metadata = navigator.mediaSession && navigator.mediaSession.metadata;
    if (previousTrack && metadata === previousTrack.metadata) { return {}; }
    return metadata || {};
  }

  function freshDocumentTitle() {
    return previousTrack && document.title === previousTrack.title ? '' : document.title;
  }
  var lastPositionReport = 0;
  var promisedSampleMillis = 0;

  function presenceOf(media) {
    if (!media) { return 'none'; }
    if (media.tagName === 'VIDEO' && (media.videoWidth > 0 || media.readyState === 0)) { return 'video'; }
    return 'audio';
  }

  function playbackOf(media) {
    if (!media) { return 'idle'; }
    if (media.ended) { return 'ended'; }
    if (!media.paused) { return media.readyState < 3 ? 'buffering' : 'playing'; }
    return media.readyState === 0 && media.networkState === 2 ? 'loading' : 'paused';
  }

  function absoluteUrl(address) {
    try { return new URL(address, location.href).href; } catch (e) { return ''; }
  }

  function pageIcon() {
    var icon = document.querySelector('link[rel~="icon"]');
    return icon ? icon.href : '';
  }

  function mediaSnapshot() {
    var media = electMedia();
    var playback = playbackOf(media);
    var stale = !!previousTrack;
    var metadata = freshMetadata();
    var artwork = metadata.artwork && metadata.artwork.length ? absoluteUrl(metadata.artwork[metadata.artwork.length - 1].src) : '';
    var actions = media ? ELEMENT_ACTIONS.slice() : [];
    Object.keys(mediaActionHandlers).forEach(function(action) { if (actions.indexOf(action) < 0) { actions.push(action); } });
    return {
      presence: presenceOf(media),
      playback: transition ? 'buffering' : playback,
      position: media ? media.currentTime || 0 : 0,
      duration: !transition && media && media.duration > 0 ? media.duration : -1,
      title: metadata.title || freshDocumentTitle() || '',
      artist: metadata.artist || (stale ? '' : location.host),
      album: metadata.album || '',
      artwork: artwork || (stale ? '' : pageIcon()),
      actions: actions.join(',')
    };
  }

  function publishMediaState(positionChanged) {
    if (!documentId || !bridge || !bridge.onMediaState) { return; }
    var state = mediaSnapshot();
    var key = [state.presence, state.playback, state.duration, state.title, state.artist, state.album, state.artwork, state.actions].join('|');
    var now = Date.now();
    var playing = state.playback === 'playing';
    var positionDue = playing && now - lastPositionReport >= promisedSampleMillis;
    if (key === lastMediaKey && !positionDue && !positionChanged) { return; }
    var nextSampleMillis = !playing ? 0 :
      state.position + TRACK_START_INTERVAL_MILLIS / 1000 < TRACK_START_SECONDS ? TRACK_START_INTERVAL_MILLIS : TIME_UPDATE_INTERVAL_MILLIS;
    lastMediaKey = key;
    lastPlayback = state.playback;
    lastPositionReport = now;
    promisedSampleMillis = nextSampleMillis;
    try {
      bridge.onMediaState(documentId, state.presence, state.playback, state.position, state.duration,
        state.title, state.artist, state.album, state.artwork, state.actions, nextSampleMillis / 1000);
    } catch (e) {}
  }

  MEDIA_EVENTS.forEach(function(name) { document.addEventListener(name, reportMedia, true); });

  var MAX_SKIPPABLE_GAP_SECONDS = 5;

  function bufferedStartAhead(media) {
    var ranges = media.buffered;
    for (var i = 0; i < ranges.length; i++) {
      if (ranges.start(i) <= media.currentTime && media.currentTime < ranges.end(i)) { return null; }
      if (ranges.start(i) > media.currentTime) { return ranges.start(i); }
    }
    return null;
  }

  function skipGapAhead(event) {
    var media = event.target;
    if (!media || !/^(VIDEO|AUDIO)$/.test(media.tagName) || media.paused || media.readyState > 2) { return; }
    var start = bufferedStartAhead(media);
    if (start !== null && start - media.currentTime <= MAX_SKIPPABLE_GAP_SECONDS) { media.currentTime = start; }
  }

  ['waiting', 'progress'].forEach(function(name) { document.addEventListener(name, skipGapAhead, true); });

  var KEYBOARD_SETTLE_MILLIS = 500;

  function isTextInput(element) {
    return element instanceof HTMLInputElement || element instanceof HTMLTextAreaElement;
  }

  function fullScreenUnavailable() {
    if (window.nativecallbacks) { window.nativecallbacks.onFullScreenUnavailable(); }
  }

  function fullScreenTarget() {
    function playable(video) { return area(video) > 0 && video.readyState > 0; }
    var active = electMedia();
    if (active && active.tagName === 'VIDEO' && playable(active)) { return active; }
    var all = Array.prototype.slice.call(document.querySelectorAll('video'));
    return largest(all.filter(function(video) { return !video.paused && playable(video); })) || largest(all.filter(playable));
  }

  var COLOR_FILTER_ID = '__hyflex-color';
  var audioChains = new WeakMap();

  function audioIsRoutable(media) {
    var source = media.currentSrc || media.src;
    if (!source) { return false; }
    if (source.indexOf('blob:') === 0 || media.crossOrigin !== null) { return true; }
    return new URL(source, location.href).origin === location.origin;
  }

  var WIDE_STEREO_WIDTH = 1.6;
  var HALL_SECONDS = 1.2;
  var HALL_WET = 0.3;

  function stereoInput(context) {
    var input = context.createGain();
    input.channelCount = 2;
    input.channelCountMode = 'explicit';
    input.channelInterpretation = 'speakers';
    return input;
  }

  function wideStage(context, nodes) {
    var input = stereoInput(context);
    var splitter = context.createChannelSplitter(2);
    var merger = context.createChannelMerger(2);
    var same = (1 + WIDE_STEREO_WIDTH) / 2;
    var opposite = (1 - WIDE_STEREO_WIDTH) / 2;
    input.connect(splitter);
    [[0, 0, same], [1, 0, opposite], [1, 1, same], [0, 1, opposite]].forEach(function(route) {
      var gain = context.createGain();
      gain.gain.value = route[2];
      splitter.connect(gain, route[0]);
      gain.connect(merger, 0, route[1]);
      nodes.push(gain);
    });
    nodes.push(input, splitter, merger);
    return { input: input, output: merger };
  }

  function hallImpulse(context) {
    var length = Math.floor(context.sampleRate * HALL_SECONDS);
    var impulse = context.createBuffer(2, length, context.sampleRate);
    for (var channel = 0; channel < 2; channel++) {
      var data = impulse.getChannelData(channel);
      for (var i = 0; i < length; i++) data[i] = (Math.random() * 2 - 1) * Math.pow(1 - i / length, 3);
    }
    return impulse;
  }

  function hallStage(chain, nodes) {
    var context = chain.context;
    var input = stereoInput(context);
    var output = context.createGain();
    var reverb = context.createConvolver();
    var wet = context.createGain();
    chain.hallImpulse = chain.hallImpulse || hallImpulse(context);
    reverb.buffer = chain.hallImpulse;
    wet.gain.value = HALL_WET;
    input.connect(output);
    input.connect(reverb);
    reverb.connect(wet);
    wet.connect(output);
    nodes.push(input, output, reverb, wet);
    return { input: input, output: output };
  }

  function connectAudioChain(chain, spec) {
    var context = chain.context;
    chain.source.disconnect();
    chain.nodes.forEach(function(node) { node.disconnect(); });
    chain.nodes = [];
    var stages = [];
    if (spec) {
      (spec.filters || []).forEach(function(filter) {
        var node = context.createBiquadFilter();
        node.type = filter.type;
        node.frequency.value = filter.frequency;
        node.gain.value = filter.gain || 0;
        node.Q.value = filter.q || 1;
        stages.push(node);
      });
      if (spec.compressor) {
        var compressor = context.createDynamicsCompressor();
        compressor.threshold.value = spec.compressor.threshold;
        compressor.ratio.value = spec.compressor.ratio;
        stages.push(compressor);
      }
      var gain = context.createGain();
      gain.gain.value = spec.gain || 1;
      stages.push(gain);
      if (spec.effect === 'wide') stages.push(wideStage(context, chain.nodes));
      if (spec.effect === 'hall') stages.push(hallStage(chain, chain.nodes));
      if (spec.delay > 0) {
        var delay = context.createDelay(1);
        delay.delayTime.value = spec.delay / 1000;
        stages.push(delay);
      }
    }
    var last = chain.source;
    stages.forEach(function(stage) {
      if (!stage.input) chain.nodes.push(stage);
      last.connect(stage.input || stage);
      last = stage.output || stage;
    });
    last.connect(context.destination);
  }


  function colorMatrixElement() {
    var existing = document.querySelector('#' + COLOR_FILTER_ID + ' feColorMatrix');
    if (existing) { return existing; }
    var namespace = 'http://www.w3.org/2000/svg';
    var svg = document.createElementNS(namespace, 'svg');
    svg.setAttribute('style', 'position:absolute;width:0;height:0');
    var filter = document.createElementNS(namespace, 'filter');
    filter.id = COLOR_FILTER_ID;
    filter.setAttribute('color-interpolation-filters', 'sRGB');
    var matrix = document.createElementNS(namespace, 'feColorMatrix');
    matrix.setAttribute('type', 'matrix');
    filter.appendChild(matrix);
    svg.appendChild(filter);
    document.documentElement.appendChild(svg);
    return matrix;
  }

  function startFullscreen(onRefused) {
    var target = fullScreenTarget();
    var request = target && (target.requestFullscreen || target.webkitRequestFullscreen);
    if (!request) { return false; }
    var result = request.call(target);
    if (result && result.catch) { result.catch(onRefused); }
    return true;
  }

  window.__hyflexPage = {
    showKeyboardIfInput: function() {
      setTimeout(function() {
        var element = document.activeElement;
        if (!window.nativecallbacks || !element) { return; }
        if (isTextInput(element)) {
          window.nativecallbacks.showKeyboard(element.value);
        } else if (element.getAttribute('contenteditable') === 'true') {
          window.nativecallbacks.showKeyboard(element.innerText);
        }
      }, KEYBOARD_SETTLE_MILLIS);
    },
    enterText: function(text) {
      var element = document.activeElement;
      if (!element) { return; }
      if (element.isContentEditable) { element.innerText = text; } else { element.value = text; }
      element.dispatchEvent(new Event('change'));
    },
    sendEnter: function() {
      var element = document.activeElement;
      if (!element) { return; }
      var options = { key: 'Enter', code: 'Enter', keyCode: 13, which: 13, bubbles: true, cancelable: true };
      element.dispatchEvent(new KeyboardEvent('keydown', options));
      element.dispatchEvent(new KeyboardEvent('keyup', options));
    },
    scrollActiveElementIntoView: function() {
      setTimeout(function() {
        var element = document.activeElement;
        if (!element) { return; }
        var top = element.getBoundingClientRect().top + window.pageYOffset;
        window.scrollTo(0, top - window.innerHeight / 2);
      }, KEYBOARD_SETTLE_MILLIS);
    },
    setAspectRatio: function(mode) {
      var media = electMedia();
      if (media) { media.style.objectFit = mode; }
    },
    setObjectPosition: function(position) {
      var media = electMedia();
      if (media) { media.style.objectPosition = position; }
    },
    setColorMatrix: function(values) {
      var media = electMedia();
      if (!media) { return; }
      if (!values) { media.style.filter = ''; return; }
      colorMatrixElement().setAttribute('values', values);
      media.style.filter = 'url(#' + COLOR_FILTER_ID + ')';
    },
    setAudioChain: function(json) {
      var media = electMedia();
      if (!media) { return; }
      var chain = audioChains.get(media);
      if (chain && chain.json === json) { return; }
      if (!chain) {
        if (!json || !audioIsRoutable(media)) { return; }
        var context = new AudioContext();
        chain = { context: context, source: context.createMediaElementSource(media), nodes: [] };
        audioChains.set(media, chain);
      }
      chain.json = json;
      connectAudioChain(chain, json ? JSON.parse(json) : null);
      if (chain.context.state === 'suspended') { chain.context.resume(); }
    },
    enterFullscreen: function() {
      if (document.fullscreenElement) { return 'applied'; }
      var started = startFullscreen(function(error) { console.warn('hyflex: fullscreen refused: ' + error); });
      return started ? 'applied' : 'pending';
    },
    exitFullscreen: function() {
      if (!document.fullscreenElement || !document.exitFullscreen) { return 'pending'; }
      document.exitFullscreen();
      return 'applied';
    },
    requestFullScreen: function() {
      if (!startFullscreen(fullScreenUnavailable)) { fullScreenUnavailable(); }
    }
  };

  window.__hyflexBoot = {
    adopt: function(id) {
      if (id === documentId) { return; }
      documentId = id;
      reported = {};
      lastMediaKey = null;
      pending.splice(0).forEach(report);
      trackReadyState();
      publishMediaState();
    }
  };

  hookRoutes();
  trackReadyState();
  document.addEventListener('readystatechange', trackReadyState);
})();
