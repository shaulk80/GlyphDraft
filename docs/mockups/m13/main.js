// Input of the batch screen in the M13 mock-up; the rest is handled by main.js of M11.
'use strict';

KEPT_SCROLL.push('batchList', 'batchOptions');

const entryIndex = (id) => app.batch.entries.findIndex((entry) => entry.id === id);

/** Stands in for the file dialog and for dropped files: what is not an image or audio is left out and named. */
function takeSampleFiles() {
  app.batch.open = true;
  const count = addFiles(MIXED);
  notify(count > 0 ? `${counted(count, 'sample file')} added. Left out: budget.xlsx (not an image or an audio file).` : 'These files are in the list already.');
}

Object.assign(actions, {
  openBatch: () => {
    app.batch.open = true;
  },
  closeBatch: () => {
    app.batch.open = false;
  },
  addFiles: takeSampleFiles,
  startBatch: () => startBatch(inState('waiting')),
  retryAll: () => startBatch(inState('failed')),
  retry: (id) => startBatch([app.batch.entries[entryIndex(id)]]),
  allAgain: doAllAgain,
  translateRest: translateTheRest,
  folder: () => chooseFolder(),
  showFolder,
  openEntry,
  filter: (state) => {
    app.batch.filter = state;
    clearSelection();
  },
  sortFiles: sortByName,
  moveUp: (id) => moveByOne(withSelected(id), -1),
  moveDown: (id) => moveByOne(withSelected(id), 1),
  moveSelected: (step) => moveByOne(app.batch.selected, Number(step)),
  selectAll: selectShown,
  removeFile: (id) => removeEntries(new Set([id])),
  removeSelected,
  emptyList,
});

changes.joined = (value) => {
  app.batch.joined = value === 'joined';
};

root.addEventListener('input', (event) => {
  if (event.target.id === 'joinedName') {
    app.batch.joinedName = event.target.value;
    document.getElementById('example').textContent = resultExample(true);
  }
});

// ---- Selecting files ----

root.addEventListener('click', (event) => {
  const list = event.target.closest('#batchList');
  const row = event.target.closest('[data-entry]');
  const { pick } = event.target.dataset;
  if (app.running || event.target.closest('button') || (!list && pick !== 'all')) {
    return;
  }
  if (pick === 'all') {
    event.target.checked ? selectShown() : clearSelection();
  } else if (row) {
    selectEntry(row.dataset.entry, { add: pick === 'one' || event.ctrlKey, range: event.shiftKey });
  } else {
    clearSelection();
  }
  render();
});

// ---- Moving files in the list, and dropping files on the window ----

/** The files being dragged. */
let dragged = null;

root.addEventListener('dragstart', (event) => {
  const id = event.target.closest?.('[data-entry]')?.dataset.entry;
  dragged = id ? withSelected(id) : null;
  dragged?.forEach((one) => document.getElementById(`entry-${one}`).classList.add('dragged'));
});

/** True when the pointer is over the lower half of [row]: the files then go after it. */
function isBelow(event, row) {
  const box = row.getBoundingClientRect();
  return event.clientY > box.top + box.height / 2;
}

window.addEventListener('dragover', (event) => {
  event.preventDefault();
  const over = event.target.closest?.('[data-entry]');
  root.querySelectorAll('.file.over').forEach((row) => row.classList.remove('over', 'below'));
  if (dragged && over && !dragged.has(over.dataset.entry)) {
    over.classList.add('over');
    over.classList.toggle('below', isBelow(event, over));
  }
});

window.addEventListener('drop', (event) => {
  event.preventDefault();
  const over = event.target.closest?.('[data-entry]');
  if (dragged && over) {
    moveBeside(dragged, over.dataset.entry, isBelow(event, over));
    render();
  } else if (!dragged && !app.running && !app.dialog) {
    takeSampleFiles();
  }
  dragged = null;
});

window.addEventListener('dragend', () => {
  dragged = null;
  render();
});

document.getElementById('drop').addEventListener('click', () => {
  if (!app.running && !app.dialog && !app.settingsOpen) {
    takeSampleFiles();
  }
});
