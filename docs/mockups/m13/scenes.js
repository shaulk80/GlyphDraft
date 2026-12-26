// The states the review bar of the M13 mock-up jumps to; each is a state the real app can be in.
'use strict';

const BATCH_SCENES = {
  empty: () => {},
  ready: () => {
    addFiles(MIXED);
  },
  online: () => {
    addFiles(MIXED);
    app.batch.folder = RESULT_FOLDER;
    app.settings.reading.service = 'claude';
    app.settings.translation.service = 'claude';
  },
  running: () => {
    addFiles(MIXED);
    app.batch.folder = RESULT_FOLDER;
    finishFirst(4);
    startBatch(inState('waiting'));
  },
  finished: () => {
    addFiles(MIXED);
    app.batch.folder = RESULT_FOLDER;
    finishFirst(MIXED.length);
  },
  paused: () => {
    addFiles(MIXED);
    app.batch.folder = RESULT_FOLDER;
    app.settings.reading.service = 'openai';
    app.settings.keys.add('openai');
    Object.keys(CONSENTS).forEach((kind) => app.settings.consents.add(`${kind}:openai`));
    finishFirst(5);
    app.batch.agreed = choicesNow();
    app.batch.faultAt = inState('waiting')[0].id;
    workThrough(app.batch, inState('waiting'));
  },
  joined: () => {
    addFiles(BOOK);
    Object.assign(app.batch, { folder: RESULT_FOLDER, joined: true });
  },
  many: () => {
    addFiles(MANY);
    app.batch.folder = RESULT_FOLDER;
    finishFirst(MANY.length);
  },
  opened: () => {
    BATCH_SCENES.finished();
    openEntry('letter');
  },
  studio: () => {
    app.batch.open = false;
  },
};

function finishFirst(count) {
  app.batch.entries.slice(0, count).forEach(finishEntry);
  app.batch.ended = count >= app.batch.entries.length ? 'finished' : null;
}

/** Takes the place of the function of M11. */
showScene = (name) => {
  app.running?.finish(false);
  app.dialog = null;
  reset();
  app.view = 'pc';
  app.page = 'general';
  app.settings.installed.add('ru');
  app.batch = freshBatch();
  app.batch.open = true;
  app.scene = BATCH_SCENES[name] ? name : 'ready';
  BATCH_SCENES[app.scene]();
};

app.batch = freshBatch();
