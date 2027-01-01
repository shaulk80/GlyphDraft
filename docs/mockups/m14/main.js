// Drawing and input of the recorder in the M14 mock-up; the rest is handled by main.js of M11.
'use strict';

/** Closer to the end than this, the live text follows the newest words. */
const AT_END = 24;

const liveArea = () => document.getElementById('live');

/** Puts the newest words in view, unless the user has scrolled up to read. */
function followNewest() {
  const area = liveArea();
  if (area && app.rec.follow) {
    area.scrollTop = area.scrollHeight;
  }
  document.getElementById('newest')?.toggleAttribute('hidden', app.rec?.follow ?? true);
}

/** Shows the time, the loudness and the new words without drawing the screen again. */
showRecording = (heardMore) => {
  const time = document.getElementById('clock');
  if (!time) {
    return;
  }
  time.textContent = clock(app.rec.seconds);
  document.getElementById('level').style.width = `${app.rec.level * 100}%`;
  showProgress();
  if (heardMore && liveArea()) {
    liveArea().innerHTML = liveWords(app.rec);
    document.getElementById('copy-live').disabled = false;
    followNewest();
  }
};

const renderOfM11 = render;
render = () => {
  const top = liveArea()?.scrollTop ?? 0;
  renderOfM11();
  if (liveArea()) {
    liveArea().scrollTop = top;
  }
  followNewest();
};

Object.assign(actions, {
  record: () => (isRecording() ? stopRecording() : record()),
  saveRecording,
  newest: () => {
    app.rec.follow = true;
  },
  spoken: chooseSpoken,
  exit: closeApp,
});

changes.lang = chooseSpoken;
changes.spoken = (lang) => lang && chooseSpoken(lang);

root.addEventListener(
  'scroll',
  (event) => {
    if (event.target.id === 'live' && app.rec) {
      const area = event.target;
      app.rec.follow = area.scrollHeight - area.scrollTop - area.clientHeight < AT_END;
      document.getElementById('newest').toggleAttribute('hidden', app.rec.follow);
    }
  },
  true,
);

const fast = document.getElementById('fast');
fast.addEventListener('click', () => {
  app.fast = !app.fast;
  fast.setAttribute('aria-pressed', app.fast);
});

render();
