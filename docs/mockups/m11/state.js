// State of the M11 mock-up and what its actions do. Nothing is read, sent, stored or downloaded: timers stand in for work.
'use strict';

const app = {};

function freshSettings() {
  return {
    theme: 'system',
    lang: '',
    target: 'de',
    reading: { service: '', model: 'opus' },
    speech: { service: '', pack: 'small' },
    translation: { service: '', model: 'haiku' },
    correct: false,
    keys: new Set(['claude']),
    consents: new Set(),
    installed: new Set(['latin', 'small', 'en-de']),
  };
}

function freshWork() {
  return {
    /** What the text came from: 'typed', 'image' or 'audio'. It decides which consent an online translation needs. */
    origin: 'typed',
    file: null,
    by: '',
    lang: '',
    detected: false,
    doubtful: false,
    /** The text as read and as edited, for each variant: 'written' and, when a service corrected it, 'corrected'. */
    read: { written: '' },
    edited: { written: '' },
    variant: 'written',
    showLines: false,
    translation: null,
  };
}

function reset() {
  Object.assign(app, {
    settingsOpen: false,
    page: null,
    tab: 'source',
    kind: 'image',
    files: { image: null, audio: null },
    settings: freshSettings(),
    lang: '',
    target: 'de',
    work: freshWork(),
    running: null,
    dialog: null,
    optionsOpen: false,
    menu: null,
    /** What Undo and Redo go through: the text and where it came from, as it was. */
    past: [],
    future: [],
    notice: null,
    strip: true,
    view2: { zoom: 1, x: 0, y: 0, turn: 0 },
    player: { at: 0, playing: false },
  });
}

// ---- What the screens ask about the state ----

const currentFile = () => FILES[app.files[app.kind]] ?? null;
const recognizeStep = () => (app.kind === 'audio' ? 'speech' : 'reading');
const serviceOf = (step) => app.settings[step].service;
const textNow = () => app.work.edited[app.work.variant];
const isEdited = () => Object.keys(app.work.read).some((key) => app.work.read[key] !== app.work.edited[key]);
const sourceLanguage = () => app.work.lang || app.lang || 'en';
const sameLanguage = () => app.target !== '' && sourceLanguage() === app.target;

function isOutdated() {
  const translation = app.work.translation;
  return translation !== null && translation.of !== textNow();
}

/** True when the text has a translation that is up to date and in the language chosen now. */
function isTranslated() {
  const translation = app.work.translation;
  return translation !== null && !isOutdated() && translation.to === app.target;
}

const canRecognize = () => currentFile() !== null && !app.running;
const canDoBoth = () => canRecognize() && app.target !== '' && !(sameLanguage() && app.lang);
const canTranslate = () => textNow().trim() !== '' && app.target !== '' && !sameLanguage() && !app.running;

/** The directions a pair takes on the device: [] when it has none. */
function route(from, to) {
  const queue = [[from, []]];
  const seen = new Set([from]);
  while (queue.length > 0) {
    const [at, steps] = queue.shift();
    if (at === to) {
      return steps;
    }
    for (const id of DIRECTIONS.filter((direction) => direction.startsWith(at + '-'))) {
      const next = id.split('-')[1];
      if (!seen.has(next)) {
        seen.add(next);
        queue.push([next, [...steps, id]]);
      }
    }
  }
  return [];
}

const viaOf = (steps) => steps.slice(0, -1).map((id) => LANGUAGES[id.split('-')[1]]);

/** The missing models of the next step, as packs. */
function missingPacks(step) {
  const has = (pack) => app.settings.installed.has(pack.id);
  if (step === 'reading') {
    const needed = READING_PACKS.filter((pack) => pack.reads.includes(app.lang || 'en'));
    return needed.filter((pack) => !has(pack));
  }
  if (step === 'speech') {
    return SPEECH_PACKS.some(has) ? [] : [SPEECH_PACKS[1]];
  }
  const steps = route(sourceLanguage(), app.target);
  return TRANSLATION_PACKS.filter((pack) => steps.includes(pack.id) && !has(pack));
}

/** "Reading: image to Claude" for everything that leaves the device with the options chosen now. */
function leavingNotes() {
  const step = recognizeStep();
  const notes = [];
  if (serviceOf(step)) {
    notes.push(`${STEPS[step].what} to ${SERVICES[serviceOf(step)]}`);
  }
  if (serviceOf('translation') && app.target) {
    notes.push(`the text to ${SERVICES[serviceOf('translation')]}`);
  }
  return notes;
}

// ---- Dialogs, notices, progress ----

/** Shows a question; the promise is the id of the button that was pressed, '' for Cancel. */
function ask(dialog) {
  return new Promise((resolve) => {
    app.dialog = { ...dialog, resolve };
    render();
  });
}

function answer(id) {
  const dialog = app.dialog;
  app.dialog = null;
  render();
  dialog?.resolve(id);
}

function notify(text, undo = null) {
  const notice = { text, undo };
  app.notice = notice;
  render();
  setTimeout(() => {
    if (app.notice === notice) {
      app.notice = null;
      render();
    }
  }, undo ? 8000 : 4000);
}

/** Stands in for work of [seconds]; the promise is false when it was cancelled. */
function run(pane, label, seconds) {
  return new Promise((resolve) => {
    const running = { pane, label, progress: 0, finish: null };
    const timer = setInterval(() => {
      running.progress = Math.min(1, running.progress + 0.1 / seconds);
      showProgress();
      if (running.progress >= 1) {
        running.finish(true);
      }
    }, 100);
    running.finish = (done) => {
      clearInterval(timer);
      app.running = null;
      resolve(done);
      render();
    };
    app.running = running;
    // The progress shows in the tab being filled, which the open options would hide.
    app.optionsOpen = false;
    render();
  });
}

const cancel = () => app.running?.finish(false);

// ---- Before a step starts: key and consent for a service, models for the device ----

async function keyReady(service) {
  if (app.settings.keys.has(service)) {
    return true;
  }
  const choice = await ask({
    title: `No key for ${SERVICES[service]}`,
    body: [`${SERVICES[service]} needs your own API key. Enter it in Settings, or choose "On this device".`],
    ok: ['keys', 'Open API keys'],
  });
  if (choice === 'keys') {
    openSettings('keys');
  }
  return false;
}

async function consentReady(kind, service) {
  const id = `${kind}:${service}`;
  if (app.settings.consents.has(id)) {
    return true;
  }
  const { step, sent } = CONSENTS[kind];
  const texts = STEPS[step].services[service];
  const body = [texts.note, texts.use, ...(texts.conditions ?? [])].filter(Boolean);
  if (step === 'translation') {
    body.push('You are asked separately for text from images, text from audio, and text you typed or pasted.');
  }
  const choice = await ask({
    title: `Send ${sent} to ${SERVICES[service]}?`,
    body: [...body, 'You are asked once. You can withdraw this in Settings.'],
    small: `Terms: ${texts.terms}`,
    ok: ['send', 'Send'],
  });
  if (choice !== 'send') {
    return false;
  }
  app.settings.consents.add(id);
  return true;
}

async function modelsReady(step) {
  const packs = missingPacks(step);
  if (packs.length === 0) {
    return true;
  }
  const names = packs.map((pack) => `${pack.name} (${pack.size})`).join(', ');
  const body = [`This needs ${names}, downloaded once.`, 'Afterwards it works offline.'];
  if (packs.some((pack) => EXPERIMENTAL.includes(pack.id))) {
    body.splice(1, 0, 'Part of this translation is experimental: the quality is lower.');
  }
  const choice = await ask({ title: 'Download language models?', body, ok: ['download', 'Download'] });
  if (choice !== 'download') {
    return false;
  }
  const done = await run(step === 'translation' ? 'translation' : 'text', 'Downloading the models…', 2);
  if (done) {
    packs.forEach((pack) => app.settings.installed.add(pack.id));
  }
  return done;
}

async function stepReady(step, consentKind) {
  const service = serviceOf(step);
  if (service) {
    return (await keyReady(service)) && (await consentReady(consentKind, service));
  }
  return modelsReady(step);
}

// ---- Recognize and translate ----

const mayReplaceText = async (file) => {
  const typed = app.work.origin === 'typed' && textNow().trim() !== '';
  if (!isEdited() && !typed) {
    return true;
  }
  const choice = await ask({
    title: typed ? 'Replace the text you typed?' : 'Replace your edited text?',
    body: [`Recognizing ${file.name} puts its text in place of yours. Your changes are lost.`],
    ok: ['replace', 'Replace'],
  });
  return choice === 'replace';
};

async function recognize(once = null) {
  const file = currentFile();
  if (!file || app.running || !(await mayReplaceText(file))) {
    return false;
  }
  const step = recognizeStep();
  const service = once ?? serviceOf(step);
  const ready = once ? (await keyReady(once)) && (await consentReady('image', once)) : await stepReady(step, app.kind);
  if (!ready) {
    return false;
  }
  app.tab = 'text';
  const label = app.kind === 'audio' ? 'Writing down the speech' : service ? `Reading online with ${SERVICES[service]}…` : 'Reading the text…';
  if (!(await run('text', label, app.kind === 'audio' ? 4 : 1.6))) {
    return false;
  }
  takeText(app.files[app.kind], service);
  render();
  return true;
}

/** Puts what was read from [fileId] into the text pane; the old translation stays until a new one is made. */
function takeText(fileId, service) {
  Object.assign(app, { past: [], future: [] });
  const file = FILES[fileId];
  const audio = file.kind === 'audio';
  const text = service && file.online ? file.online : file.device;
  const read = { written: text };
  if (service && app.settings.correct && !audio) {
    read.corrected = file.corrected;
  }
  const variant = read.corrected ? 'corrected' : 'written';
  Object.assign(app.work, {
    origin: file.kind,
    file: fileId,
    by: provenance(audio, service),
    lang: app.lang || file.lang,
    detected: app.lang === '',
    doubtful: Boolean(file.doubtful) && !service,
    read,
    edited: { ...read },
    variant,
    showLines: false,
  });
}

function provenance(audio, service) {
  if (!service) {
    return audio ? 'Heard on this device; the audio was not sent.' : 'Read on this device.';
  }
  const name = SERVICES[service];
  return audio ? `Written down online by ${name}: the audio was sent there.` : `Read online by ${name}${modelName('reading', service)}: the image was sent there.`;
}

function modelName(step, service) {
  const model = STEPS[step].services[service].models?.find(([id]) => id === app.settings[step].model);
  return model ? `, model ${model[1]}` : '';
}

async function translate() {
  if (!canTranslate()) {
    return;
  }
  const kind = { typed: 'typed', image: 'imageText', audio: 'audioText' }[app.work.origin];
  if (!(await stepReady('translation', kind))) {
    return;
  }
  app.tab = 'translation';
  const service = serviceOf('translation');
  if (!(await run('translation', service ? `Translating online with ${SERVICES[service]}…` : 'Translating…', 1.6))) {
    return;
  }
  takeTranslation(service);
  render();
}

function takeTranslation(service) {
  const from = sourceLanguage();
  const steps = service ? [] : route(from, app.target);
  const via = viaOf(steps);
  if (app.work.origin === 'typed') {
    Object.assign(app.work, { lang: from, detected: app.lang === '' });
  }
  app.work.translation = {
    of: textNow(),
    to: app.target,
    text: translated(textNow(), app.target),
    by: service
      ? `Translated online by ${SERVICES[service]}${modelName('translation', service)}: the text was sent there.`
      : `Translated on this device${via.length > 0 ? `, via ${via.join(' and ')}` : ''}.`,
    experimental: steps.some((id) => EXPERIMENTAL.includes(id)),
  };
}

async function recognizeAndTranslate() {
  // A reading that looks wrong is not translated by itself, as today.
  if ((await recognize()) && !app.work.doubtful) {
    await translate();
  }
}

/** Translates the sample sentences; any other sentence is shown in ‹ ›, so that it is clear where it went. */
function translated(text, to) {
  const column = { de: 1, ru: 2, he: 3 }[to];
  const sentence = (part) => {
    const trimmed = part.trim();
    const known = SENTENCES.find(([source]) => source === trimmed);
    return known && column ? known[column] : trimmed === '' ? '' : `‹${trimmed}›`;
  };
  const line = (whole) => (SENTENCES.some(([source]) => source === whole.trim()) ? [whole] : (whole.match(/[^.!?]+[.!?]*\s*/g) ?? [])).map(sentence).join(' ');
  return text.split('\n').map(line).join('\n');
}

// ---- The text ----

/** Typing without a pause is one step of Undo. */
const TYPING_PAUSE = 700;

const snapshot = () => ({ ...app.work, read: { ...app.work.read }, edited: { ...app.work.edited } });

function remember(typing = false) {
  const now = Date.now();
  if (!typing || now - (app.typedAt ?? 0) > TYPING_PAUSE || app.past.length === 0) {
    app.past.push(snapshot());
  }
  app.typedAt = typing ? now : 0;
  app.future = [];
}

function step(from, to) {
  const before = from.pop();
  to.push(snapshot());
  // A translation made since then stays; one that "Clear" took away comes back.
  app.work = { ...before, translation: app.work.translation ?? before.translation };
  app.typedAt = 0;
  // A notice's own Undo would now undo something else.
  app.notice = null;
}

const undoEdit = () => step(app.past, app.future);
const redoEdit = () => step(app.future, app.past);

function editText(value) {
  remember(true);
  app.work.edited[app.work.variant] = value;
  if (value === '' && app.work.origin !== 'typed') {
    // An emptied pane is a new start: what is typed or pasted next is the user's own text and has its own consent.
    const { translation } = app.work;
    app.work = { ...freshWork(), translation };
  }
}

function restoreText() {
  remember();
  app.work.edited = { ...app.work.read };
  notify('Your changes are undone.', undoEdit);
}

function clearText() {
  remember();
  app.work = freshWork();
  notify('Text and translation are cleared.', undoEdit);
}

// ---- Files and settings ----

async function pickFile() {
  if (app.kind === 'audio') {
    return useFile('voice');
  }
  const choice = await ask({ title: 'Choose a sample image', body: ['In the app this is the system\'s file dialog.'], list: ['letter', 'notice'] });
  if (choice) {
    useFile(choice);
  }
}

function useFile(id) {
  app.files[FILES[id].kind] = id;
  app.view2 = { zoom: 1, x: 0, y: 0, turn: 0 };
  app.player = { at: 0, playing: false };
  render();
}

function openSettings(page) {
  app.settingsOpen = true;
  app.page = page ?? (app.view === 'pc' ? 'general' : null);
  render();
}

async function removeKey(service) {
  const choice = await ask({
    title: 'Remove the API key?',
    body: [`The key for ${SERVICES[service]} is deleted from this device, for every step that uses ${SERVICES[service]}.`],
    ok: ['remove', 'Remove'],
  });
  if (choice === 'remove') {
    app.settings.keys.delete(service);
    render();
  }
}

async function removePack(pack) {
  const choice = await ask({
    title: `Remove "${pack.name}"?`,
    body: [`The model is deleted from this device and ${pack.size} are freed. It can be downloaded again here.`],
    ok: ['remove', 'Remove'],
  });
  if (choice === 'remove') {
    app.settings.installed.delete(pack.id);
    render();
  }
}

// ---- The states the review bar jumps to ----

function showScene(name) {
  app.running?.finish(false);
  reset();
  const { settings } = app;
  const read = (id, service = '') => {
    app.kind = FILES[id].kind;
    app.files[app.kind] = id;
    takeText(id, service);
  };
  const online = () => {
    settings.reading.service = 'claude';
    settings.consents.add('image:claude');
    settings.correct = true;
  };
  const scenes = {
    empty: () => {},
    read: () => {
      read('letter');
      takeTranslation('');
    },
    outdated: () => {
      read('letter');
      takeTranslation('');
      app.work.edited.written = app.work.read.written.replace('stoue', 'stove');
      app.tab = 'translation';
    },
    corrected: () => {
      online();
      read('letter', 'claude');
      takeTranslation('');
      app.tab = 'text';
    },
    doubtful: () => {
      read('notice');
      app.tab = 'text';
    },
    audio: () => {
      app.kind = 'audio';
      app.files.audio = 'voice';
    },
    typed: () => {
      app.work.edited.written = TYPED_SAMPLE;
      settings.translation.service = 'claude';
      app.tab = 'text';
    },
    hebrew: () => {
      app.target = 'he';
      ['en-ru', 'ru-he'].forEach((id) => settings.installed.add(id));
      read('letter');
      takeTranslation('');
      app.tab = 'translation';
    },
  };
  app.scene = scenes[name] ? name : 'read';
  scenes[app.scene]();
  app.page = app.view === 'pc' ? 'general' : null;
}
