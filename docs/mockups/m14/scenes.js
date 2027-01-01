// The states the review bar of the M14 mock-up jumps to; each is a state the real app can be in.
'use strict';

/** Everything needed is there, as it is when nothing has to be asked. */
const FULL_PLAN = { live: 'on', write: true, translate: true };

/** A recording that has been running for [seconds]. */
function recordFor(seconds) {
  startRecording(FULL_PLAN);
  passTime(seconds);
}

const LIVE_SCENES = {
  ready: () => {
    app.lang = '';
  },
  recording: () => recordFor(22),
  detected: () => {
    Object.assign(app, { lang: '', speech: SPEECHES.hebrew });
    recordFor(8);
  },
  long: () => {
    app.speech = SPEECHES.long;
    recordFor(1204);
  },
  again: () => {
    recordFor(49);
    stopRecording();
  },
  done: () => {
    LIVE_SCENES.draft();
    takeText('recording', '');
  },
  draft: () => {
    recordFor(49);
    endRecording();
  },
  online: () => {
    app.settings.speech.service = 'openai';
    app.settings.translation.service = 'claude';
    app.settings.keys.add('openai');
    ['audio:openai', 'audioText:claude'].forEach((consent) => app.settings.consents.add(consent));
    recordFor(22);
  },
  asking: () => {
    app.settings.speech.service = 'openai';
    app.settings.keys.add('openai');
    record();
  },
  typed: () => {
    app.work.edited.written = TYPED_SAMPLE;
  },
  silent: () => {
    app.microphone = 'silent';
    recordFor(12);
  },
  behind: () => {
    startRecording(FULL_PLAN);
    app.rec.live.lag = 14;
    passTime(40);
  },
  smaller: () => {
    app.settings.installed.add('base');
    startRecording(FULL_PLAN);
    app.rec.live.smaller = true;
    passTime(40);
  },
  failed: () => {
    recordFor(22);
    app.rec.live.state = 'failed';
  },
  nomodel: () => {
    app.settings.installed.delete('small');
    record();
  },
  nomodels: () => {
    app.settings.installed.delete('small');
    app.target = 'fr';
    record();
  },
  nomic: () => {
    app.microphone = 'missing';
    record();
  },
  blocked: () => {
    app.microphone = 'blocked';
    record();
  },
  full: () => {
    recordFor(49);
    breakOff('The disk is full, so the recording has stopped. What was recorded until then is kept.');
  },
  closing: () => {
    recordFor(22);
    closeApp();
  },
};

const resetOfM11 = reset;
reset = () => {
  resetOfM11();
  Object.assign(app, freshStudio());
};

/** Takes the place of the function of M11. */
showScene = (name) => {
  app.running?.finish(false);
  reset();
  delete FILES.recording;
  Object.assign(app, { view: 'pc', page: 'general', kind: 'audio', lang: 'en' });
  app.scene = LIVE_SCENES[name] ? name : 'ready';
  LIVE_SCENES[app.scene]();
};

Object.assign(app, freshStudio());
