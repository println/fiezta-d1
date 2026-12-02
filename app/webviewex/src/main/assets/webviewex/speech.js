(function () {
  if (!window.webviewexspeech) return;
  var active = null;

  function SpeechRecognition() {
    this.lang = '';
    this.continuous = false;
    this.interimResults = false;
    this.maxAlternatives = 1;
    this.listeners = {};
  }

  function list(items) {
    items.item = function (i) { return this[i]; };
    return items;
  }

  SpeechRecognition.prototype.addEventListener = function (type, listener) {
    (this.listeners[type] = this.listeners[type] || []).push(listener);
  };

  SpeechRecognition.prototype.removeEventListener = function (type, listener) {
    this.listeners[type] = (this.listeners[type] || []).filter(function (l) { return l !== listener; });
  };

  SpeechRecognition.prototype.fire = function (type, fields) {
    var event = { type: type, target: this, currentTarget: this };
    for (var key in fields) event[key] = fields[key];
    if (typeof this['on' + type] === 'function') this['on' + type](event);
    (this.listeners[type] || []).slice().forEach(function (l) { l.call(this, event); }, this);
  };

  SpeechRecognition.prototype.start = function () {
    if (active) active.finish(null, 'aborted');
    active = this;
    webviewexspeech.start(this.lang || document.documentElement.lang || navigator.language || '');
    this.fire('start');
    this.fire('audiostart');
  };

  SpeechRecognition.prototype.stop = SpeechRecognition.prototype.abort = function () {
    if (active !== this) return;
    webviewexspeech.stop();
    this.finish(null, 'aborted');
  };

  SpeechRecognition.prototype.finish = function (transcripts, error) {
    if (active === this) active = null;
    if (error) {
      this.fire('error', { error: error, message: error });
    } else {
      var max = Math.max(1, this.maxAlternatives);
      var result = list(transcripts.slice(0, max).map(function (text, i) {
        return { transcript: text, confidence: i === 0 ? 0.9 : 0.5 };
      }));
      result.isFinal = true;
      this.fire('result', { resultIndex: 0, results: list([result]) });
    }
    this.fire('audioend');
    this.fire('end');
  };

  window.__webviewexSpeech = function (transcripts, error) {
    if (active) active.finish(transcripts, error);
  };
  window.SpeechRecognition = window.webkitSpeechRecognition = SpeechRecognition;
})();
