(function() {
  if (navigator.mediaSession || window.__hyflexMediaHandlers) { return; }

  var ACTIONS = ['play', 'pause', 'seekbackward', 'seekforward', 'previoustrack', 'nexttrack', 'skipad', 'stop', 'seekto',
    'togglemicrophone', 'togglecamera', 'hangup', 'previousslide', 'nextslide', 'enterpictureinpicture'];
  var PLAYBACK_STATES = ['none', 'paused', 'playing'];
  var handlers = {};
  var metadataState = new WeakMap();
  var sessionState = new WeakMap();

  function changed() {
    if (typeof window.__hyflexOnMediaSessionChange === 'function') { window.__hyflexOnMediaSessionChange(); }
  }

  function hide(target, name, value) {
    Object.defineProperty(target, name, { value: value, writable: true, configurable: true, enumerable: false });
  }

  function requireArguments(count, given, name) {
    if (given < count) { throw new TypeError("Failed to execute '" + name + "': " + count + ' argument(s) required.'); }
  }

  function brand(map, self, name) {
    var state = map.get(self);
    if (!state) { throw new TypeError("Illegal invocation: '" + name + "'"); }
    return state;
  }

  function named(fn, name) {
    Object.defineProperty(fn, 'name', { value: name });
    return fn;
  }

  function dictionary(value, name) {
    if (value === undefined || value === null) { return {}; }
    if (typeof value !== 'object' && typeof value !== 'function') { throw new TypeError(name + ' is not a dictionary.'); }
    return value;
  }

  function sequence(value, name) {
    if (value === undefined) { return []; }
    if (value === null || typeof value !== 'object' || typeof value[Symbol.iterator] !== 'function') {
      throw new TypeError(name + ' is not a sequence.');
    }
    return Array.from(value);
  }

  function images(value) {
    return Object.freeze(sequence(value, 'artwork').map(function(image) {
      image = dictionary(image, 'MediaImage');
      if (image.src === undefined) { throw new TypeError("MediaImage requires 'src'."); }
      var src;
      try { src = new URL(String(image.src), document.baseURI).href; } catch (e) { throw new TypeError('Invalid MediaImage src.'); }
      return Object.freeze({
        src: src,
        sizes: image.sizes === undefined ? '' : String(image.sizes),
        type: image.type === undefined ? '' : String(image.type)
      });
    }));
  }

  function chapters(value) {
    return Object.freeze(sequence(value, 'chapterInfo').map(function(chapter) {
      chapter = dictionary(chapter, 'ChapterInformationInit');
      return Object.freeze({
        title: chapter.title === undefined ? '' : String(chapter.title),
        startTime: chapter.startTime === undefined ? 0 : Number(chapter.startTime),
        artwork: images(chapter.artwork)
      });
    }));
  }

  function MediaMetadata() {
    if (!new.target) { throw new TypeError("Failed to construct 'MediaMetadata': Please use the 'new' operator."); }
    var init = dictionary(arguments[0], 'MediaMetadataInit');
    metadataState.set(this, {
      title: init.title === undefined ? '' : String(init.title),
      artist: init.artist === undefined ? '' : String(init.artist),
      album: init.album === undefined ? '' : String(init.album),
      artwork: images(init.artwork),
      chapterInfo: chapters(init.chapterInfo)
    });
  }

  function metadataAttribute(name, convert, readOnly) {
    var descriptor = {
      enumerable: true,
      configurable: true,
      get: named(function() { return brand(metadataState, this, name)[name]; }, 'get ' + name)
    };
    if (!readOnly) {
      descriptor.set = named(function(value) {
        brand(metadataState, this, name)[name] = convert(value);
        changed();
      }, 'set ' + name);
    }
    Object.defineProperty(MediaMetadata.prototype, name, descriptor);
  }

  metadataAttribute('title', String);
  metadataAttribute('artist', String);
  metadataAttribute('album', String);
  metadataAttribute('artwork', images);
  metadataAttribute('chapterInfo', null, true);
  Object.defineProperty(MediaMetadata.prototype, Symbol.toStringTag, { value: 'MediaMetadata', configurable: true });
  Object.defineProperty(MediaMetadata, 'prototype', { writable: false });

  function MediaSession() { throw new TypeError('Illegal constructor'); }

  Object.defineProperties(MediaSession.prototype, {
    metadata: {
      enumerable: true,
      configurable: true,
      get: named(function() { return brand(sessionState, this, 'metadata').metadata; }, 'get metadata'),
      set: named(function(value) {
        var state = brand(sessionState, this, 'metadata');
        if (value !== null && !metadataState.has(value)) {
          throw new TypeError("Failed to set 'metadata': The provided value is not of type 'MediaMetadata'.");
        }
        state.metadata = value;
        changed();
      }, 'set metadata')
    },
    playbackState: {
      enumerable: true,
      configurable: true,
      get: named(function() { return brand(sessionState, this, 'playbackState').playbackState; }, 'get playbackState'),
      set: named(function(value) {
        var state = brand(sessionState, this, 'playbackState');
        value = String(value);
        if (PLAYBACK_STATES.indexOf(value) < 0) { return; }
        state.playbackState = value;
        changed();
      }, 'set playbackState')
    }
  });

  function operation(name, length, body) {
    var method = named(function() {
      brand(sessionState, this, name);
      requireArguments(length, arguments.length, name);
      return body.apply(this, arguments);
    }, name);
    Object.defineProperty(method, 'length', { value: length });
    Object.defineProperty(MediaSession.prototype, name, { value: method, writable: true, enumerable: true, configurable: true });
  }

  operation('setActionHandler', 2, function(action, handler) {
    action = String(action);
    if (ACTIONS.indexOf(action) < 0) { throw new TypeError("The provided value '" + action + "' is not a valid MediaSessionAction."); }
    if (handler !== null && typeof handler !== 'function') { throw new TypeError('The handler is not a function.'); }
    if (handler) { handlers[action] = handler; } else { delete handlers[action]; }
    changed();
  });

  operation('setPositionState', 0, function(state) {
    if (state === undefined || state === null) { return; }
    state = dictionary(state, 'MediaPositionState');
    if (state.duration === undefined) { throw new TypeError('The duration must be provided.'); }
    var duration = Number(state.duration);
    var position = state.position === undefined ? 0 : Number(state.position);
    var rate = state.playbackRate === undefined ? 1 : Number(state.playbackRate);
    if (!(duration >= 0)) { throw new TypeError('The duration must be non-negative.'); }
    if (!(position >= 0)) { throw new TypeError('The position must be non-negative.'); }
    if (position > duration) { throw new TypeError('The position must be less than or equal to the duration.'); }
    if (rate === 0 || isNaN(rate)) { throw new TypeError('The playbackRate must not be zero.'); }
  });

  ['setMicrophoneActive', 'setCameraActive'].forEach(function(name) {
    operation(name, 1, function() {});
  });

  Object.defineProperty(MediaSession.prototype, Symbol.toStringTag, { value: 'MediaSession', configurable: true });
  Object.defineProperty(MediaSession, 'prototype', { writable: false });

  var session = Object.create(MediaSession.prototype);
  sessionState.set(session, { metadata: null, playbackState: 'none' });

  hide(window, 'MediaMetadata', MediaMetadata);
  hide(window, 'MediaSession', MediaSession);
  hide(window, '__hyflexMediaHandlers', handlers);
  Object.defineProperty(Navigator.prototype, 'mediaSession', {
    enumerable: true,
    configurable: true,
    get: named(function() {
      if (!(this instanceof Navigator) || this === Navigator.prototype) { throw new TypeError('Illegal invocation'); }
      return session;
    }, 'get mediaSession')
  });
})();
