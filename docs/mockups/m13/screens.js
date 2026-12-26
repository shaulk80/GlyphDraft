// The batch screen of the M13 mock-up as HTML strings, and its place in the window, the studio and the menus of M11.
'use strict';

Object.assign(ICONS, {
  files: '<path d="M8 7.500V4.500a1 1 0 011-1h7l4 4v9a1 1 0 01-1 1h-3"/><path d="M4 8.500a1 1 0 011-1h7l4 4v8a1 1 0 01-1 1H5a1 1 0 01-1-1z"/>',
  folder: '<path d="M3.500 18.500v-13h6l2 2.500h9v10.500z"/>',
  again: '<path d="M4.500 12a7.500 7.500 0 107.500-7.500c-2.500 0-4.500 1-6 3M5.500 3.500v4h4"/>',
  start: '<path d="M8 5l11 7-11 7z"/>',
});

/** Tag and filter of each state. "Waiting" and "running" have no filter: they are seen in the order of the list. */
const STATES = {
  waiting: { label: 'Waiting', tag: '' },
  running: { label: 'Running', tag: 'strong' },
  done: { label: 'Done', tag: 'good' },
  doubtful: { label: 'Doubtful', tag: 'warn' },
  untranslated: { label: 'Not translated', tag: 'warn' },
  failed: { label: 'Failed', tag: 'bad' },
};
const FILTERS = ['done', 'doubtful', 'untranslated', 'failed'];

function batchScreen() {
  return `${batchActions()}<div class="batch">
    <section class="pane scrolls" id="batchOptions" aria-label="Options">${batchOptions()}</section>
    <section class="pane" aria-label="Files">${listHead()}${batchNotes()}${fileList()}</section>
  </div>`;
}

// ---- The row of actions ----

function batchActions() {
  const waiting = inState('waiting').length;
  const failed = inState('failed').length;
  const label = `${isBegun() && waiting > 0 ? 'Continue' : 'Start'}${waiting > 0 ? ` (${counted(waiting, 'file')})` : ''}`;
  const steps = app.running
    ? `<span class="busy">${button('Cancel', 'cancel', { kind: 'outlined', icons: ['stop'], id: 'cancel', title: 'Cancel: what is done is kept (Esc)' })}<span class="label">${esc(progressLabel())}</span></span>`
    : button(label, 'startBatch', { kind: 'main', icons: ['start'], off: waiting === 0, title: `${label} (F5)` }) +
      (failed > 0 && waiting === 0 ? button(`Try again (${failed} failed)`, 'retryAll', { kind: 'outlined', icons: ['again'] }) : '');
  return `<div class="actions">${button('Back', 'closeBatch', { kind: 'outlined', icons: ['back'], title: 'Back to the studio; the list and a run stay' })}<h2>Batch processing</h2>${steps}<span class="gap"></span>${button('Settings', 'settings', { icons: ['gear'], off: app.running })}</div>`;
}

// ---- Options ----

const group = (title, content, off = false) => `<fieldset class="group"${off ? ' disabled' : ''}><legend>${title}</legend>${content}</fieldset>`;

function batchOptions() {
  const { entries } = app.batch;
  const some = (kind) => entries.length === 0 || countOf(kind, entries) > 0;
  const online = some('image') && serviceOf('reading');
  const correction = `<label class="switch"><input type="checkbox" id="correct" data-change="correct"${app.settings.correct ? ' checked' : ''}><span>Correct the writer's mistakes<small>The corrected text is saved; "Open" also shows it as written.</small></span></label>`;
  const ways =
    (some('image') ? select('reading', 'Read images with', serviceOf('reading'), serviceOptions('reading')) : '') +
    (some('audio') ? select('speech', 'Write audio down with', serviceOf('speech'), serviceOptions('speech')) : '') +
    (app.target ? select('translation', 'Translate with', serviceOf('translation'), serviceOptions('translation')) : '') +
    (online ? correction : '');
  return `<h2>For all files</h2>
    ${group('Languages', select('lang', 'Language of the text or speech', app.lang, languageOptions()) + targetSelect(), app.running)}
    ${group('Done with', ways + batchPlaceNote(), app.running)}
    ${group('Results', resultOptions(), app.running)}`;
}

/** The studio's list depends on the text it shows; here only the chosen language counts. */
function targetSelect() {
  const { work } = app;
  app.work = freshWork();
  const field = select('target', 'Translate into', app.target, targetOptions());
  app.work = work;
  return isFixed() ? `<fieldset class="bare" disabled>${field}</fieldset>` : field;
}

function resultOptions() {
  const { folder, joined, joinedName } = app.batch;
  const where = folder ? `<span class="path" title="${esc(folder)}">${esc(folder)}</span>` : '<span class="path none">No folder chosen yet</span>';
  const name = `<label class="field" for="joinedName"><span>Name of the joined file</span><input id="joinedName" value="${esc(joinedName)}"></label>`;
  const kind = radios('joined', joined ? 'joined' : 'separate', [
    ['separate', 'A text file for each file', resultExample(false)],
    ['joined', 'One joined file', 'In the order of the list.'],
  ]);
  const fixed = isFixed() ? '<p class="small">Fixed while this joined file is being made. "Do all again" starts a new one.</p>' : '';
  return `<div class="folder"><span class="small">Folder</span><div class="row">${where}${button('Choose…', 'folder', { kind: 'outlined', icons: ['folder'] })}</div></div>
    <fieldset class="bare"${isFixed() ? ' disabled' : ''}>${kind}${joined ? name : ''}</fieldset>${joined ? `<p class="small" id="example">${esc(resultExample(true))}</p>` : ''}${fixed}`;
}

function resultExample(joined) {
  const { entries, joinedName } = app.batch;
  const base = joined ? joinedName.trim() || 'texts' : (entries[0] ? fileOf(entries[0]).name : 'scan.jpg').replace(/\.[^.]+$/, '');
  return app.target ? `${base}.txt and ${base}.${app.target}.txt` : `${base}.txt`;
}

function batchPlaceNote() {
  const files = inState('waiting', 'running');
  const goes = (step, what) => (serviceOf(step) ? [`${what} to ${SERVICES[serviceOf(step)]}`] : []);
  const images = countOf('image', files);
  const audio = countOf('audio', files);
  const leaving = [
    ...(images ? goes('reading', counted(images, 'image')) : []),
    ...(audio ? goes('speech', counted(audio, 'audio file')) : []),
    ...(app.target && files.length > 0 ? goes('translation', `the texts of ${counted(files.length, 'file')}`) : []),
  ];
  return leaving.length === 0 ? '<p class="small">Everything stays on this device.</p>' : `<p class="hint">Leaves this device: ${esc(leaving.join(', '))}.</p>`;
}

// ---- The list ----

function listHead() {
  const { entries, selected } = app.batch;
  const off = app.running;
  const sort = entries.length > 1 ? button('Sort by name', 'sortFiles', { off }) : '';
  const clear = entries.length > 0 ? button('Empty the list', 'emptyList', { icons: ['clear'], off, title: 'Empty the list; the results stay in the folder' }) : '';
  const count = entries.length > 0 ? `${selectAllBox()}<span class="tag${selected.size > 0 ? ' strong' : ''}">${selected.size > 0 ? `${selected.size} selected` : entries.length}</span>` : '';
  const acts = selected.size > 0 ? selectionButtons() : sort + clear;
  return `<div class="head"><h2>Files</h2>${count}<span class="gap"></span><div class="acts">${acts}</div>${button('Add files…', 'addFiles', { kind: 'outlined', icons: ['open'], off })}</div>`;
}

function selectAllBox() {
  const { entries, selected } = app.batch;
  const all = entries.filter(isShown).every((entry) => selected.has(entry.id));
  return `<input type="checkbox" class="pick" id="pickAll" data-pick="all"${all ? ' checked' : ''}${app.running ? ' disabled' : ''} title="Select all files (Ctrl+A)" aria-label="Select all files">`;
}

/** While files are selected these take the place of the buttons for the whole list. */
function selectionButtons() {
  const off = !canMove();
  return (
    button('Up', 'moveSelected', { arg: '-1', icons: ['up'], off, title: moveTitle('Move the selected files up (Alt+Up)') }) +
    button('Down', 'moveSelected', { arg: '1', icons: ['down'], off, title: moveTitle('Move the selected files down (Alt+Down)') }) +
    button('Remove', 'removeSelected', { icons: ['stop'], title: 'Take the selected files off the list (Del)' })
  );
}

const moveTitle = (title) => (app.batch.filter === 'all' ? title : 'Show all files to move them');

/** What the last run left to say, and the filter by state. */
function batchNotes() {
  const { batch } = app;
  const parts = [];
  if (batch.ended === 'paused') {
    parts.push(`<div class="hint" role="alert"><p><strong>Paused.</strong> ${esc(batch.reason)}</p></div>`);
  }
  if (!app.running && isBegun()) {
    parts.push(`<div class="summary"><p role="status">${esc(summaryOfRun())}</p>${button('Do all again', 'allAgain')}${button('Open the folder', 'showFolder', { kind: 'outlined', icons: ['folder'] })}</div>`);
  }
  if (!app.running && packsForUntranslated().length > 0) {
    const count = counted(inState('untranslated').length, 'file');
    parts.push(`<div class="hint line"><p>${count} not translated: a language model is missing.</p>${button('Download…', 'translateRest', { kind: 'outlined', icons: ['save'] })}</div>`);
  }
  parts.push(filters());
  return parts.join('');
}

function summaryOfRun() {
  const { batch } = app;
  const saved = batch.entries.filter(hasText).length;
  const waiting = inState('waiting').length;
  const start = { finished: 'Finished', cancelled: 'Cancelled' }[batch.ended];
  const where = batch.joined ? `${counted(saved, 'text')} in ${batch.joinedSaved.join(' and ')}` : `${counted(saved, 'text')} saved in ${batch.folder}`;
  return `${start ? `${start}: ` : ''}${where}${waiting > 0 ? `, ${counted(waiting, 'file')} still to do` : ''}.`;
}

function filters() {
  const { batch } = app;
  const present = FILTERS.filter((state) => inState(state).length > 0);
  if (!isBegun() || present.length === 0) {
    return '';
  }
  const items = [['all', `All ${batch.entries.length}`], ...present.map((state) => [state, `${STATES[state].label} ${inState(state).length}`])];
  return `<div class="chips" role="group" aria-label="Show">${items.map(([id, label]) => `<button type="button" class="chip" data-act="filter" data-arg="${id}" aria-pressed="${batch.filter === id}">${label}</button>`).join('')}</div>`;
}

function fileList() {
  const { entries } = app.batch;
  if (entries.length === 0) {
    return '<div class="preview empty"><p>Drop images and audio files here, or add them.</p><p class="small">They are worked on one after another. Each text is saved at once in a folder that you choose.</p></div>';
  }
  const rows = entries.map((entry, index) => (isShown(entry) ? fileRow(entry, index) : ''));
  return `<ol class="files" id="batchList">${rows.join('')}</ol>`;
}

function fileRow(entry, index) {
  const file = fileOf(entry);
  const { label, tag } = STATES[entry.state];
  const selected = app.batch.selected.has(entry.id);
  return `<li class="file is-${entry.state}${selected ? ' selected' : ''}" id="entry-${entry.id}" data-entry="${entry.id}"${canMove() ? ' draggable="true"' : ''}>
    <input type="checkbox" class="pick" id="pick-${entry.id}" data-pick="one"${selected ? ' checked' : ''}${app.running ? ' disabled' : ''} aria-label="Select ${esc(file.name)}">
    <span class="number">${canMove() ? '<b aria-hidden="true">⠿</b>' : ''}${index + 1}</span>${icon(file.kind)}
    <span class="what"><strong dir="auto">${esc(file.name)}</strong>${rowDetail(entry)}</span>
    <span class="tag ${tag}">${label}</span>
    <span class="acts">${rowButtons(entry, index)}</span>
  </li>`;
}

function rowDetail(entry) {
  const file = fileOf(entry);
  if (entry.state === 'running') {
    const service = serviceOf(file.kind === 'audio' ? 'speech' : 'reading');
    const doing = file.kind === 'audio' ? 'Writing down the speech' : 'Reading the text';
    return `<small>${doing}${service ? ` with ${SERVICES[service]}` : ''}…</small><span class="progress"><span class="bar"><i style="width:${(app.running?.progress ?? 0) * 100}%"></i></span></span>`;
  }
  const saved = entry.state === 'failed' || entry.state === 'waiting' ? '' : entry.saved.join(', ');
  const text = [entry.reason, entry.note, saved].filter(Boolean).join(' ');
  return `<small>${esc(text || `${file.size}${file.kind === 'audio' ? `, ${clock(file.seconds)}` : ''}`)}</small>`;
}

function rowButtons(entry, index) {
  const { name } = fileOf(entry);
  const arg = entry.id;
  const parts = [];
  if (hasText(entry)) {
    parts.push(button('Open', 'openEntry', { arg, title: `Open ${name} in the studio` }));
  }
  if (entry.state === 'failed') {
    parts.push(button('Try again', 'retry', { arg, off: app.running, title: `Try ${name} again` }));
  }
  if (!app.running) {
    const what = app.batch.selected.has(arg) && app.batch.selected.size > 1 ? 'the selected files' : name;
    const last = index === app.batch.entries.length - 1;
    parts.push(button(icon('up'), 'moveUp', { kind: 'tool', arg, off: !canMove() || index === 0, title: moveTitle(`Move ${what} up`), id: `up-${arg}` }));
    parts.push(button(icon('down'), 'moveDown', { kind: 'tool', arg, off: !canMove() || last, title: moveTitle(`Move ${what} down`), id: `down-${arg}` }));
    parts.push(button(icon('stop'), 'removeFile', { kind: 'tool', arg, title: `Take ${name} off the list` }));
  }
  return parts.join('');
}

// ---- The window, the studio, the dialogs and the menus of M11 ----

const studioOfM11 = studio;
const previewOfM11 = preview;
const dialogOfM11 = dialogBox;
const windowOfM11 = pcWindow;

studio = () => (app.batch.open ? batchScreen() : studioBesideBatch());

/** While a run goes on the studio only shows: its steps are off, and one button leads back to the list. */
function studioBesideBatch() {
  const page = studioOfM11();
  const { batch } = app;
  if (batch.entries.length === 0) {
    return page;
  }
  const back = button('Back to the files', 'openBatch', { kind: 'outlined', icons: ['files'] });
  const label = app.running?.pane === 'batch' ? `<span class="label">${esc(progressLabel())}</span>` : '';
  const note = `<span class="busy">${back}${label}</span>`;
  if (label) {
    return page.replace(/<span class="busy">.*?<\/span><\/span>/s, note);
  }
  return app.running ? page : page.replace('<span class="gap"></span>', `${note}<span class="gap"></span>`);
}

preview = () => {
  const way = `<p>${button('Batch processing: many files at once', 'openBatch', { kind: 'link' })}</p>`;
  return currentFile() ? previewOfM11() : previewOfM11().replace(/<\/div>$/, `${way}</div>`);
};

/** `names` is a list of files, `contents` the text of some of them. */
dialogBox = (dialog) => {
  if (!dialog.names) {
    return dialogOfM11(dialog);
  }
  const names = `<ul class="names">${dialog.names.map((name) => `<li dir="auto">${esc(name)}</li>`).join('')}</ul>`;
  const contents = dialog.contents.map(({ name, text }) => `<h3>${esc(name)}</h3><pre class="area lines" tabindex="0">${esc(text)}</pre>`);
  return dialogOfM11(dialog).replace('</div><div class="row end">', () => `${names}${contents.join('')}</div><div class="row end">`);
};

const STUDIO_MENUS = { File: [...MENUS.File], Edit: MENUS.Edit, Action: MENUS.Action };
STUDIO_MENUS.File.splice(2, 0, { label: 'Batch processing…', act: 'openBatch', keys: 'Ctrl+B' });

const hasSelection = () => app.batch.selected.size > 0;

const BATCH_MENUS = {
  File: [
    { label: 'Add files…', act: 'addFiles', keys: 'Ctrl+O', on: whenIdle },
    { label: 'Choose the result folder…', act: 'folder', on: whenIdle },
    { label: 'Open the result folder', act: 'showFolder', on: isBegun },
    LINE,
    { label: 'Back to the studio', act: 'closeBatch', keys: 'Ctrl+B' },
    ...MENUS.File.slice(-4),
  ],
  Edit: [
    { label: 'Select all files', act: 'selectAll', keys: 'Ctrl+A', on: () => whenIdle() && app.batch.entries.length > 0, notInField: true },
    { label: 'Move the selected files up', act: 'moveSelected', arg: '-1', keys: 'Alt+Up', on: () => canMove() && hasSelection() },
    { label: 'Move the selected files down', act: 'moveSelected', arg: '1', keys: 'Alt+Down', on: () => canMove() && hasSelection() },
    { label: 'Sort by name', act: 'sortFiles', on: () => whenIdle() && app.batch.entries.length > 1 },
    LINE,
    { label: 'Take the selected files off the list', act: 'removeSelected', keys: 'Del', on: () => whenIdle() && hasSelection(), notInField: true },
    { label: 'Empty the list…', act: 'emptyList', on: () => whenIdle() && app.batch.entries.length > 0 },
  ],
  Action: [
    { label: 'Start or continue', act: 'startBatch', keys: 'F5', on: () => whenIdle() && inState('waiting').length > 0 },
    { label: 'Cancel', act: 'cancel', keys: 'Esc', on: () => app.running !== null },
    LINE,
    { label: 'Try the failed files again', act: 'retryAll', on: () => whenIdle() && inState('failed').length > 0 },
    { label: 'Do all again', act: 'allAgain', on: () => whenIdle() && isBegun() },
  ],
};

const keysOfM11 = pressedKeys;
const shortcutOfM11 = runShortcut;

pressedKeys = (event) => keysOfM11(event).replace('Arrow', '').replace('Delete', 'Del');

/** In the field for the name, Ctrl+A and Del belong to the field. */
runShortcut = (event) => {
  const item = menuItems().find((one) => one.keys === pressedKeys(event));
  return item?.notInField && event.target.matches('input:not([type="checkbox"], [type="radio"])') ? false : shortcutOfM11(event);
};

pcWindow = () => {
  Object.assign(MENUS, app.batch.open ? BATCH_MENUS : STUDIO_MENUS);
  return windowOfM11();
};
