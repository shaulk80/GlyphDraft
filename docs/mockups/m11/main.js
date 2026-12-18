// Drawing and input of the M11 mock-up. Everything is drawn again after a change; focus, caret and scroll are put back.
'use strict';

const root = document.getElementById('app');
const KEPT_SCROLL = ['middle', 'text', 'out', 'lines', 'optionsPane', 'settingsPage'];

app.view = Math.min(window.innerWidth, window.innerHeight) < 500 ? 'phone' : 'pc';
app.land = false;
app.split = { v: 36, l: 60, r: 52 };

/** True when the mock-up is opened on a phone: it is the screen itself then, without a frame (see the end of mockup.css). */
const onPhone = () => window.matchMedia('(max-width: 600px), (max-height: 480px)').matches;
const isLandscape = () => (onPhone() ? window.innerWidth > window.innerHeight : app.land);

function render() {
  const focused = document.activeElement;
  const focus = root.contains(focused) ? { id: focused.id, start: focused.selectionStart, end: focused.selectionEnd } : null;
  const scrolls = KEPT_SCROLL.map((id) => [id, document.getElementById(id)?.scrollTop ?? 0]);
  const openTerms = [...root.querySelectorAll('details[open]')].map((details) => details.id);
  const hadDialog = root.querySelector('.dialog') !== null;

  root.dataset.theme = app.settings.theme;
  root.className = `is-${app.view}`;
  root.innerHTML = app.view === 'pc' ? pcWindow() : phoneScreen();
  showReviewBar();

  openTerms.forEach((id) => document.getElementById(id)?.setAttribute('open', ''));
  scrolls.forEach(([id, top]) => {
    const element = document.getElementById(id);
    if (element) {
      element.scrollTop = top;
    }
  });
  placeImage();
  if (app.dialog && !hadDialog) {
    document.getElementById('dialog-cancel').focus();
  } else if (focus?.id) {
    const element = document.getElementById(focus.id);
    element?.focus({ preventScroll: true });
    if (element?.tagName === 'TEXTAREA') {
      element.setSelectionRange(focus.start, focus.end);
    }
  }
}

/** Moves the bar without drawing the screen again, so that a running step does not disturb anything else. */
function showProgress() {
  root.querySelectorAll('.progress i').forEach((bar) => {
    bar.style.width = `${app.running.progress * 100}%`;
  });
  root.querySelectorAll('.progress .label, .busy .label, .bottom .label').forEach((label) => {
    label.textContent = progressLabel();
  });
}

function showReviewBar() {
  document.querySelectorAll('[data-view]').forEach((tab) => tab.setAttribute('aria-pressed', tab.dataset.view === app.view));
  document.getElementById('scene').value = app.scene;
  document.getElementById('rotate').hidden = app.view !== 'phone' || onPhone();
  try {
    history.replaceState(null, '', `#${app.view}-${app.scene}`);
  } catch {
    // Some viewers refuse it; the link to a state is a convenience only.
  }
}

// ---- The image: fitted to its pane, then zoomed, moved and turned ----

function placeImage() {
  const pane = document.getElementById('preview');
  const paper = pane?.querySelector('.paper');
  if (!paper) {
    return;
  }
  const { zoom, x, y, turn } = app.view2;
  const sideways = turn % 180 !== 0;
  const width = sideways ? paper.offsetHeight : paper.offsetWidth;
  const height = sideways ? paper.offsetWidth : paper.offsetHeight;
  const fit = Math.min((pane.clientWidth - 24) / width, (pane.clientHeight - 24) / height);
  paper.style.transform = `translate(-50%, -50%) translate(${x}px, ${y}px) rotate(${turn}deg) scale(${fit * zoom})`;
}

function zoomBy(direction) {
  const view = app.view2;
  if (direction === 0) {
    Object.assign(view, { zoom: 1, x: 0, y: 0 });
  } else {
    view.zoom = Math.min(8, Math.max(0.5, view.zoom * (direction > 0 ? 1.25 : 0.8)));
  }
  render();
}

// ---- Buttons ----

const actions = {
  recognize: () => recognize(),
  translate: () => translate(),
  both: () => recognizeAndTranslate(),
  once: () => recognize('claude'),
  cancel,
  kind: (kind) => {
    app.kind = kind;
  },
  pick: () => pickFile(),
  photo: () => notify('The camera screen stays as it is today.'),
  zoom: (direction) => zoomBy(Number(direction)),
  turn: () => {
    app.view2.turn = (app.view2.turn + 90) % 360;
  },
  play: () => {
    app.player.playing = !app.player.playing;
  },
  seek: (seconds) => {
    app.player.at = Math.min(currentFile().seconds, Math.max(0, app.player.at + Number(seconds)));
  },
  variant: (variant) => {
    app.work.variant = variant;
  },
  lines: () => {
    app.work.showLines = !app.work.showLines;
  },
  restore: restoreText,
  clear: clearText,
  copy: (what) => copy(what),
  save: () => notify('In the app this opens the system\'s save dialog.'),
  undo: () => {
    const { undo } = app.notice;
    app.notice = null;
    undo();
  },
  dismiss: () => {
    app.notice = null;
  },
  tab: (tab) => {
    app.tab = tab;
  },
  strip: () => {
    app.strip = !app.strip;
  },
  options: (open) => {
    app.optionsOpen = open !== '' || !app.optionsOpen;
    document.getElementById('middle').scrollTop = 0;
  },
  menu: (name) => {
    app.menu = name;
  },
  open: (kind) => {
    app.kind = kind;
    return pickFile();
  },
  undoEdit,
  redoEdit,
  edit: (command) => editCommand(command),
  exit: () => notify('This closes the app; its size and place are kept.'),
  shortcuts: () => showShortcuts(),
  about: () => openSettings('about'),
  answer,
  settings: () => openSettings(),
  closeSettings: () => {
    app.settingsOpen = false;
  },
  page: (page) => {
    app.page = page || null;
  },
  withdraw: (id) => {
    app.settings.consents.delete(id);
  },
  download: async (id) => {
    const pack = [...READING_PACKS, ...SPEECH_PACKS, ...TRANSLATION_PACKS].find((item) => item.id === id);
    const choice = await ask({ title: 'Download a model?', body: [`${pack.name}: ${pack.size}, downloaded once. Afterwards it works offline.`], ok: ['download', 'Download'] });
    if (choice) {
      app.settings.installed.add(id);
      render();
    }
  },
  usePack: (id) => {
    app.settings.speech.pack = id;
  },
  removePack: (id) => removePack(SPEECH_PACKS.find((pack) => pack.id === id)),
  saveKey: (service) => {
    app.settings.keys.add(service);
    notify(`The key for ${SERVICES[service]} is stored.`);
  },
  removeKey: (service) => removeKey(service),
};

function editCommand(command) {
  document.getElementById('text')?.focus();
  if (!document.execCommand(command)) {
    notify('The browser refuses this here; use the keys. It works in the app.');
  }
}

async function copy(what) {
  const text = what === 'text' ? textNow() : app.work.translation.text;
  try {
    await navigator.clipboard.writeText(text);
    notify('Copied.');
  } catch {
    notify('Copied (the browser refused it here; the app copies).');
  }
}

root.addEventListener('click', (event) => {
  const target = event.target.closest('[data-act]');
  const openMenu = app.menu;
  app.menu = null;
  if (!target || target.disabled || (target.dataset.act === 'menu' && target.dataset.arg === openMenu)) {
    if (openMenu) {
      render();
    }
    return;
  }
  actions[target.dataset.act](target.dataset.arg);
  render();
});

// Touching a button leaves the phone's keyboard, and so the layout, as it is; a menu leaves the selected text selected.
root.addEventListener('mousedown', (event) => {
  if (event.target.closest('.phone button, .menubar')) {
    event.preventDefault();
  }
});

// With one menu open, moving to another opens that one. (Not mouseover: it also fires under a pointer at rest.)
root.addEventListener('mousemove', (event) => {
  const head = event.target.closest('.menuhead');
  if (head && app.menu && app.menu !== head.dataset.arg) {
    app.menu = head.dataset.arg;
    render();
  }
});

// ---- Choices and typing ----

const changes = {
  lang: (value) => {
    app.lang = value;
  },
  target: (value) => {
    app.target = value;
  },
  defaultLang: (value) => {
    app.settings.lang = value;
    app.lang = value;
  },
  defaultTarget: (value) => {
    app.settings.target = value;
    app.target = value;
  },
  theme: (value) => {
    app.settings.theme = value;
  },
  correct: (_, checked) => {
    app.settings.correct = checked;
  },
};
for (const step of Object.keys(STEPS)) {
  const choosePlace = (value) => {
    app.settings[step].service = value;
  };
  changes[step] = choosePlace;
  changes[`place-${step}`] = choosePlace;
  changes[`model-${step}`] = (value) => {
    app.settings[step].model = value;
  };
}

root.addEventListener('change', (event) => {
  const change = changes[event.target.dataset.change];
  if (change) {
    change(event.target.value, event.target.checked);
    render();
  }
});

/** What the rest of the screen shows about the text; while it stays the same, typing does not draw anything again. */
const textSigns = () => [isEdited(), isOutdated(), textNow() === '', canTranslate(), app.work.origin].join();

root.addEventListener('input', (event) => {
  if (event.target.id === 'position') {
    app.player.at = Number(event.target.value);
    document.getElementById('at').textContent = clock(app.player.at);
    return;
  }
  if (event.target.id !== 'text') {
    return;
  }
  const before = textSigns();
  editText(event.target.value);
  if (before !== textSigns() && !event.isComposing) {
    render();
  }
});

window.addEventListener('keydown', (event) => {
  if (event.key === 'Escape' && (app.dialog || app.menu)) {
    app.menu = null;
    app.dialog ? answer('') : render();
    return;
  }
  if (event.key === 'Escape' && app.settingsOpen) {
    actions.closeSettings();
    render();
    return;
  }
  if (moveInMenu(event.key) || (app.view === 'pc' && runShortcut(event))) {
    event.preventDefault();
    return;
  }
  const key = event.target.dataset?.split;
  const step = { ArrowLeft: -2, ArrowUp: -2, ArrowRight: 2, ArrowDown: 2 }[event.key];
  if (key && step) {
    event.preventDefault();
    moveDivider(key, app.split[key] + step);
  }
});

// ---- Dividers, dragging and zooming the image ----

function moveDivider(key, percent) {
  app.split[key] = Math.min(75, Math.max(key === 'v' ? 26 : 25, percent));
  document.getElementById('panes').style.setProperty(`--${key}`, `${app.split[key]}%`);
  placeImage();
}

root.addEventListener('pointerdown', (event) => {
  const divider = event.target.closest('[data-split]');
  const image = event.target.closest('.preview.image');
  if (divider) {
    event.preventDefault();
    const key = divider.dataset.split;
    const box = (key === 'v' ? document.getElementById('panes') : divider.parentElement).getBoundingClientRect();
    follow((move) => moveDivider(key, key === 'v' ? ((move.clientX - box.left) / box.width) * 100 : ((move.clientY - box.top) / box.height) * 100));
  } else if (image && !event.target.closest('button')) {
    event.preventDefault();
    const start = { x: event.clientX - app.view2.x, y: event.clientY - app.view2.y };
    follow((move) => {
      Object.assign(app.view2, { x: move.clientX - start.x, y: move.clientY - start.y });
      placeImage();
    });
  }
});

function follow(onMove) {
  const stop = () => {
    window.removeEventListener('pointermove', onMove);
    window.removeEventListener('pointerup', stop);
    window.removeEventListener('pointercancel', stop);
  };
  window.addEventListener('pointermove', onMove);
  window.addEventListener('pointerup', stop);
  window.addEventListener('pointercancel', stop);
}

root.addEventListener(
  'wheel',
  (event) => {
    if (event.target.closest('.preview.image')) {
      event.preventDefault();
      zoomBy(event.deltaY < 0 ? 1 : -1);
    }
  },
  { passive: false },
);

let wasLandscape = isLandscape();
window.addEventListener('resize', () => {
  if (wasLandscape !== isLandscape()) {
    wasLandscape = isLandscape();
    render();
  }
  placeImage();
});

setInterval(() => {
  const file = currentFile();
  if (!app.player.playing || file?.kind !== 'audio') {
    return;
  }
  app.player.at += 1;
  if (app.player.at >= file.seconds) {
    app.player = { at: 0, playing: false };
    render();
    return;
  }
  const slider = document.getElementById('position');
  if (slider) {
    slider.value = app.player.at;
    document.getElementById('at').textContent = clock(app.player.at);
  }
}, 1000);

// ---- The review bar, and links such as #phone-outdated ----

document.querySelectorAll('[data-view]').forEach((tab) =>
  tab.addEventListener('click', () => {
    app.view = tab.dataset.view;
    Object.assign(app, { optionsOpen: false, menu: null });
    app.page = app.view === 'pc' ? (app.page ?? 'general') : null;
    render();
  }),
);
document.getElementById('rotate').addEventListener('click', () => {
  app.land = !app.land;
  render();
});
const sceneList = document.getElementById('scene');
for (const [id, name] of Object.entries(SCENES)) {
  sceneList.add(new Option(name, id));
}
sceneList.addEventListener('change', () => {
  showScene(sceneList.value);
  render();
});

function openLink() {
  const [view, scene] = location.hash.slice(1).split('-');
  if (view === 'pc' || view === 'phone') {
    app.view = view;
  }
  showScene(scene ?? 'read');
  render();
}
window.addEventListener('hashchange', openLink);
openLink();
