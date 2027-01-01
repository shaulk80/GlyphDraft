// What recording does in the M14 mock-up: start, stop, the draft, the reading after Stop and the unsaved recording.
'use strict';

const TICK_SECONDS = 0.1;
/** Without any sound for this long the screen says so. */
const SILENCE_SECONDS = 5;

/** Shows the time, the loudness and the new words; main.js has it, for it needs the page. */
let showRecording = () => {};

function freshStudio() {
  return {
    /** The recording that runs now, or null. */
    rec: null,
    /** What the microphone does: 'fine', 'silent', 'missing' or 'blocked'. */
    microphone: 'fine',
    speech: SPEECHES.workshop,
    fast: app.fast ?? false,
  };
}

const isRecording = () => app.rec !== null;
const recordingFile = () => (app.files.audio === 'recording' ? FILES.recording : null);
const isUnsaved = () => recordingFile() !== null && !FILES.recording.saved;
const hasSpeechModel = () => SPEECH_PACKS.some((pack) => app.settings.installed.has(pack.id));
/** The detected language is a guess from a few words, so the screen asks about it until it is answered. */
const asksLanguage = () => isRecording() && app.rec.live.lang !== '' && app.lang === '';

/** An error stays until it is dismissed. */
function complain(text) {
  app.notice = { text, undo: null };
  render();
}

// ---- Before recording ----

const MICROPHONE_PROBLEMS = {
  missing: 'No microphone was found. Connect one and press Record again.',
  blocked: 'Windows does not let GlyphDraft use the microphone. Open Windows Settings, Privacy, Microphone, and turn on "Allow desktop apps to access your microphone".',
};

async function mayRecordOverText() {
  const typed = app.work.origin === 'typed' && textNow().trim() !== '';
  if (!typed && !isEdited()) {
    return true;
  }
  const choice = await ask({
    title: typed ? 'Replace the text you typed?' : 'Replace your edited text?',
    body: ['What you say is written in place of your text. Your changes are lost.'],
    ok: ['replace', 'Replace and record'],
  });
  return choice === 'replace';
}

/** True when the recording is saved, or the user lets it go. */
async function mayLoseRecording() {
  if (!isUnsaved()) {
    return true;
  }
  const { name, seconds } = FILES.recording;
  const choice = await ask({
    title: 'Save the recording first?',
    body: [`${name} (${clock(seconds)}) is not saved and would be deleted.`],
    other: ['lose', "Don't save"],
    ok: ['save', 'Save…'],
  });
  if (choice === 'save') {
    saveRecording();
  }
  return choice !== '';
}

/** Key and consent for everything that is sent after Stop. One consent covers all that a service gets (decision 0060). */
async function servicesReady() {
  const wanted = [['audio', serviceOf('speech')], ['audioText', app.target ? serviceOf('translation') : '']];
  for (const [kind, service] of wanted.filter((pair) => pair[1])) {
    if (!(await keyReady(service)) || !(await consentReady(kind, service))) {
      return false;
    }
    Object.keys(CONSENTS).forEach((each) => app.settings.consents.add(`${each}:${service}`));
  }
  return true;
}

/** The translation models that are missing, as far as it is known before recording: not while the language is detected. */
function missingForTranslation() {
  if (!app.lang || !app.target || serviceOf('translation')) {
    return [];
  }
  const steps = route(app.lang, app.target);
  return TRANSLATION_PACKS.filter((pack) => steps.includes(pack.id) && !app.settings.installed.has(pack.id));
}

const listed = (packs) => packs.map((pack) => `"${pack.name}" (${pack.size})`).join(', ');

/** Asks once for all missing models; the answer is 'download', 'without' or '' for Cancel. */
function askForModels(speech, translation) {
  const body = [
    speech.length > 0 && `To show the text while you speak, this needs the model ${listed(speech)}.`,
    translation.length > 0 && `To translate it after Stop, this needs ${listed(translation)}.`,
    translation.some((pack) => EXPERIMENTAL.includes(pack.id)) && 'Part of this translation is experimental: the quality is lower.',
    'Models are downloaded once; afterwards they work offline. You can also record now and do the rest later.',
  ].filter(Boolean);
  const without = speech.length === 0 ? 'Record without translating' : translation.length === 0 ? 'Record without live text' : 'Only record';
  return ask({ title: 'Download models?', body, other: ['without', without], ok: ['download', 'Download'] });
}

/**
 * Everything is asked before recording, so that nothing interrupts after Stop. The answer says what will be done: `live`
 * ('on' or 'off'), `write` (written down after Stop) and `translate`; null when the user cancels.
 */
async function planRecording() {
  if (!(await servicesReady())) {
    return null;
  }
  const speech = hasSpeechModel() ? [] : [SPEECH_PACKS[1]];
  const translation = missingForTranslation();
  const missing = [...speech, ...translation];
  const choice = missing.length === 0 ? 'ready' : await askForModels(speech, translation);
  if (!choice || (choice === 'download' && !(await run('text', 'Downloading the models…', 2)))) {
    return null;
  }
  if (choice === 'download') {
    missing.forEach((pack) => app.settings.installed.add(pack.id));
  }
  const write = hasSpeechModel() || serviceOf('speech') !== '';
  return { live: hasSpeechModel() ? 'on' : 'off', write, translate: write && app.target !== '' && missingForTranslation().length === 0 };
}

async function record() {
  if (app.running) {
    return;
  }
  app.kind = 'audio';
  const problem = MICROPHONE_PROBLEMS[app.microphone];
  if (problem) {
    complain(problem);
    return;
  }
  if (!(await mayLoseRecording()) || !(await mayRecordOverText())) {
    return;
  }
  const plan = await planRecording();
  if (plan) {
    startRecording(plan);
  }
}

// ---- While recording ----

function startRecording(plan) {
  const rec = { plan, seconds: 0, level: 0, follow: true, live: freshLive(app.speech, app.lang, plan.live), before: snapshot() };
  const timer = setInterval(() => tick(rec), TICK_SECONDS * 1000);
  const { translation } = app.work;
  app.work = { ...freshWork(), translation };
  app.player = { at: 0, playing: false };
  app.notice = null;
  app.rec = rec;
  // The running step of M11 locks the rest of the studio; `finish` ends it without a word.
  app.running = {
    pane: 'recording',
    label: 'Recording',
    progress: 0,
    finish: () => {
      clearInterval(timer);
      app.running = null;
      app.rec = null;
    },
  };
  render();
}

function tick(rec) {
  const silentBefore = isSilent(rec);
  const langBefore = rec.live.lang;
  let heardMore = false;
  for (let count = 0; count < (app.fast ? 4 : 1); count += 1) {
    heardMore = advance(rec) || heardMore;
  }
  // Only a change of what stands around the text draws the screen again: that would close a list the user has open.
  if (silentBefore !== isSilent(rec) || langBefore !== rec.live.lang) {
    render();
  } else {
    showRecording(heardMore);
  }
}

function advance(rec) {
  rec.seconds += TICK_SECONDS;
  const silent = app.microphone === 'silent';
  rec.level = silent ? 0 : isSpeaking(rec.live, rec.seconds) ? 0.35 + Math.random() * 0.5 : 0.04;
  const heardMore = !silent && listen(rec.live, rec.seconds);
  if (heardMore) {
    keepDraft(rec);
  }
  return heardMore;
}

const isSilent = (rec) => app.microphone === 'silent' && rec.seconds >= SILENCE_SECONDS;

/** The draft is the text of the studio from the first word on, so that Copy has it. */
function keepDraft(rec) {
  const written = liveText(rec.live);
  Object.assign(app.work, { origin: 'audio', file: 'recording', draft: true, lang: rec.live.lang, detected: app.lang === '', read: { written }, edited: { written } });
}

/** The choice in the options, or the answer to "Is that right?". */
function chooseSpoken(lang) {
  app.lang = lang;
  if (!isRecording()) {
    return;
  }
  const { rec } = app;
  const before = rec.live.lang;
  changeLiveLanguage(rec.live, lang, rec.seconds);
  if (textNow() !== '') {
    keepDraft(rec);
  }
  if (before && before !== rec.live.lang) {
    notify(`The last words are written down again in ${LANGUAGES[rec.live.lang]}; those before them after Stop.`);
  }
}

/** Lets [seconds] pass at once, for the states of the review bar. */
function passTime(seconds) {
  const ticks = Math.round(seconds / TICK_SECONDS);
  for (let count = 0; count < ticks; count += 1) {
    advance(app.rec);
  }
}

// ---- After Stop ----

function keepRecording(rec) {
  const { speech } = rec.live;
  const seconds = Math.max(1, Math.round(rec.seconds));
  FILES.recording = {
    kind: 'audio',
    name: 'Recording 2027-01-01 14-32.wav',
    size: `${((seconds * 32) / 1000).toFixed(1)} MB`,
    seconds,
    saved: false,
    silent: app.microphone === 'silent',
    get lang() {
      return app.lang || speech.detected;
    },
    get device() {
      return finalText(speech, this.lang, rec.seconds);
    },
  };
  app.files.audio = 'recording';
}

/** Ends the recording and keeps it. The draft stays until the reading after Stop has taken its place. */
function endRecording() {
  const { rec } = app;
  app.running.finish();
  keepRecording(rec);
  if (textNow() === '') {
    app.work = rec.before;
  } else {
    Object.assign(app, { past: [], future: [] });
  }
}

/** Writes the recording down again and translates it, as agreed before recording. */
async function workThrough({ write, translate: translates }) {
  if (write && (await recognize()) && translates) {
    await translate();
  }
}

async function stopRecording() {
  const { plan } = app.rec;
  endRecording();
  render();
  if (FILES.recording.silent) {
    notify('No speech was heard in the recording.');
    return;
  }
  await workThrough(plan);
}

/** The disk is full, or the microphone is gone: what was recorded is kept and read like after Stop. */
async function breakOff(reason) {
  const { plan } = app.rec;
  endRecording();
  complain(reason);
  await workThrough(plan);
}

function saveRecording() {
  FILES.recording.saved = true;
  notify('In the app this opens the system\'s save dialog.');
}

const takeTextOfM11 = takeText;
takeText = (fileId, service) => {
  takeTextOfM11(fileId, service);
  app.work.draft = false;
};

// ---- Opening a file, closing the app ----

const pickFileOfM11 = pickFile;
pickFile = async () => {
  if (app.kind !== 'audio' || (await mayLoseRecording())) {
    await pickFileOfM11();
  }
};

async function closeApp() {
  if (isRecording()) {
    const choice = await ask({
      title: 'Stop recording and close?',
      body: ['GlyphDraft is still recording. You can save the recording and write it down another time. Without saving, it is lost with its text.'],
      close: 'Go on recording',
      other: ['lose', 'Close without saving'],
      ok: ['save', 'Save recording…'],
    });
    if (!choice) {
      return;
    }
    if (isRecording()) {
      endRecording();
    }
    FILES.recording.saved = true;
  } else if (!(await mayLoseRecording())) {
    return;
  }
  notify('The app closes now.');
}
