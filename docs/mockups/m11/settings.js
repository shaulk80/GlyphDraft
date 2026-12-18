// Settings of the M11 mock-up: the same six pages on both platforms, as tabs on the PC and as a list on the phone.
'use strict';

const PAGES = [['general', 'General'], ['reading', 'Reading'], ['speech', 'Speech'], ['translation', 'Translation'], ['keys', 'API keys'], ['about', 'About']];

const block = (title, content) => `<section class="block"><h3>${title}</h3>${content}</section>`;

function radios(name, chosen, items) {
  return items
    .map(
      ([id, label, note]) =>
        `<label class="radio"><input type="radio" name="${name}" value="${id}" id="${name}-${id}" data-change="${name}"${id === chosen ? ' checked' : ''}><span>${esc(label)}${note ? `<small>${esc(note)}</small>` : ''}</span></label>`,
    )
    .join('');
}

const pageBody = {
  general: () =>
    block('Theme', radios('theme', app.settings.theme, [['system', 'System'], ['light', 'Light'], ['dark', 'Dark']])) +
    block(
      'Start with these languages',
      select('defaultLang', 'Language of the text', app.settings.lang, [['', 'Auto-detect'], ...Object.entries(LANGUAGES)]) +
        select('defaultTarget', 'Translate into', app.settings.target, [['', "Don't translate"], ...Object.entries(LANGUAGES)]) +
        '<p class="small">What you choose on the main screen counts until the app is closed.</p>',
    ),
  reading: () => stepPage('reading', READING_PACKS),
  speech: () => stepPage('speech', SPEECH_PACKS),
  translation: () => stepPage('translation', TRANSLATION_PACKS),
  keys: () =>
    '<p>One key for each service, used by every step that you give to it. A key is stored on this device and not shown again. On Windows and Linux the file is readable by your user account and not encrypted.</p>' +
    Object.keys(SERVICES).map(keyBlock).join(''),
  about: () =>
    block('GlyphDraft 0.9.0', '<p>Reads text from images and speech, and translates it.</p><p class="small">Licensed under Apache-2.0. Source: github.com/shaulk80/GlyphDraft</p>') +
    block('Credits', CREDITS.map((credit) => `<p>${esc(credit)}</p>`).join('')),
};

/** One step: where it is done, what that means, the consents given, the models on the device. */
function stepPage(step, packs) {
  const texts = STEPS[step];
  const service = serviceOf(step);
  const items = [['', texts.device, texts.deviceNote], ...Object.entries(texts.services).map(([id, { note }]) => [id, `Online: ${SERVICES[id]}`, note])];
  const place = block('Where it is done', radios(`place-${step}`, service, items));
  return place + (service ? servicePart(step, service) : '') + consentPart(step) + packPart(step, packs);
}

function servicePart(step, service) {
  const texts = STEPS[step].services[service];
  const parts = [`<p class="hint">Leaves this device: ${STEPS[step].what} is sent to ${SERVICES[service]}.</p>`, keyStatus(service)];
  if (texts.models) {
    parts.push(block(STEPS[step].modelTitle, radios(`model-${step}`, app.settings[step].model, texts.models)));
  }
  if (step === 'reading') {
    parts.push(
      `<label class="switch"><input type="checkbox" id="correct" data-change="correct"${app.settings.correct ? ' checked' : ''}><span>Correct the writer's mistakes<small>The reader then also sends the text with spelling and grammar mistakes corrected, which takes longer and costs more. A correction can be wrong.</small></span></label>`,
    );
  }
  const words = [texts.use, ...(texts.conditions ?? [])].map((text) => `<p>${esc(text)}</p>`).join('');
  parts.push(`<details id="terms-${step}"><summary>What ${SERVICES[service]} does with ${STEPS[step].what}</summary>${words}<p class="small">Terms: ${texts.terms}</p></details>`);
  return parts.join('');
}

function keyStatus(service) {
  const has = app.settings.keys.has(service);
  const text = has ? `Your key for ${SERVICES[service]} is used.` : `No key for ${SERVICES[service]} is stored.`;
  return `<div class="item"><span>${text}</span>${button(has ? 'API keys' : 'Enter a key', 'page', { kind: has ? 'text' : 'outlined', arg: 'keys' })}</div>`;
}

function consentPart(step) {
  const kinds = Object.entries(CONSENTS).filter(([, consent]) => consent.step === step);
  const given = kinds.flatMap(([kind, consent]) =>
    Object.keys(SERVICES)
      .filter((service) => app.settings.consents.has(`${kind}:${service}`))
      .map((service) => `<div class="item"><span>${consent.title} to ${SERVICES[service]}</span>${button('Withdraw', 'withdraw', { kind: 'outlined', arg: `${kind}:${service}` })}</div>`),
  );
  const none = '<p class="small">Nothing yet. You are asked before anything is sent for the first time.</p>';
  const after = '<p class="small">After you withdraw, you are asked again before the next time. What was already sent is not called back.</p>';
  return block('What you agreed to send', given.length > 0 ? given.join('') + after : none);
}

function packPart(step, packs) {
  const installed = packs.filter((pack) => app.settings.installed.has(pack.id));
  const rows = packs.map((pack) => `<div class="item"><span>${esc(pack.name)}${pack.detail ? `<small>${esc(pack.detail)}</small>` : ''}</span>${packAction(step, pack, installed)}</div>`);
  return block(`Models on this device (${installed.length} of ${packs.length} installed)`, rows.join(''));
}

function packAction(step, pack, installed) {
  if (!installed.includes(pack)) {
    return button(`Download ${pack.size}`, 'download', { kind: 'outlined', arg: pack.id });
  }
  if (step !== 'speech') {
    return '<span class="small">Installed</span>';
  }
  const used = installed.length === 1 || app.settings.speech.pack === pack.id;
  const use = used ? `<span class="small">${installed.length === 1 ? 'Installed' : 'In use'}</span>` : button('Use this model', 'usePack', { kind: 'outlined', arg: pack.id });
  return `<span class="row">${use}${button('Remove', 'removePack', { arg: pack.id })}</span>`;
}

function keyBlock(service) {
  const has = app.settings.keys.has(service);
  const users = Object.entries(STEPS).filter(([step]) => serviceOf(step) === service).map(([, step]) => step.title);
  const used = users.length > 0 ? `Used for: ${users.join(', ')}.` : 'Not used by any step now.';
  return block(
    SERVICES[service],
    `<p class="small">${has ? 'A key is stored.' : 'No key is stored.'} ${used}</p><label class="field wide" for="key-${service}"><span>${has ? 'New key' : 'Your key'}</span><input id="key-${service}" readonly placeholder="Mock-up: just press Save key"></label><div class="row">${button('Save key', 'saveKey', { kind: 'main', arg: service })}${button('Remove key', 'removeKey', { arg: service, off: !has })}</div>`,
  );
}

/** What the phone's list says under each page, so the state is seen without opening it. */
function summaryOf(page) {
  const { settings } = app;
  if (STEPS[page]) {
    return serviceOf(page) ? `Online: ${SERVICES[serviceOf(page)]}` : 'On this device';
  }
  if (page === 'general') {
    return `Theme: ${settings.theme}, ${settings.lang ? LANGUAGES[settings.lang] : 'auto-detect'} → ${settings.target ? LANGUAGES[settings.target] : "don't translate"}`;
  }
  return page === 'keys' ? `${settings.keys.size} of 3 stored` : 'Version 0.9.0, credits';
}

function settingsPc() {
  const tabs = PAGES.map(([id, name]) => `<button type="button" role="tab" data-act="page" data-arg="${id}" aria-selected="${app.page === id}">${name}</button>`);
  const name = PAGES.find(([id]) => id === app.page)[1];
  return `<div class="actions">${button('Back', 'closeSettings', { kind: 'main', icons: ['back'] })}<h2>Settings</h2></div><div class="settings"><nav role="tablist" aria-label="Settings" aria-orientation="vertical">${tabs.join('')}</nav><div class="page scrolls" id="settingsPage" role="tabpanel" aria-label="${name}"><h2>${name}</h2>${pageBody[app.page]()}</div></div>`;
}

function settingsPhone() {
  const page = PAGES.find(([id]) => id === app.page);
  const title = page ? page[1] : 'Settings';
  const bar = `<div class="top plain">${button(icon('back'), page ? 'page' : 'closeSettings', { kind: 'tool', title: 'Back' })}<div class="bar-title">${title}</div></div>`;
  if (page) {
    return `${bar}<div class="page scrolls" id="settingsPage">${pageBody[app.page]()}</div>`;
  }
  const rows = PAGES.map(([id, name]) => `<button type="button" class="listrow" data-act="page" data-arg="${id}"><span>${name}<small>${esc(summaryOf(id))}</small></span>${icon('next')}</button>`);
  return `${bar}<div class="page list">${rows.join('')}</div>`;
}
