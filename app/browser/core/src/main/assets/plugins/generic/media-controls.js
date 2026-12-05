(function() {
  function video() {
    return document.querySelector('video');
  }
  function seekBy(seconds) {
    var current = video();
    if (current) { current.currentTime = Math.max(0, current.currentTime + seconds); }
  }

  fiezta.on('right', function() { fiezta.toast('right'); });
  fiezta.on('left', function() { fiezta.toast('left'); });
  fiezta.on('commit', function() { seekBy(10); fiezta.toast('commit'); });
  fiezta.setAvailable({ next: true, previous: true });
})();
