// State of the batch in the M13 mock-up: the list, the questions before the start, the run and the results.
// Uses `app`, the questions and the timers of the M11 mock-up.
'use strict';

const UNFINISHED = ['waiting', 'running'];

function freshBatch() {
  return {
    open: false,
    entries: [],
    /** The files chosen in the list, to move or remove together; `anchor` is where Shift+click starts. */
    selected: new Set(),
    anchor: null,
    folder: '',
    joined: false,
    joinedName: 'book',
    /** The names of the joined text and its translation, once they are written. */
    joinedSaved: [],
    filter: 'all',
    /** How the last run ended: null, 'finished', 'cancelled' or 'paused' (with `reason`). */
    ended: null,
    reason: '',
    /** What the user agreed to at the last start; the same is not asked again by "Continue". */
    agreed: '',
    folderFiles: new Set(IN_FOLDER),
    /** Stops the run before this file, once: stands in for a fault that would hit every file. */
    faultAt: null,
  };
}

const freshEntry = (id) => ({ id, state: 'waiting', reason: '', note: '', saved: [], tries: 0, readBy: '', corrected: false, translatedBy: '', to: '', translated: false });

// ---- What the screen asks about the batch ----

const fileOf = (entry) => FILES[entry.id];
const inState = (...states) => app.batch.entries.filter((entry) => states.includes(entry.state));
const isBegun = () => app.batch.entries.some((entry) => !UNFINISHED.includes(entry.state));
const hasText = (entry) => ['done', 'doubtful', 'untranslated'].includes(entry.state);
const countOf = (kind, entries = inState('waiting')) => entries.filter((entry) => fileOf(entry).kind === kind).length;
const counted = (count, one, many = `${one}s`) => `${count} ${count === 1 ? one : many}`;
/** A joined file has one kind of result: what would change that is fixed until "Do all again". */
const isFixed = () => app.batch.joined && isBegun();

/** The services that get something from [entries], the files of the next run. */
function servicesInUse(entries) {
  const used = [countOf('image', entries) && serviceOf('reading'), countOf('audio', entries) && serviceOf('speech'), app.target && serviceOf('translation')];
  return [...new Set(used.filter(Boolean))];
}

/** Models known to be missing before the start. With "Auto-detect" those of the translation are known only afterwards. */
function packsBeforeStart(entries) {
  const missing = (packs) => packs.filter((pack) => !app.settings.installed.has(pack.id));
  const packs = [];
  if (countOf('image', entries) && !serviceOf('reading') && app.lang) {
    packs.push(...missing(READING_PACKS.filter((pack) => pack.reads.includes(app.lang))));
  }
  if (countOf('audio', entries) && !serviceOf('speech') && missing(SPEECH_PACKS).length === SPEECH_PACKS.length) {
    packs.push(SPEECH_PACKS[1]);
  }
  if (app.target && app.lang && !serviceOf('translation')) {
    packs.push(...missing(packsOfRoute(app.lang, app.target)));
  }
  return packs;
}

function packsOfRoute(from, to) {
  const steps = route(from, to);
  return TRANSLATION_PACKS.filter((pack) => steps.includes(pack.id));
}

function packsForUntranslated() {
  const needed = inState('untranslated').flatMap((entry) => packsOfRoute(fileOf(entry).lang, entry.to));
  return [...new Set(needed)].filter((pack) => !app.settings.installed.has(pack.id));
}

// ---- The list ----

const byName = new Intl.Collator(undefined, { numeric: true, sensitivity: 'base' });

/** New files come after the others, in order by name; the order made by hand stays. */
function addFiles(ids) {
  const { batch } = app;
  const known = new Set(batch.entries.map((entry) => entry.id));
  const added = ids.filter((id) => !known.has(id)).sort((a, b) => byName.compare(FILES[a].name, FILES[b].name));
  batch.entries.push(...added.map(freshEntry));
  batch.ended = null;
  batch.filter = 'all';
  return added.length;
}

const isShown = (entry) => app.batch.filter === 'all' || entry.state === app.batch.filter;
/** With a filter on, the neighbours of a file are hidden, so nothing is moved then. */
const canMove = () => !app.running && app.batch.filter === 'all';

/** What a button or a drag on file [id] is about: all selected files when it is one of them. */
const withSelected = (id) => (app.batch.selected.has(id) ? new Set(app.batch.selected) : new Set([id]));

/** Moves the files [ids] by one place; those that have reached the end stay there. */
function moveByOne(ids, step) {
  const { entries } = app.batch;
  const order = step < 0 ? [...entries.keys()] : [...entries.keys()].reverse();
  for (const at of order) {
    const neighbour = entries[at + step];
    if (ids.has(entries[at].id) && neighbour && !ids.has(neighbour.id)) {
      [entries[at], entries[at + step]] = [neighbour, entries[at]];
    }
  }
}

/** Puts the files [ids] together before or after the file [target]; dropped on one of themselves they stay. */
function moveBeside(ids, target, after) {
  const { batch } = app;
  if (ids.has(target)) {
    return;
  }
  const moved = batch.entries.filter((entry) => ids.has(entry.id));
  const others = batch.entries.filter((entry) => !ids.has(entry.id));
  others.splice(others.findIndex((entry) => entry.id === target) + (after ? 1 : 0), 0, ...moved);
  batch.entries = others;
}

/** A click selects one file, with Ctrl (or on its box) it adds or takes away, with Shift it selects up to there. */
function selectEntry(id, { add, range }) {
  const { batch } = app;
  const shown = batch.entries.filter(isShown).map((entry) => entry.id);
  if (range && shown.includes(batch.anchor)) {
    const [from, to] = [shown.indexOf(batch.anchor), shown.indexOf(id)].sort((a, b) => a - b);
    batch.selected = new Set(shown.slice(from, to + 1));
    return;
  }
  batch.anchor = id;
  if (!add) {
    batch.selected = new Set([id]);
  } else if (!batch.selected.delete(id)) {
    batch.selected.add(id);
  }
}

function selectShown() {
  app.batch.selected = new Set(app.batch.entries.filter(isShown).map((entry) => entry.id));
}

function clearSelection() {
  Object.assign(app.batch, { selected: new Set(), anchor: null });
}

function removeEntries(ids) {
  const { batch } = app;
  batch.entries = batch.entries.filter((entry) => !ids.has(entry.id));
  ids.forEach((id) => batch.selected.delete(id));
}

/** One file goes at once, several only after a question. */
async function removeSelected() {
  const ids = new Set(app.batch.selected);
  if (ids.size > 1 && !(await removalAgreed(`Take ${ids.size} files off the list?`, ['remove', 'Remove']))) {
    return;
  }
  removeEntries(ids);
  render();
}

async function emptyList() {
  const { batch } = app;
  if (!(await removalAgreed(`Empty the list of ${counted(batch.entries.length, 'file')}?`, ['empty', 'Empty the list']))) {
    return;
  }
  app.batch = { ...freshBatch(), open: true, folder: batch.folder, folderFiles: batch.folderFiles, joined: batch.joined };
  render();
}

async function removalAgreed(title, ok) {
  const body = ['The files themselves and the texts that are saved already stay where they are.'];
  if (inState('waiting').length > 0 && isBegun()) {
    body.unshift(`${counted(inState('waiting').length, 'file')} in the list ${inState('waiting').length === 1 ? 'is' : 'are'} not done yet.`);
  }
  return (await ask({ title, body, ok })) !== '';
}

function sortByName() {
  app.batch.entries.sort((a, b) => byName.compare(fileOf(a).name, fileOf(b).name));
}

function doAllAgain() {
  const { batch } = app;
  batch.entries = batch.entries.map((entry) => ({ ...freshEntry(entry.id), tries: entry.tries }));
  Object.assign(batch, { ended: null, filter: 'all', joinedSaved: [], agreed: '' });
  clearSelection();
}

// ---- The questions before the start ----

async function folderReady() {
  return app.batch.folder !== '' || chooseFolder();
}

async function chooseFolder() {
  const choice = await ask({
    title: 'Choose the folder for the results',
    body: ['In the app this is the system\'s folder dialog. It opens at the start when no folder is chosen yet.'],
    ok: ['choose', 'Choose a sample folder'],
  });
  if (!choice) {
    return false;
  }
  const { batch } = app;
  batch.folder = batch.folder === RESULT_FOLDER ? OTHER_FOLDER : RESULT_FOLDER;
  batch.folderFiles = new Set(batch.folder === RESULT_FOLDER ? IN_FOLDER : []);
  render();
  return true;
}

async function servicesReady(entries) {
  for (const service of servicesInUse(entries)) {
    if (!(await keyReady(service)) || !(await serviceAgreed(service))) {
      return false;
    }
  }
  return true;
}

/** One consent for each service, for everything it can get (decision 0060); shortened here. */
async function serviceAgreed(service) {
  const ids = Object.keys(CONSENTS).map((kind) => `${kind}:${service}`);
  if (ids.every((id) => app.settings.consents.has(id))) {
    return true;
  }
  const uses = Object.values(STEPS).map((step) => step.services[service]).filter(Boolean);
  const choice = await ask({
    title: `Send your data to ${SERVICES[service]}?`,
    body: [...uses.map((texts) => texts.use), 'You are asked once for each service, as in the studio. You can withdraw this in Settings, "API keys".'],
    small: `Terms: ${uses[0].terms}`,
    ok: ['send', 'Agree'],
  });
  if (choice !== 'send') {
    return false;
  }
  ids.forEach((id) => app.settings.consents.add(id));
  return true;
}

/** What the start will do, a sentence for each step. */
function planOfRun(entries) {
  const images = countOf('image', entries);
  const audio = countOf('audio', entries);
  const place = (step, online, here) => (serviceOf(step) ? online(SERVICES[serviceOf(step)]) : here);
  const lines = [];
  if (images) {
    lines.push(`${counted(images, 'image')}: ${place('reading', (name) => `sent to ${name} and read there.`, 'read on this device.')}`);
  }
  if (audio) {
    lines.push(`${counted(audio, 'audio file')}: ${place('speech', (name) => `sent to ${name} and written down there.`, 'written down on this device.')}`);
  }
  if (app.target) {
    const into = `translated into ${LANGUAGES[app.target]}`;
    lines.push(`The texts of ${counted(images + audio, 'file')}: ${place('translation', (name) => `sent to ${name} and ${into} there.`, `${into} on this device.`)}`);
  }
  return lines;
}

/** The choices an answer to the start question counts for. */
const choicesNow = () => JSON.stringify([app.target, app.settings.reading, app.settings.speech, app.settings.translation]);

/** Asked only when something is sent or downloaded: a run that stays on the device starts at once. */
async function startAgreed(entries) {
  const { batch } = app;
  const packs = packsBeforeStart(entries);
  const services = servicesInUse(entries);
  const choices = choicesNow();
  if (packs.length === 0 && (services.length === 0 || batch.agreed === choices)) {
    return true;
  }
  const body = planOfRun(entries);
  if (packs.length > 0) {
    body.push(`Downloaded first, once: ${packs.map((pack) => `${pack.name} (${pack.size})`).join(', ')}.`);
  }
  if (services.length > 0) {
    body.push(`${services.map((service) => SERVICES[service]).join(' and ')} ${services.length === 1 ? 'bills' : 'bill'} your own API key for this.`);
  }
  const choice = await ask({
    title: `Start with ${counted(entries.length, 'file')}?`,
    body,
    small: `Results go to ${batch.folder}.`,
    ok: ['start', packs.length > 0 ? 'Download and start' : 'Start'],
  });
  if (choice !== 'start' || !(await downloaded(packs))) {
    return false;
  }
  batch.agreed = choices;
  return true;
}

async function downloaded(packs) {
  if (packs.length === 0) {
    return true;
  }
  const done = await run('batch', 'Downloading the models…', 2);
  if (done) {
    packs.forEach((pack) => app.settings.installed.add(pack.id));
  }
  return done;
}

// ---- The run ----

/** Runs [entries]: all that wait, or the failed ones that are tried again. */
async function startBatch(entries) {
  if (app.running || entries.length === 0) {
    return;
  }
  if ((await folderReady()) && (await servicesReady(entries)) && (await startAgreed(entries))) {
    await workThrough(app.batch, entries);
  }
}

async function workThrough(batch, entries) {
  clearSelection();
  Object.assign(batch, { ended: null, filter: 'all' });
  for (const entry of entries) {
    if (batch.faultAt === entry.id) {
      batch.faultAt = null;
      pause(batch, `${SERVICES[servicesInUse(entries)[0]] ?? 'The service'} takes no more requests: there is no credit left on your account. Top it up, or choose another way to read, then continue.`);
      return;
    }
    if (!(await workOn(entry))) {
      entry.state = 'waiting';
      batch.ended = 'cancelled';
      render();
      return;
    }
    finishEntry(entry);
  }
  batch.ended = inState('waiting').length > 0 ? null : 'finished';
  render();
  if (packsForUntranslated().length > 0) {
    await translateTheRest();
  }
}

function pause(batch, reason) {
  Object.assign(batch, { ended: 'paused', reason });
  render();
}

function workOn(entry) {
  entry.state = 'running';
  const file = fileOf(entry);
  const { entries } = app.batch;
  const work = run('batch', `File ${entries.indexOf(entry) + 1} of ${entries.length}: ${file.name}`, file.kind === 'audio' ? 3.5 : 1.4);
  document.getElementById(`entry-${entry.id}`)?.scrollIntoView({ block: 'nearest' });
  return work;
}

/** Puts the result of [entry] into the list and into the folder. */
function finishEntry(entry) {
  const file = fileOf(entry);
  const readBy = serviceOf(file.kind === 'audio' ? 'speech' : 'reading');
  entry.tries += 1;
  Object.assign(entry, { reason: '', note: '', readBy, corrected: Boolean(readBy) && app.settings.correct, translatedBy: '', to: app.target, translated: false });
  if (file.fails && !(file.once && entry.tries > 1)) {
    Object.assign(entry, { state: 'failed', reason: file.fails });
  } else if (file.doubtful && !readBy) {
    entry.state = 'doubtful';
    entry.note = app.target ? 'The text looks wrong; it is saved, but not translated.' : 'The text looks wrong; it is saved.';
  } else {
    translateEntry(entry);
  }
  saveEntry(entry);
}

function translateEntry(entry) {
  const { lang } = fileOf(entry);
  entry.state = 'done';
  if (!entry.to) {
    return;
  }
  if (lang === entry.to) {
    entry.note = `Already in ${LANGUAGES[lang]}, not translated.`;
    return;
  }
  const service = serviceOf('translation');
  const packs = packsOfRoute(lang, entry.to);
  const missing = packs.filter((pack) => !app.settings.installed.has(pack.id));
  if (service || (packs.length > 0 && missing.length === 0)) {
    Object.assign(entry, { translated: true, translatedBy: service });
    return;
  }
  entry.state = 'untranslated';
  const pair = `${LANGUAGES[lang]} to ${LANGUAGES[entry.to]}`;
  entry.note = packs.length === 0 ? `This device cannot translate ${pair}.` : `The model for ${pair} is missing.`;
}

/** Asked once at the end of a run; afterwards a line above the list keeps the offer. */
async function translateTheRest() {
  const packs = packsForUntranslated();
  const waiting = inState('untranslated').filter((entry) => packsOfRoute(fileOf(entry).lang, entry.to).length > 0);
  const choice = await ask({
    title: `Translate ${counted(waiting.length, 'more file')}?`,
    body: [
      `${waiting.map((entry) => fileOf(entry).name).join(', ')}: the text is saved, but a model for its language is missing.`,
      `Downloaded once: ${packs.map((pack) => `${pack.name} (${pack.size})`).join(', ')}.`,
    ],
    ok: ['download', 'Download and translate'],
    close: 'Not now',
  });
  if (choice !== 'download' || !(await downloaded(packs))) {
    return;
  }
  waiting.forEach((entry) => {
    entry.note = '';
    translateEntry(entry);
    saveEntry(entry);
  });
  render();
}

// ---- The results in the folder ----

/** The names of a text and its translation: they share a number when one of them is taken. */
function freeNames(base, translated) {
  const { folderFiles } = app.batch;
  const names = (number) => {
    const name = number === 1 ? base : `${base} (${number})`;
    return [`${name}.txt`, ...(translated ? [`${name}.${app.target}.txt`] : [])];
  };
  let number = 1;
  while (names(number).some((name) => folderFiles.has(name))) {
    number += 1;
  }
  return names(number);
}

function saveEntry(entry) {
  const { batch } = app;
  if (batch.joined) {
    if (batch.joinedSaved.length === 0) {
      batch.joinedSaved = freeNames(batch.joinedName.trim() || 'texts', app.target !== '');
      batch.joinedSaved.forEach((name) => batch.folderFiles.add(name));
    }
    return;
  }
  if (!hasText(entry)) {
    return;
  }
  if (entry.saved.length === 0) {
    entry.saved = freeNames(fileOf(entry).name.replace(/\.[^.]+$/, ''), entry.translated);
  } else if (entry.translated && entry.saved.length === 1) {
    entry.saved.push(entry.saved[0].replace(/\.txt$/, `.${entry.to}.txt`));
  }
  entry.saved.forEach((name) => batch.folderFiles.add(name));
}

function textOfEntry(entry) {
  const file = fileOf(entry);
  return (entry.corrected && file.corrected) || (entry.readBy && file.online) || file.device;
}

/** The joined text, or its translation: the files in the order of the list, a blank line between them. */
function joinedText(translation) {
  const part = (entry) => {
    const { name } = fileOf(entry);
    if (!hasText(entry)) {
      return `[${name}: not recognized]`;
    }
    if (!translation || fileOf(entry).lang === entry.to) {
      return textOfEntry(entry);
    }
    return entry.translated ? translated(textOfEntry(entry), entry.to) : `[${name}: not translated]`;
  };
  return app.batch.entries.filter((entry) => !UNFINISHED.includes(entry.state)).map(part).join('\n\n');
}

function showFolder() {
  const { batch } = app;
  const names = [...batch.folderFiles].sort(byName.compare);
  const joined = batch.joinedSaved.map((name, index) => ({ name, text: joinedText(index === 1) }));
  return ask({
    title: batch.folder,
    body: ['In the app this opens the folder in the file manager. It holds now:'],
    names,
    contents: joined,
    close: 'Close',
  });
}

// ---- A result in the studio ----

async function openEntry(id) {
  const entry = app.batch.entries.find((one) => one.id === id);
  const file = fileOf(entry);
  if (!(await mayReplaceText(file))) {
    return;
  }
  app.kind = file.kind;
  useFile(id);
  takeText(id, entry.readBy);
  app.work.translation = null;
  if (entry.translated) {
    takeTranslation(entry.translatedBy);
  }
  app.batch.open = false;
  render();
}
