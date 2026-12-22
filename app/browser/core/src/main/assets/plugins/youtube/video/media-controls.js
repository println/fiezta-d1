(function() {
  var bus = window.fieztaPage;
  var track = null;
  var navigation = { next: null, previous: null };
  var ad = { showing: false, skippable: false };
  var queue = null;

  function elementsOf(name) { return bus.lastElements('youtube:' + name) || {}; }
  function feedback(code) { bus.feedback('youtube:' + code, fieztaI18n.youtube.getMessage(code)); }

  function publishAvailability() {
    var available = {};
    if (ad.showing) {
      available.next = true;
    } else if (navigation.next !== null) {
      available.next = navigation.next;
    }
    if (navigation.previous !== null) { available.previous = navigation.previous; }
    fiezta.setAvailable(available);
  }

  function requestVoicePlayback() {
    var context = window.__fieztaVoiceSearch;
    if (!context) { return; }
    var requested = false;
    var progress = function(stage) {
      if (window.fieztaplugins) {
        window.fieztaplugins.onVoiceSearchProgress(String(context.id), String(context.generation), stage);
      }
    };
    fiezta.listen('youtube:playerStateChanged', function(detail, elements) {
      if (requested || !elements.video) { return; }
      requested = true;
      var result = elements.video.play();
      if (result && typeof result.then === 'function') {
        result.then(function() { progress('playRequested'); }, function() { progress('failed'); });
      } else {
        progress('playRequested');
      }
    });
  }

  function thumbnailOf(videoId, quality) {
    return videoId ? 'https://i.ytimg.com/vi/' + videoId + '/' + quality + 'default.jpg' : '';
  }

  fiezta.on(['right', 'mediaNext'], function() {
    var ads = elementsOf('adChanged');
    if (ads.skipButton) {
      ads.skipButton.click();
      feedback('skippingAd');
      return;
    }
    if (ads.adVideo && ads.adVideo.closest('.ad-showing') && isFinite(ads.adVideo.duration)) {
      ads.adVideo.currentTime = ads.adVideo.duration;
      feedback('skippingAd');
      return;
    }
    var next = elementsOf('navigationChanged').nextButton;
    if (next) {
      if (navigation.next) {
        next.click();
        feedback('nextVideo');
      }
      return;
    }
    var player = elementsOf('trackChanged').player;
    if (player && typeof player.nextVideo === 'function') {
      player.nextVideo();
      feedback('nextVideo');
    }
  });

  fiezta.on(['left', 'mediaPrevious'], function() {
    var previous = elementsOf('navigationChanged').previousButton;
    if (previous && navigation.previous) {
      previous.click();
      feedback('previousVideo');
    } else {
      var video = elementsOf('playerStateChanged').video;
      if (video) {
        video.currentTime = 0;
        feedback('restartingVideo');
      }
    }
  });

  function tapPlayerSide(forward) {
    var states = elementsOf('playerStateChanged');
    if (!states.player || !states.controlsSurface) { return false; }
    var bounds = states.player.getBoundingClientRect();
    states.controlsSurface.dispatchEvent(new MouseEvent('click', {
      bubbles: true, cancelable: true, composed: true, view: window,
      clientX: bounds.left + bounds.width * (forward ? 0.9 : 0.1),
      clientY: bounds.top + bounds.height / 2
    }));
    return true;
  }
  function doubleTapSeek(forward) {
    if (!tapPlayerSide(forward)) {
      var video = elementsOf('playerStateChanged').video;
      if (video) { video.currentTime += forward ? 10 : -10; }
      return;
    }
    setTimeout(function() { tapPlayerSide(forward); }, 200);
  }

  fiezta.on(['commit', 'mediaSeekForward'], function() {
    doubleTapSeek(true);
    feedback('seekingForward');
  });
  fiezta.on('mediaSeekBackward', function() {
    doubleTapSeek(false);
    feedback('seekingBackward');
  });

  function watchUrlOf(videoId, playlistId) {
    return location.origin + '/watch?v=' + videoId + (playlistId ? '&list=' + playlistId : '');
  }
  function queueEntry(entry, quality, playlistId) {
    return {
      title: entry.title,
      subtitle: entry.subtitle,
      artwork: thumbnailOf(entry.videoId, quality),
      url: entry.videoId ? watchUrlOf(entry.videoId, playlistId) : ''
    };
  }
  function queueForRuntime() {
    if (!queue) { return { shape: 'stream' }; }
    if (queue.shape === 'list') {
      return {
        shape: 'list',
        title: queue.title,
        cursor: queue.cursor,
        entries: queue.entries.map(function(entry) { return queueEntry(entry, 'mq', new URLSearchParams(location.search).get('list')); })
      };
    }
    return {
      shape: 'stream',
      cursor: queue.cursor,
      entries: queue.entries.map(function(entry, index) { return queueEntry(entry, index === queue.cursor ? 'hq' : 'mq'); })
    };
  }

  fiezta.setQueueProvider(queueForRuntime);
  fiezta.setMetadataProvider(function() {
    if (!track || !track.title || track.videoId !== new URLSearchParams(location.search).get('v')) { return null; }
    return { id: track.videoId, title: track.title, artist: track.author, artwork: thumbnailOf(track.videoId, 'hq'), ad: !!(ad && ad.showing) };
  });

  fiezta.listen('youtube:trackChanged', function(detail) { track = detail; });
  fiezta.listen('youtube:navigationChanged', function(detail) { navigation = detail; publishAvailability(); });
  fiezta.listen('youtube:adChanged', function(detail) { ad = detail; publishAvailability(); });
  fiezta.listen('youtube:queueChanged', function(detail) { queue = detail; });
  requestVoicePlayback();
})();
