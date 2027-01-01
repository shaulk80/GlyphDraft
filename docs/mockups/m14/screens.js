// What recording adds to the studio of M11, as HTML strings: the recorder, the live text and the signs around them.
'use strict';

Object.assign(ICONS, {
  mic: '<rect x="9" y="3.500" width="6" height="11" rx="3"/><path d="M5.500 11.500a6.500 6.500 0 0013 0M12 18v3M8.500 21h7"/>',
  end: '<rect x="6.500" y="6.500" width="11" height="11" rx="1.500" fill="currentColor"/>',
});

const recordTip = (label) => `${label} (${keysOf('record')})`;
const stopButton = () => button('Stop', 'record', { kind: 'outlined', icons: ['end'], id: 'stop', title: recordTip('Stop recording') });

// ---- Source: the recorder ----

const sourceBarOfM11 = sourceBar;
sourceBar = () => {
  if (app.kind !== 'audio') {
    return sourceBarOfM11();
  }
  const start = button('Record', 'record', { kind: 'outlined', icons: ['mic'], id: 'record', off: app.running, title: recordTip('Record speech') });
  return sourceBarOfM11().replace(/<\/div>$/, `${start}</div>`);
};

const previewOfM11 = preview;
preview = () => {
  if (isRecording()) {
    return recorder(app.rec);
  }
  return app.kind === 'audio' && !currentFile() ? emptyAudio() : previewOfM11();
};

function emptyAudio() {
  const start = button(icon('mic'), 'record', { kind: 'round', id: 'record-round', off: app.running, title: recordTip('Record speech') });
  const advice = app.lang ? '' : '<p class="small">Choose the language spoken first: detecting it can fail, above all for Hebrew.</p>';
  return `<div class="preview empty">${start}<p>Record, drop an audio file here, or open one.</p>${advice}</div>`;
}

function recorder(rec) {
  const stop = button(icon('end'), 'record', { kind: 'round', id: 'stop-round', title: recordTip('Stop recording') });
  return `<div class="preview recorder">
    <div class="clock">${stop}<i class="rec" aria-hidden="true"></i><span id="clock">${clock(rec.seconds)}</span></div>
    <div class="meter" role="img" aria-label="Loudness"><i id="level"></i></div>
    <p class="small">Microphone: ${esc(MICROPHONE)}</p>
  </div>`;
}

const fileLineOfM11 = fileLine;
fileLine = () => {
  const file = recordingFile();
  if (isRecording()) {
    return '';
  }
  if (app.kind !== 'audio' || !file) {
    return fileLineOfM11();
  }
  const state = `<span class="tag">${file.saved ? 'Saved' : 'Not saved'}</span>`;
  return `<div class="row"><span class="small">${esc(file.name)} (${file.size})</span>${state}<span class="gap"></span>${button('Save recording…', 'saveRecording', { icons: ['save'], off: app.running })}</div>`;
};

// ---- Options: the language can be chosen while recording ----

const selectOfM11 = select;
select = (id, ...rest) => {
  const field = selectOfM11(id, ...rest);
  return id === 'lang' && isRecording() ? field.replace('data-change="lang" disabled', 'data-change="lang"') : field;
};

const placeNoteOfM11 = placeNote;
placeNote = () => {
  const leaving = leavingNotes();
  if (leaving.length === 0 || !isRecording()) {
    return placeNoteOfM11();
  }
  return `<p class="hint place">Live text is made on this device. After Stop this leaves it: ${esc(leaving.join(', '))}.</p>`;
};

// ---- Text: the live draft ----

const textHeadOfM11 = textHead;
textHead = () => {
  if (isRecording()) {
    return liveHead();
  }
  const head = textHeadOfM11();
  return app.work.draft ? head.replace('<span class="gap">', `${draftTag()}<span class="gap">`) : head;
};

/** While the exact text is still to come, a draft is no reason for a warning. */
const draftTag = () => `<span class="tag ${app.running ? 'strong' : 'warn'}">Draft</span>`;

function languageSign({ live }) {
  if (live.state !== 'on') {
    return '';
  }
  return live.lang ? `${LANGUAGES[live.lang]}, ${app.lang ? 'chosen' : 'detected'}` : 'Detecting the language…';
}

function liveHead() {
  const language = languageSign(app.rec);
  const actions = [
    button('Copy', 'copy', { arg: 'text', icons: ['copy'], id: 'copy-live', off: textNow() === '' }),
    button('Save as…', 'save', { icons: ['save'], off: true }),
    button('Clear', 'clear', { icons: ['clear'], off: true }),
  ];
  return `<div class="head"><h2>Text</h2>${language ? `<span class="tag">${language}</span>` : ''}${draftTag()}<span class="gap"></span><div class="acts">${actions.join('')}</div></div>`;
}

const textBodyOfM11 = textBody;
textBody = () => (isRecording() ? liveBody(app.rec) : textBodyOfM11());

function liveBody(rec) {
  const newest = button('Newest words', 'newest', { kind: 'outlined', icons: ['down'], id: 'newest' });
  return `${languageQuestion()}${liveHint(rec)}<div class="livebox"><div class="area live" id="live" tabindex="0" dir="auto" aria-label="Live text, read only">${liveWords(rec)}</div>${newest}</div>
    <p class="foot small"><span>${liveNote(rec.live)}</span></p>`;
}

function liveWords(rec) {
  const { settled, open } = liveParts(rec.live);
  if (settled || open) {
    return `${esc(settled)} <span class="open">${esc(open)}</span>`;
  }
  const later = rec.plan.write ? 'The recording is written down after Stop.' : 'Only the recording is made. You can write it down later.';
  const waiting = rec.live.state === 'on' ? 'Speak. The text appears here a few seconds after you said it.' : later;
  return `<span class="open">${waiting}</span>`;
}

function liveNote(live) {
  if (live.state !== 'on') {
    return 'Recorded on this device.';
  }
  const model = live.smaller ? ' Written by the model "Speech (smaller)".' : '';
  return `Gray words may still change. After Stop the recording is written down again, more exactly.${model}`;
}

function languageQuestion() {
  if (!asksLanguage()) {
    return '';
  }
  const { lang } = app.rec.live;
  const others = Object.entries(LANGUAGES).filter(([code]) => code !== lang).map(([code, name]) => `<option value="${code}">${name}</option>`);
  return `<div class="hint line"><p>Are you speaking ${LANGUAGES[lang]}?</p><div class="row">${button('Yes', 'spoken', { kind: 'outlined', arg: lang, id: 'spoken-yes' })}<select id="spoken" data-change="spoken" aria-label="No, another language"><option value="">No, it is…</option>${others.join('')}</select></div></div>`;
}

/** What is wrong with the sound or the live text; a fault of the live text never touches the recording. */
function liveHint(rec) {
  const { live } = rec;
  const hints = {
    silent: 'No sound comes from the microphone. Is it muted, or is another one the default of the system?',
    failed: 'Live text has stopped because of an error. The recording goes on and is written down after Stop.',
    behind: `This computer is slow for live text: it is about ${Math.round(live.lag)} seconds behind. Nothing is lost; the smaller speech model in Settings is faster.`,
    smaller: 'This computer is slow for live text, so it goes on with the smaller speech model. Expect more mistakes in the draft.',
  };
  const found = [
    ['silent', isSilent(rec)],
    ['failed', live.state === 'failed'],
    ['smaller', live.smaller],
    ['behind', live.lag > 5],
  ].find(([, holds]) => holds);
  return found ? `<p class="hint">${hints[found[0]]}</p>` : '';
}

const textFootOfM11 = textFoot;
textFoot = (file) => {
  if (!app.work.draft) {
    return textFootOfM11(file);
  }
  if (app.running) {
    return '<p class="foot small"><span>The draft stays until the new text is there. Press Cancel to keep the draft and edit it.</span></p>';
  }
  const again = button('Write it down again', 'recognize', { kind: 'link', off: !canRecognize() });
  const restore = isEdited() ? button('Undo all edits', 'restore', { kind: 'link' }) : '';
  return `<p class="foot small"><span>Draft, written while you spoke; the audio was not sent. Written down again, it has fewer mistakes.</span>${recordingFile() ? again : ''}${restore}</p>`;
};

const emptyTranslationOfM11 = emptyTranslation;
emptyTranslation = () => {
  if (!isRecording() || !app.target) {
    return emptyTranslationOfM11();
  }
  return app.rec.plan.translate ? `The translation into ${LANGUAGES[app.target]} is made after Stop.` : 'You can translate the text later.';
};

// ---- The window, the dialogs and the menus ----

const progressLabelOfM11 = progressLabel;
progressLabel = () => (isRecording() ? `Recording: ${clock(app.rec.seconds)}` : progressLabelOfM11());

const studioOfM11 = studio;
studio = () => {
  const page = studioOfM11();
  return isRecording() ? page.replace(/<button[^>]*data-act="cancel".*?<\/button>/, stopButton()) : page;
};

const windowOfM11 = pcWindow;
pcWindow = () => windowOfM11().replace('<i aria-hidden="true">×</i>', button('×', 'exit', { kind: 'close', title: 'Close' }));

const dialogOfM11 = dialogBox;
dialogBox = (dialog) => {
  const box = dialogOfM11(dialog);
  return dialog.other ? box.replace(/(id="dialog-cancel".*?<\/button>)/, `$1${button(esc(dialog.other[1]), 'answer', { arg: dialog.other[0] })}`) : box;
};

const whenIdleItem = (act) => MENUS.Action.find((item) => item?.act === act);
whenIdleItem('cancel').on = () => app.running !== null && !isRecording();
MENUS.Action.splice(0, 0, { label: 'Record or stop recording', act: 'record', keys: 'Ctrl+R', on: () => isRecording() || !app.running }, LINE);
MENUS.File.splice(5, 0, { label: 'Save recording as…', act: 'saveRecording', on: () => recordingFile() !== null && !app.running });
