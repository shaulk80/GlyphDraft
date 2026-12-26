// Sample files of the M13 mock-up. They join the files of the M11 mock-up, so that "Open" can show them in its studio.
'use strict';

const NO_TEXT = 'No text was found in this image.';
const DAMAGED = 'The audio cannot be played: the file is damaged or not complete.';
const IN_USE = 'The file cannot be opened: another program is using it.';

/** An image whose reading is exact: the text is the lines of the page. */
const page = (name, size, lang, paper) => ({ kind: 'image', name, size, lang, paper, device: paper.join('\n') });

/** `fails` is the reason of a failure; with `once` the next try succeeds. */
Object.assign(FILES, {
  brief: page('Brief an Oma.jpg', '1.2 MB', 'de', ['Liebe Oma,', 'vielen Dank für das Paket.', 'Wir besuchen dich im März.']),
  interview: { kind: 'audio', name: 'interview.mp3', size: '38.0 MB', lang: 'en', seconds: 2460, device: '', fails: DAMAGED },
  page1: page('page 1.jpg', '1.6 MB', 'en', ['Good morning.', 'The bus is late today.']),
  page2: page('page 2.jpg', '1.7 MB', 'en', ['Please wait inside.', 'We will visit you in March.']),
  page3: { ...page('page 3.jpg', '1.6 MB', 'en', ['Your bicycle is ready.', 'Please bring the receipt with you.']), fails: IN_USE, once: true },
  page10: page('page 10.jpg', '1.5 MB', 'en', ['Please write soon.', 'Yours, Tom']),
  sunset: { ...page('sunset.jpg', '3.1 MB', 'en', []), fails: NO_TEXT },
  workshop: page('мастерская.jpg', '1.4 MB', 'ru', ['Доброе утро.', 'Ваш велосипед готов.']),
});

SENTENCES.push(
  ['Доброе утро.', 'Guten Morgen.', 'Доброе утро.', 'בוקר טוב.'],
  ['Ваш велосипед готов.', 'Ihr Fahrrad ist fertig.', 'Ваш велосипед готов.', 'האופניים שלך מוכנים.'],
);

/** As a folder may hold them; the list puts them in order by name. */
const MIXED = ['page10', 'letter', 'interview', 'workshop', 'page2', 'brief', 'notice', 'page1', 'sunset', 'voice', 'page3'];
const BOOK = ['page10', 'page2', 'page1', 'notice', 'page3'];

/** Fifty photos, to see a long list. */
const MANY = Array.from({ length: 50 }, (_, index) => {
  const id = `many${index + 1}`;
  const name = `IMG_${2041 + index}.jpg`;
  const like = index % 17 === 9 ? 'notice' : index % 23 === 14 ? 'sunset' : ['page1', 'page2', 'page10', 'letter'][index % 4];
  FILES[id] = { ...FILES[like], name };
  return id;
});

const RESULT_FOLDER = 'D:\\Scans\\Texts';
const OTHER_FOLDER = 'C:\\Users\\Me\\Documents\\Texts';
/** What is in the folder before the first run: "letter.txt" is taken, so the new one gets a number. */
const IN_FOLDER = ['letter.txt'];

/** The states the review bar can jump to. They take the place of those of M11. */
Object.keys(SCENES).forEach((id) => delete SCENES[id]);
Object.assign(SCENES, {
  ready: 'Files chosen, before the start',
  empty: 'Empty batch screen',
  online: 'Online services: press Start',
  running: 'Running',
  finished: 'Finished, with things to look at',
  paused: 'Paused: no credit left',
  joined: 'One joined file',
  many: '50 files, finished',
  opened: 'A result opened in the studio',
  studio: 'The studio, no file',
});
