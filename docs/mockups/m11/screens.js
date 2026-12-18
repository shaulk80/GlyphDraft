// The screens of the M11 mock-up as HTML strings. The panes are shared: the PC shows four at once, the phone one per tab.
'use strict';

const esc = (value) => String(value).replace(/[&<>"']/g, (c) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' })[c]);
const clock = (seconds) => `${Math.floor(seconds / 60)}:${String(Math.floor(seconds % 60)).padStart(2, '0')}`;
const isRtl = (text) => /^[^\p{L}]*[\u0590-\u05FF]/u.test(text);

function button(label, act, { kind = 'text', arg = '', off = false, title = '', id = '', icons = [] } = {}) {
  const pictures = icons.map(icon).join('');
  return `<button type="button" class="${kind}" data-act="${act}" data-arg="${esc(arg)}"${id ? ` id="${id}"` : ''}${off ? ' disabled' : ''}${title ? ` title="${esc(title)}" aria-label="${esc(title)}"` : ''}>${pictures}${label}</button>`;
}

const ICONS = {
  recognize: '<path d="M4 8V5a1 1 0 011-1h3M16 4h3a1 1 0 011 1v3M20 16v3a1 1 0 01-1 1h-3M8 20H5a1 1 0 01-1-1v-3M8 9.5h8M8 14.5h5"/>',
  translate: '<path d="M3 6h10M8 3.5V6M11 6c-1 4-4 7-7.500 8.500M5.500 9c1 2.500 3 4.500 5.500 5.500M12.500 20.500l4.250-10 4.250 10M14 17.200h5.500"/>',
  image: '<rect x="3.500" y="4.500" width="17" height="15" rx="1.500"/><circle cx="9" cy="10" r="1.600"/><path d="M4 17.500l5-4 3 2.500 3.500-4 4.500 5"/>',
  audio: '<path d="M4 10v4M8 6.500v11M12 4v16M16 7.500v9M20 10v4"/>',
  open: '<path d="M3.500 18.500v-13h6l2 2.500h8v3M3.500 18.500l3-7.500h15l-3 7.500z"/>',
  camera: '<path d="M4 7.500h3.500L9 5h6l1.500 2.500H20V19H4z"/><circle cx="12" cy="13" r="3.400"/>',
  copy: '<rect x="8.500" y="8.500" width="11.500" height="12" rx="1.500"/><path d="M15.500 8.500V4.500A1 1 0 0014.500 3.500H5a1 1 0 00-1 1V15a1 1 0 001 1h3.500"/>',
  save: '<path d="M12 4v11M7.500 11l4.500 4.500 4.500-4.500M4.500 16v3.500h15V16"/>',
  clear: '<path d="M4.500 6.500h15M9.500 6.500V4h5v2.500M6.500 6.500l1 13.500h9l1-13.500M10.200 10.500v6M13.800 10.500v6"/>',
  stop: '<path d="M6 6l12 12M18 6L6 18"/>',
  turn: '<path d="M19.500 12a7.500 7.500 0 11-2.500-5.600M19.500 3.500v4h-4"/>',
  language: '<circle cx="12" cy="12" r="8.500"/><path d="M3.500 12h17M12 3.500c5 5 5 12 0 17M12 3.500c-5 5-5 12 0 17"/>',
  gear: '<circle cx="12" cy="12" r="9" stroke-width="3.4" stroke-dasharray="3.4 3.67" stroke-linecap="butt"/><circle cx="12" cy="12" r="6.6"/><circle cx="12" cy="12" r="2.2"/>',
  back: '<path d="M19 12H5M11 6l-6 6 6 6"/>',
  play: '<path d="M8 5l11 7-11 7z" fill="currentColor"/>',
  pause: '<path d="M8 5v14M16 5v14" stroke-width="4"/>',
  next: '<path d="M9 6l6 6-6 6"/>',
  up: '<path d="M6 15l6-6 6 6"/>',
  down: '<path d="M6 9l6 6 6-6"/>',
};
const icon = (name) => `<svg viewBox="0 0 24 24" width="22" height="22" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">${ICONS[name]}</svg>`;

function select(id, label, value, options) {
  const items = options.map(([key, text, off]) => `<option value="${key}"${key === value ? ' selected' : ''}${off ? ' disabled' : ''}>${esc(text)}</option>`);
  return `<label class="field" for="${id}"><span>${esc(label)}</span><select id="${id}" data-change="${id}"${app.running ? ' disabled' : ''}>${items.join('')}</select></label>`;
}

const chips = (act, chosen, options) =>
  `<div class="chips">${options.map(([key, text, picture]) => `<button type="button" class="chip" data-act="${act}" data-arg="${key}" aria-pressed="${key === chosen}"${app.running ? ' disabled' : ''}>${picture ? icon(picture) : ''}${esc(text)}</button>`).join('')}</div>`;

function progress(pane) {
  if (app.running?.pane !== pane) {
    return '';
  }
  return `<div class="progress" role="status"><span class="label">${esc(progressLabel())}</span><div class="bar"><i style="width:${app.running.progress * 100}%"></i></div></div>`;
}

function progressLabel() {
  const { label, progress: part, pane } = app.running;
  const file = currentFile();
  if (app.kind === 'audio' && pane === 'text' && file && label.startsWith('Writing')) {
    return `${label}: ${clock(part * file.seconds)} of ${clock(file.seconds)}`;
  }
  return label;
}

// ---- Source ----

function sourceBar() {
  const phone = app.view === 'phone';
  const open = app.kind === 'audio' ? 'Open audio…' : phone ? 'Choose image…' : 'Open image…';
  const camera = phone && app.kind === 'image' ? button('Take photo', 'photo', { kind: 'outlined', icons: ['camera'], off: app.running }) : '';
  const opening = button(open, 'pick', { kind: 'outlined', icons: ['open'], off: app.running }) + camera;
  return `<div class="row">${chips('kind', app.kind, [['image', 'Image', 'image'], ['audio', 'Audio', 'audio']])}<span class="gap"></span>${phone ? `</div><div class="row even">${opening}` : opening}</div>`;
}

function preview() {
  const file = currentFile();
  if (!file) {
    const what = app.kind === 'audio' ? 'an audio file' : 'an image';
    const text = app.view === 'phone' ? `Choose ${what} to start.` : `Drop ${what} here, or open one.`;
    return `<div class="preview empty"><p>${text}</p><p class="small">You can also type or paste text and translate it.</p></div>`;
  }
  return file.kind === 'audio' ? player(file) : imagePreview(file);
}

function imagePreview(file) {
  return `<div class="preview image" id="preview"><div class="paper${file.dark ? ' dark' : ''}" role="img" aria-label="Sample page ${esc(file.name)}">${file.paper.map((line) => `<p>${esc(line)}</p>`).join('')}</div></div>`;
}

function imageTools() {
  const tools = [
    button('−', 'zoom', { kind: 'tool', arg: '-1', title: 'Zoom out' }),
    button(`${Math.round(app.view2.zoom * 100)} %`, 'zoom', { kind: 'tool wide', arg: '0', title: 'Fit the image to the pane' }),
    button('+', 'zoom', { kind: 'tool', arg: '1', title: 'Zoom in' }),
    button(app.view === 'phone' ? '' : 'Turn', 'turn', { kind: app.view === 'phone' ? 'tool' : 'tool wide', icons: ['turn'], title: 'Turn the image by 90 degrees' }),
  ];
  return `<div class="tools">${tools.join('')}</div>`;
}

function player(file) {
  const { at, playing } = app.player;
  return `<div class="preview audio"><div class="transport">${button('−10 s', 'seek', { kind: 'tool wide', arg: '-10', title: 'Back 10 seconds' })}${button(icon(playing ? 'pause' : 'play'), 'play', { kind: 'round', title: playing ? 'Pause' : 'Play' })}${button('+10 s', 'seek', { kind: 'tool wide', arg: '10', title: 'Forward 10 seconds' })}</div><div class="seek"><span id="at">${clock(at)}</span><input type="range" id="position" min="0" max="${file.seconds}" value="${at}" aria-label="Position in the audio"><span>${clock(file.seconds)}</span></div></div>`;
}

function fileLine() {
  const file = currentFile();
  if (!file) {
    return '';
  }
  return `<div class="row"><span class="small">${esc(file.name)} (${file.size})</span><span class="gap"></span>${file.kind === 'image' ? imageTools() : ''}</div>`;
}

// ---- Options ----

function languageOptions() {
  const step = recognizeStep();
  const readable = (code) => app.kind === 'audio' || serviceOf(step) || READING_PACKS.some((pack) => pack.reads.includes(code) && app.settings.installed.has(pack.id));
  return [['', 'Auto-detect'], ...Object.entries(LANGUAGES).map(([code, name]) => [code, readable(code) ? name : `${name} (download needed)`])];
}

function targetOptions() {
  const from = sourceLanguage();
  const known = app.work.lang || app.lang;
  const label = (code) => {
    if (serviceOf('translation') || !known || code === from) {
      return [code, LANGUAGES[code]];
    }
    const steps = route(from, code);
    if (steps.length === 0) {
      return [code, `${LANGUAGES[code]} (not on this device)`, true];
    }
    const via = viaOf(steps);
    const notes = [
      via.length > 0 && `via ${via.join(' and ')}`,
      steps.some((id) => !app.settings.installed.has(id)) && 'download needed',
      steps.some((id) => EXPERIMENTAL.includes(id)) && 'experimental',
    ].filter(Boolean);
    return [code, notes.length > 0 ? `${LANGUAGES[code]} (${notes.join(', ')})` : LANGUAGES[code]];
  };
  return [['', "Don't translate"], ...Object.keys(LANGUAGES).map(label)];
}

const serviceOptions = (step) => [['', STEPS[step].device], ...Object.keys(STEPS[step].services).map((id) => [id, SERVICES[id]])];

function options() {
  const audio = app.kind === 'audio';
  const step = recognizeStep();
  const online = !audio && serviceOf('reading');
  const correction = `<label class="switch${online ? '' : ' off'}"><input type="checkbox" id="correct" data-change="correct"${app.settings.correct ? ' checked' : ''}${online && !app.running ? '' : ' disabled'}><span>Correct the writer's mistakes${online ? '' : '<small>Only with an online reader</small>'}</span></label>`;
  return `<div class="options">
    ${select('lang', audio ? 'Language spoken' : 'Language of the text', app.lang, languageOptions())}
    ${select('target', 'Translate into', app.target, targetOptions())}
    ${select(step, audio ? 'Write down with' : 'Read with', serviceOf(step), serviceOptions(step))}
    ${select('translation', 'Translate with', serviceOf('translation'), serviceOptions('translation'))}
    ${audio ? '' : correction}
    ${placeNote()}
  </div>`;
}

function placeNote() {
  const leaving = leavingNotes();
  if (leaving.length === 0) {
    return '<p class="small place">Everything stays on this device.</p>';
  }
  return `<p class="hint place">Leaves this device: ${esc(leaving.join(', '))}.</p>`;
}

// ---- Text ----

/** The phone's heads have room for the short word only. */
const headIcon = (name) => (app.view === 'phone' ? [] : [name]);
const saveLabel = () => (app.view === 'phone' ? 'Save' : 'Save as…');

function textHead() {
  const { work } = app;
  const empty = textNow() === '';
  const language = work.lang ? `<span class="tag">${LANGUAGES[work.lang]}, ${work.detected ? 'detected' : 'chosen'}</span>` : '';
  const actions = [
    button('Copy', 'copy', { arg: 'text', icons: headIcon('copy'), off: empty }),
    button(saveLabel(), 'save', { arg: 'text', icons: headIcon('save'), off: empty }),
    button('Clear', 'clear', { icons: headIcon('clear'), off: (empty && !work.translation) || app.running }),
  ];
  return `<div class="head"><h2>Text</h2>${language}${app.view === 'pc' && isEdited() && work.origin !== 'typed' ? '<span class="tag strong">Edited</span>' : ''}<span class="gap"></span><div class="acts">${actions.join('')}</div></div>`;
}

function textBody() {
  const { work } = app;
  const parts = [progress('text')];
  if (work.doubtful) {
    parts.push(doubtfulHint());
  }
  if (work.read.corrected) {
    parts.push(chips('variant', work.variant, [['corrected', 'Corrected'], ['written', 'As written']]));
  }
  const file = FILES[work.file];
  if (work.showLines && file?.paper) {
    parts.push(`<pre class="area lines" id="lines" tabindex="0">${esc(file.paper.join('\n'))}</pre>`);
  } else {
    parts.push(`<textarea class="area" id="text" dir="auto" spellcheck="false" aria-label="Text"${app.running ? ' readonly' : ''} placeholder="Recognize a file, or type or paste text here.">${esc(textNow())}</textarea>`);
  }
  parts.push(textFoot(file));
  return parts.join('');
}

function textFoot(file) {
  const { work } = app;
  if (work.origin === 'typed') {
    return textNow() === '' ? '' : '<p class="foot small">Your own text.</p>';
  }
  const chosen = currentFile();
  const other = chosen && chosen !== file ? ` This text is from ${esc(file.name)}; ${esc(chosen.name)} is not recognized yet.` : '';
  const lines = file.paper ? button(work.showLines ? 'Back to editing' : 'Show page lines', 'lines', { kind: 'link' }) : '';
  const restore = isEdited() ? button('Undo all edits', 'restore', { kind: 'link', off: app.running }) : '';
  const note = work.showLines ? 'The lines as on the page, read only and without your edits.' : esc(work.by) + other;
  return `<p class="foot small"><span>${note}</span>${lines}${restore}</p>`;
}

function doubtfulHint() {
  const photo = app.view === 'phone' ? button('Retake photo', 'photo', { kind: 'outlined', icons: ['camera'] }) : '';
  return `<div class="hint"><p>This text looks wrong. The image may be too dark or blurred, or in another language. It is not translated unless you press Translate.</p><div class="row">${photo}${button('Read once with Claude (Anthropic)', 'once', { kind: 'outlined', icons: ['recognize'], off: app.running })}</div></div>`;
}

// ---- Translation ----

function translationHead() {
  const { translation } = app.work;
  const tag = translation ? `<span class="tag">${LANGUAGES[translation.to]}</span>` : '';
  const outdated = app.view === 'pc' && isOutdated() ? '<span class="tag warn">Outdated</span>' : '';
  const off = !translation;
  return `<div class="head"><h2>Translation</h2>${tag}${outdated}<span class="gap"></span><div class="acts">${button('Copy', 'copy', { arg: 'translation', icons: headIcon('copy'), off })}${button(saveLabel(), 'save', { arg: 'translation', icons: headIcon('save'), off })}</div></div>`;
}

function translationBody() {
  const { translation } = app.work;
  const parts = [progress('translation')];
  if (!translation) {
    parts.push(`<div class="area blank">${emptyTranslation()}</div>`);
    return parts.join('');
  }
  if (isOutdated() && app.running?.pane !== 'translation') {
    const again = app.view === 'pc' ? button('Translate again', 'translate', { kind: 'outlined', icons: ['translate'], off: !canTranslate() }) : '';
    parts.push(`<div class="hint line"><p>${app.view === 'pc' ? 'The' : 'Outdated: the'} text has changed since this translation was made.</p>${again}</div>`);
  } else if (app.target && translation.to !== app.target) {
    parts.push(`<div class="hint line"><p>${LANGUAGES[app.target]} is chosen now; this translation is in ${LANGUAGES[translation.to]}.</p></div>`);
  }
  if (translation.experimental) {
    parts.push('<p class="hint">Experimental: this translation is of lower quality or has not been checked well. Read it before you rely on it.</p>');
  }
  parts.push(`<div class="area out${isOutdated() ? ' old' : ''}" id="out" tabindex="0" dir="${isRtl(translation.text) ? 'rtl' : 'ltr'}">${esc(translation.text)}</div>`);
  parts.push(`<p class="foot small"><span>${esc(translation.by)}</span></p>`);
  return parts.join('');
}

function emptyTranslation() {
  if (app.target === '') {
    return 'No language to translate into is chosen.';
  }
  if (sameLanguage() && textNow()) {
    return `The text is already in ${LANGUAGES[app.target]}.`;
  }
  return `The translation into ${LANGUAGES[app.target]} appears here.`;
}

// ---- PC ----

const tip = (label, act) => `${label} (${keysOf(act)})`;

function studio() {
  const { split } = app;
  const state = app.running ? `<span class="busy">${button('Cancel', 'cancel', { kind: 'outlined', icons: ['stop'], id: 'cancel' })}<span class="label">${esc(progressLabel())}</span></span>` : '';
  return `<div class="actions">
    ${button('Recognize', 'recognize', { kind: 'main', icons: ['recognize'], off: !canRecognize(), title: tip('Recognize', 'recognize') })}
    ${button('Translate', 'translate', { kind: 'main', icons: ['translate'], off: !canTranslate(), title: tip('Translate', 'translate') })}
    ${button('Recognize + translate', 'both', { kind: 'main', icons: ['recognize', 'translate'], off: !canDoBoth(), title: tip('Recognize + translate', 'both') })}
    ${state}<span class="gap"></span>
    ${button('Settings', 'settings', { icons: ['gear'], off: app.running })}
  </div>
  <div class="panes" id="panes" style="--v:${split.v}%;--l:${split.l}%;--r:${split.r}%">
    <div class="column left">
      <section class="pane" aria-label="Source">${sourceBar()}${preview()}${fileLine()}</section>
      ${divider('l', 'horizontal', 'Source and options')}
      <section class="pane scrolls" id="optionsPane" aria-label="Options">${options()}</section>
    </div>
    ${divider('v', 'vertical', 'Source and text')}
    <div class="column right">
      <section class="pane" aria-label="Text">${textHead()}${textBody()}</section>
      ${divider('r', 'horizontal', 'Text and translation')}
      <section class="pane" aria-label="Translation">${translationHead()}${translationBody()}</section>
    </div>
  </div>`;
}

const divider = (key, way, between) =>
  `<div class="divider ${way}" role="separator" tabindex="0" id="divider-${key}" data-split="${key}" aria-orientation="${way}" aria-valuenow="${Math.round(app.split[key])}" aria-label="${between}: drag to resize"></div>`;

function pcWindow() {
  const body = app.settingsOpen ? settingsPc() : studio();
  return `<div class="window"><div class="caption"><span class="logo" aria-hidden="true">G</span>GlyphDraft<span class="gap"></span><i aria-hidden="true">–</i><i aria-hidden="true">□</i><i aria-hidden="true">×</i></div>${menuBar()}${body}${overlays()}</div>`;
}

// ---- Phone ----

const TABS = [['source', 'Source'], ['text', 'Text'], ['translation', 'Translation']];

function phoneScreen() {
  const body = app.settingsOpen ? settingsPhone() : workspace();
  return `<div class="phone${isLandscape() ? ' land' : ''}">${body}${overlays()}</div>`;
}

function workspace() {
  const marks = { source: '', text: '', translation: isOutdated() ? '<b class="dot" title="Outdated"></b>' : '' };
  const tabs = TABS.map(([id, name]) => `<button type="button" role="tab" data-act="tab" data-arg="${id}" aria-selected="${app.tab === id}">${name}${marks[id]}</button>`);
  const content = { source: () => `${sourceBar()}${preview()}${fileLine()}`, text: () => `${strip()}${textHead()}${textBody()}`, translation: () => `${translationHead()}${translationBody()}` };
  const tabRow = `<div class="tabs" role="tablist">${tabs.join('')}</div>`;
  const gear = button(icon('gear'), 'settings', { kind: 'tool', title: 'Settings', off: app.running });
  const panel = app.optionsOpen ? `<div class="unfolded" id="unfolded">${options()}</div>` : '';
  const pane = `<div class="pane tab-${app.tab}">${content[app.tab]()}</div>`;
  // Upright, the options push the tabs down; on its side the phone keeps tabs and language line in one row on top.
  const top = isLandscape() ? tabRow + languageLine() + gear : `<div class="bar-title">GlyphDraft</div>${gear}`;
  const middle = isLandscape() ? panel + pane : languageLine() + panel + tabRow + pane;
  return `<div class="top">${top}</div>
    <div class="middle${app.optionsOpen ? ' open' : ''}" id="middle">${middle}</div>
    <div class="bottom">${bottomBar()}</div>
    <div class="keyboard" aria-hidden="true">On-screen keyboard</div>`;
}

function languageLine() {
  const from = app.lang ? LANGUAGES[app.lang] : 'Auto-detect';
  const to = app.target ? LANGUAGES[app.target] : "Don't translate";
  const leaving = leavingNotes();
  const place = leaving.length === 0 ? 'On this device' : `Sends ${leaving.join(', ')}`;
  return `<button type="button" class="langline" data-act="options" data-arg="" aria-expanded="${app.optionsOpen}"><span><strong>${from} → ${to}</strong><small>${esc(place)}</small></span>${icon(app.optionsOpen ? 'up' : 'down')}</button>`;
}

/** The source above the text, to check it while editing; it can be folded away. */
function strip() {
  const file = currentFile();
  if (!file || (app.work.origin !== 'typed' && FILES[app.work.file] !== file)) {
    return '';
  }
  const fold = `<button type="button" class="fold" data-act="strip" data-arg="" aria-expanded="${app.strip}">${esc(file.name)}${icon(app.strip ? 'up' : 'down')}</button>`;
  return `<div class="strip${app.strip ? '' : ' folded'}">${app.strip ? preview() : ''}${fold}</div>`;
}

function bottomBar() {
  if (app.running) {
    return `<span class="label">${esc(progressLabel())}</span><span class="gap"></span>${button('Cancel', 'cancel', { kind: 'outlined', icons: ['stop'], id: 'cancel' })}`;
  }
  if (app.tab === 'source') {
    return app.target === ''
      ? button('Recognize', 'recognize', { kind: 'main', icons: ['recognize'], off: !canRecognize() })
      : button('Recognize', 'recognize', { kind: 'main', icons: ['recognize'], off: !canRecognize() }) + button('Recognize + translate', 'both', { kind: 'main', icons: ['recognize', 'translate'], off: !canRecognize() });
  }
  if (app.target === '') {
    return button('Choose a language', 'options', { kind: 'main', icons: ['language'], arg: 'open' });
  }
  if (app.tab === 'translation' && isTranslated()) {
    return button('Copy translation', 'copy', { kind: 'main', icons: ['copy'], arg: 'translation' });
  }
  return button(isOutdated() ? 'Translate again' : 'Translate', 'translate', { kind: 'main', icons: ['translate'], off: !canTranslate() });
}

// ---- Dialogs, notices ----

function overlays() {
  const parts = [];
  if (app.notice) {
    const undo = app.notice.undo ? button('Undo', 'undo') : '';
    parts.push(`<div class="snack" role="status"><span>${esc(app.notice.text)}</span>${undo}${button('Dismiss', 'dismiss')}</div>`);
  }
  if (app.dialog) {
    parts.push(dialogBox(app.dialog));
  }
  return parts.join('');
}

function dialogBox({ title, body, small, ok, list, keys, close }) {
  const samples = (list ?? []).map((id) => button(`${FILES[id].name}${FILES[id].dark ? ' (too dark, reads badly)' : ''}`, 'answer', { kind: 'outlined', arg: id }));
  return `<div class="scrim"><div class="dialog" role="alertdialog" aria-modal="true" aria-label="${esc(title)}"><h2>${esc(title)}</h2><div class="words">${body.map((text) => `<p>${esc(text)}</p>`).join('')}${samples.join('')}${keys ? `<dl class="keys">${keys.map(([label, key]) => `<dt>${esc(label)}</dt><dd><kbd>${esc(key)}</kbd></dd>`).join('')}</dl>` : ''}${small ? `<p class="small">${esc(small)}</p>` : ''}</div><div class="row end">${button(close ?? 'Cancel', 'answer', { id: 'dialog-cancel' })}${ok ? button(esc(ok[1]), 'answer', { arg: ok[0] }) : ''}</div></div></div>`;
}
