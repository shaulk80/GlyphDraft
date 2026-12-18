// The menu bar of the PC window and its key shortcuts. Every item runs an action that a button on the screen has too.
'use strict';

const LINE = null;
const whenIdle = () => !app.running;
const hasImage = () => app.kind === 'image' && currentFile() !== null;

/**
 * Items: label, act and arg (as on the buttons), keys, `on` (when it can be used), `checked`.
 * `always`: also in Settings. `own`: the text field or the system handles the keys itself.
 */
const MENUS = {
  File: [
    { label: 'Open image…', act: 'open', arg: 'image', keys: 'Ctrl+O', on: whenIdle },
    { label: 'Open audio…', act: 'open', arg: 'audio', keys: 'Ctrl+Shift+O', on: whenIdle },
    LINE,
    { label: 'Save text as…', act: 'save', arg: 'text', keys: 'Ctrl+S', on: () => textNow() !== '' },
    { label: 'Save translation as…', act: 'save', arg: 'translation', keys: 'Ctrl+Shift+S', on: () => app.work.translation !== null },
    LINE,
    { label: 'Settings', act: 'settings', keys: 'Ctrl+,', on: whenIdle, always: true },
    LINE,
    { label: 'Exit', act: 'exit', keys: 'Alt+F4', always: true, own: true },
  ],
  Edit: [
    { label: 'Undo', act: 'undoEdit', keys: 'Ctrl+Z', on: () => app.past.length > 0 && whenIdle() },
    { label: 'Redo', act: 'redoEdit', keys: 'Ctrl+Y', on: () => app.future.length > 0 && whenIdle() },
    LINE,
    { label: 'Cut', act: 'edit', arg: 'cut', keys: 'Ctrl+X', on: whenIdle, own: true },
    { label: 'Copy', act: 'edit', arg: 'copy', keys: 'Ctrl+C', own: true },
    { label: 'Paste', act: 'edit', arg: 'paste', keys: 'Ctrl+V', on: whenIdle, own: true },
    { label: 'Select all', act: 'edit', arg: 'selectAll', keys: 'Ctrl+A', own: true },
    LINE,
    { label: 'Copy the whole text', act: 'copy', arg: 'text', on: () => textNow() !== '' },
    { label: 'Copy the translation', act: 'copy', arg: 'translation', keys: 'Ctrl+Shift+C', on: () => app.work.translation !== null },
    LINE,
    { label: 'Show page lines', act: 'lines', on: () => Boolean(FILES[app.work.file]?.paper), checked: () => app.work.showLines },
    { label: 'Undo all edits', act: 'restore', on: () => app.work.origin !== 'typed' && isEdited() && whenIdle() },
    { label: 'Clear text and translation', act: 'clear', on: () => (textNow() !== '' || app.work.translation !== null) && whenIdle() },
  ],
  Action: [
    { label: 'Recognize', act: 'recognize', keys: 'F5', on: canRecognize },
    { label: 'Translate', act: 'translate', keys: 'F6', on: canTranslate },
    { label: 'Recognize + translate', act: 'both', keys: 'Ctrl+Enter', on: canDoBoth },
    { label: 'Cancel', act: 'cancel', keys: 'Esc', on: () => app.running !== null },
    LINE,
    { label: 'Zoom in', act: 'zoom', arg: '1', keys: 'Ctrl++', on: hasImage },
    { label: 'Zoom out', act: 'zoom', arg: '-1', keys: 'Ctrl+-', on: hasImage },
    { label: 'Fit the image', act: 'zoom', arg: '0', keys: 'Ctrl+0', on: hasImage },
    { label: 'Turn the image', act: 'turn', on: hasImage },
    LINE,
    { label: 'Play or pause the audio', act: 'play', keys: 'Ctrl+P', on: () => currentFile()?.kind === 'audio' },
  ],
  About: [
    { label: 'Key shortcuts', act: 'shortcuts', keys: 'F1', always: true },
    { label: 'About GlyphDraft', act: 'about', always: true, on: whenIdle },
  ],
};

const menuItems = () => Object.values(MENUS).flat().filter((item) => item !== LINE);
const isOn = (item) => (item.always || !app.settingsOpen) && (item.on?.() ?? true);
/** The keys of the button that does the same, for its tooltip. */
const keysOf = (act) => menuItems().find((item) => item.act === act)?.keys ?? '';

function menuBar() {
  const heads = Object.keys(MENUS).map((name) => {
    const open = app.menu === name;
    return `<div class="menu"><button type="button" class="menuhead" id="menu-${name}" data-act="menu" data-arg="${name}" aria-haspopup="menu" aria-expanded="${open}">${name}</button>${open ? menuList(MENUS[name]) : ''}</div>`;
  });
  return `<div class="menubar">${heads.join('')}</div>`;
}

function menuList(items) {
  const row = (item) =>
    item === LINE
      ? '<hr>'
      : `<button type="button" role="menuitem" data-act="${item.act}" data-arg="${item.arg ?? ''}"${isOn(item) ? '' : ' disabled'}><i>${item.checked?.() ? '✓' : ''}</i><span>${esc(item.label)}</span><kbd>${item.keys ?? ''}</kbd></button>`;
  return `<div class="menulist" role="menu">${items.map(row).join('')}</div>`;
}

function showShortcuts() {
  const rows = menuItems().filter((item) => item.keys);
  return ask({ title: 'Key shortcuts', body: [], keys: rows.map((item) => [item.label, item.keys]), close: 'Close' });
}

/** The pressed keys as the menu writes them. Letters go by their place, so they work with a Hebrew or Russian layout. */
function pressedKeys(event) {
  const named = { Escape: 'Esc', Enter: 'Enter', NumpadEnter: 'Enter', Equal: '+', NumpadAdd: '+', Minus: '-', NumpadSubtract: '-', Comma: ',', Digit0: '0', Numpad0: '0' };
  const key = named[event.code] ?? event.code.replace(/^Key/, '');
  const shift = event.shiftKey && key !== '+';
  return [event.ctrlKey && 'Ctrl', event.altKey && 'Alt', shift && 'Shift', key].filter(Boolean).join('+');
}

/** True when the keys belong to a menu item: the browser must not use them then, even while the item is off. */
function runShortcut(event) {
  const item = menuItems().find((one) => one.keys === pressedKeys(event) && !one.own);
  if (!item || app.dialog) {
    return false;
  }
  if (isOn(item)) {
    app.menu = null;
    actions[item.act](item.arg ?? '');
    render();
  }
  return true;
}

/** Arrow keys in an open menu: up and down its items, left and right to the next menu. */
function moveInMenu(key) {
  const names = Object.keys(MENUS);
  const step = { ArrowDown: 1, ArrowUp: -1, ArrowRight: 1, ArrowLeft: -1 }[key];
  if (!step || !app.menu) {
    return false;
  }
  if (key === 'ArrowLeft' || key === 'ArrowRight') {
    app.menu = names[(names.indexOf(app.menu) + step + names.length) % names.length];
    render();
    document.getElementById(`menu-${app.menu}`).focus();
    return true;
  }
  const items = [...root.querySelectorAll('.menulist button:not(:disabled)')];
  const at = items.indexOf(document.activeElement);
  items[at < 0 ? (step > 0 ? 0 : items.length - 1) : (at + step + items.length) % items.length]?.focus();
  return true;
}
