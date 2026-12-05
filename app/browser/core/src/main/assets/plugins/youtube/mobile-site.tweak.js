(function() {
  if (window.top !== window || !/Android/.test(navigator.userAgent)) { return; }
  if (location.hostname !== 'www.youtube.com') { return; }
  if (location.pathname.indexOf('/embed/') === 0) { return; }
  var params = new URLSearchParams(location.search);
  if (params.get('app') === 'm') { return; }
  params.set('app', 'm');
  params.set('persist_app', '1');
  location.replace(location.pathname + '?' + params.toString() + location.hash);
})();
