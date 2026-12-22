(function() {
  function elementsOf(name) { return window.fieztaPage.lastElements('youtube:' + name) || {}; }

  var FULLSCREEN_BUTTONS = '.ytp-fullscreen-button, button.fullscreen-icon, .fullscreen-icon';

  function enterFullscreen() {
    if (document.fullscreenElement) { return; }
    var button = document.querySelector(FULLSCREEN_BUTTONS);
    if (button) { button.click(); return; }
    var player = elementsOf('trackChanged').player;
    if (!player || !player.requestFullscreen) { console.warn('fullscreen: no button and no player'); return; }
    var result = player.requestFullscreen();
    if (result && result.catch) { result.catch(function(e) { console.warn('fullscreen refused: ' + e); }); }
  }
  function exitFullscreen() {
    if (document.fullscreenElement) { document.exitFullscreen(); }
  }
  fiezta.on('mediaEnterFullscreen', enterFullscreen);
  fiezta.on('mediaExitFullscreen', exitFullscreen);
  fiezta.on('mediaToggleFullscreen', function() {
    if (document.fullscreenElement) { exitFullscreen(); } else { enterFullscreen(); }
  });
})();
