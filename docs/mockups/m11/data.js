// Content of the M11 mock-up: languages, services, model packs, sample files. Labels and notes are those of the app
// (OnlineReaderList, OnlineRecognizerList, OnlineTranslatorList, ModelPacks.kt); the sample files are made up.
'use strict';

const LANGUAGES = { en: 'English', ru: 'Russian', he: 'Hebrew', de: 'German', fr: 'French', es: 'Spanish', zh: 'Chinese', ja: 'Japanese' };

const CLAUDE_TERMS = 'https://www.anthropic.com/legal/commercial-terms';
const OPENAI_TERMS = 'https://openai.com/policies/services-agreement/';
const GEMINI_TERMS = 'https://ai.google.dev/gemini-api/terms';
const GEMINI_AUDIENCE = 'Google offers this service for professional or business use, not consumer use, and only to people 18 or older.';
const geminiFreeKey = (sent) =>
  `With a free key, Google may use ${sent} to improve its products, and people may review them. With a paid key it does not. In the EEA, Switzerland and the UK, use a paid key.`;

const SERVICES = { claude: 'Claude (Anthropic)', openai: 'OpenAI', gemini: 'Gemini (Google)' };

/** What each service says in each step. `models` is left out where there is nothing to choose. */
const STEPS = {
  reading: {
    title: 'Reading',
    what: 'the image',
    device: 'On this device',
    deviceNote: 'Images are never uploaded; only the language models are downloaded, once.',
    modelTitle: 'Model that reads',
    services: {
      claude: {
        terms: CLAUDE_TERMS,
        use: 'The image is sent to Anthropic and read with your own API key, which is billed for it. Anthropic does not keep the image or the text by default and does not train its models on them without your permission. What its safety systems flag may be kept for up to 2 years.',
        models: [
          ['opus', 'Opus 5.5', 'Reads handwriting best. Costs the most.'],
          ['sonnet', 'Sonnet 5.5', 'Weaker than Opus on handwritten Hebrew and on corrections. Costs less.'],
          ['haiku', 'Haiku 5.5', 'Costs the least. Poor on handwritten Hebrew.'],
        ],
      },
      openai: {
        terms: OPENAI_TERMS,
        note: 'About 0.5 US cents a page, paid with your OpenAI key.',
        use: 'The image is sent to OpenAI and read with your own API key, which is billed for it. OpenAI does not train its models on it unless you opt in. What it logs to detect abuse may be kept for up to 30 days.',
      },
      gemini: {
        terms: GEMINI_TERMS,
        note: 'About 0.5 US cents a page with a paid key.',
        use: 'The image is sent to Google and read with your own API key. With a paid key Google does not train its models on it and keeps it for a limited time to detect abuse (55 days).',
        conditions: [GEMINI_AUDIENCE, geminiFreeKey('your image and its text')],
      },
    },
  },
  speech: {
    title: 'Speech',
    what: 'the audio',
    device: 'On this device',
    deviceNote: 'Speech is recognized on this device; the audio never leaves it.',
    services: {
      openai: {
        terms: OPENAI_TERMS,
        note: 'About 0.27 US dollars per hour of audio, paid with your OpenAI key.',
        use: 'The audio is sent to OpenAI in pieces and written down with your own API key, which is billed for it. OpenAI does not train its models on it unless you opt in, and may keep it for up to 30 days.',
      },
      gemini: {
        terms: GEMINI_TERMS,
        note: 'About 0.19 US dollars per hour of audio, or free with limits.',
        use: 'The audio is sent to Google in pieces and written down with your own API key. With a paid key Google does not train its models on it and keeps it for a limited time to detect abuse (55 days).',
        conditions: [GEMINI_AUDIENCE, geminiFreeKey('your audio and its text')],
      },
    },
  },
  translation: {
    title: 'Translation',
    what: 'the text',
    device: 'On this device',
    deviceNote: 'Text is translated on this device; only the language models are downloaded, once.',
    modelTitle: 'Model that translates',
    services: {
      claude: {
        terms: CLAUDE_TERMS,
        use: 'The text is sent to Anthropic and translated with your own API key, which is billed for it. Anthropic does not keep the text by default and does not train its models on it without your permission. What its safety systems flag may be kept for up to 2 years.',
        models: [
          ['haiku', 'Haiku 5.5', 'Good for everyday text. Costs the least.'],
          ['sonnet', 'Sonnet 5.5', 'A little better than Haiku in some languages. Costs much more.'],
          ['opus', 'Opus 5.5', 'About as good as Sonnet. Costs the most.'],
        ],
      },
      openai: {
        terms: OPENAI_TERMS,
        note: 'About 1.7 US cents for 9,000 characters into Hebrew in our test, paid with your OpenAI key.',
        use: 'The text is sent to OpenAI and translated with your own API key, which is billed for it. OpenAI does not train its models on it unless you opt in. What it logs to detect abuse may be kept for up to 30 days.',
      },
      gemini: {
        terms: GEMINI_TERMS,
        note: 'About 4 US cents for 9,000 characters into Hebrew in our test, with a paid key.',
        use: 'The text is sent to Google and translated with your own API key. With a paid key Google does not train its models on it and keeps it for a limited time to detect abuse (55 days).',
        conditions: [GEMINI_AUDIENCE, geminiFreeKey('your text and its translation')],
      },
    },
  },
};

/** The consents: one question for each kind of thing sent, and for each service. `typed` is new in M11. */
const CONSENTS = {
  image: { step: 'reading', sent: 'images', title: 'Images' },
  audio: { step: 'speech', sent: 'audio', title: 'Audio' },
  imageText: { step: 'translation', sent: 'text', title: 'Text from images' },
  audioText: { step: 'translation', sent: 'text from audio', title: 'Text from audio' },
  typed: { step: 'translation', sent: 'text you typed or pasted', title: 'Text you typed or pasted' },
};

const READING_PACKS = [
  { id: 'latin', name: 'Latin scripts, Chinese and Japanese', detail: 'English, German, French, Spanish, Chinese, Japanese', size: '31 MB', reads: ['en', 'de', 'fr', 'es', 'zh', 'ja'] },
  { id: 'ru', name: 'Russian', size: '18 MB', reads: ['ru'] },
  { id: 'he', name: 'Hebrew', size: '5 MB', reads: ['he'] },
];

const SPEECH_PACKS = [
  { id: 'base', name: 'Speech (smaller)', detail: 'All eight languages. Needs about 1.2 GB of memory while it works. Experimental', size: '74 MB' },
  { id: 'small', name: 'Speech (more accurate)', detail: 'All eight languages. Needs about 2.6 GB of memory while it works.', size: '239 MB' },
];

/** The directions on the device; every other pair goes through these. */
const DIRECTIONS = ['en-de', 'de-en', 'en-fr', 'fr-en', 'en-es', 'es-en', 'en-ru', 'ru-en', 'en-zh', 'zh-en', 'ja-en', 'he-en', 'ru-he'];
const EXPERIMENTAL = ['en-zh', 'he-en', 'ru-he'];
const TRANSLATION_PACKS = DIRECTIONS.map((id) => {
  const [from, to] = id.split('-');
  return {
    id,
    name: `${LANGUAGES[from]} to ${LANGUAGES[to]}`,
    detail: EXPERIMENTAL.includes(id) ? 'Experimental' : '',
    size: id === 'he-en' ? '370 MB' : id === 'ru-he' ? '149 MB' : '113 MB',
  };
});

const CREDITS = [
  'Translation uses OPUS-MT models by Helsinki-NLP (University of Helsinki), licensed CC-BY 4.0, converted to ONNX by Xenova and, for the Hebrew models, by R4kSo1997. Changes: int8 quantization and conversion only.',
  'Speech recognition uses Whisper models by OpenAI (MIT license), converted to ONNX and quantized to int8 by Xenova.',
  'Text recognition uses PP-OCRv6 and PP-OCRv5 by PaddlePaddle and Tesseract (both Apache-2.0).',
];

/** Sample files. `device` is what the device reads (with one mistake to correct), `online` what a service reads. */
const FILES = {
  letter: {
    kind: 'image',
    name: 'letter.jpg',
    size: '1.8 MB',
    lang: 'en',
    paper: ['Dear Anna,', 'thank you for the parcel. It arived on', 'Tuesday, and the childrens opened it', 'before I could say a word.', 'The weather here is cold, but the stove', 'works well. We will visit you in March.', 'Please write soon.', 'Yours, Tom'],
    device:
      'Dear Anna,\nthank you for the parcel. It arived on Tuesday, and the childrens opened it before I could say a word.\nThe weather here is cold, but the stoue works well. We will visit you in March.\nPlease write soon.\nYours, Tom',
    online:
      'Dear Anna,\nthank you for the parcel. It arived on Tuesday, and the childrens opened it before I could say a word.\nThe weather here is cold, but the stove works well. We will visit you in March.\nPlease write soon.\nYours, Tom',
    corrected:
      'Dear Anna,\nthank you for the parcel. It arrived on Tuesday, and the children opened it before I could say a word.\nThe weather here is cold, but the stove works well. We will visit you in March.\nPlease write soon.\nYours, Tom',
  },
  notice: {
    kind: 'image',
    name: 'notice-dark.jpg',
    size: '2.4 MB',
    lang: 'en',
    dark: true,
    paper: ['Good morning.', 'The bus is late today.', 'Please wait inside.'],
    device: 'Go0d rn0rnlng.\nTne 8us ls l4te t0dav.\nPIease vvait lns1de.',
    online: 'Good morning.\nThe bus is late today.\nPlease wait inside.',
    corrected: 'Good morning.\nThe bus is late today.\nPlease wait inside.',
    doubtful: true,
  },
  voice: {
    kind: 'audio',
    name: 'workshop-message.mp3',
    size: '11.4 MB',
    lang: 'en',
    seconds: 750,
    device:
      'Good morning, this is Daniel from the workshop. Your bicycle is ready. We changed the chain and both brakes.\nYou can collect it until six o\'clock today. Please bring the receipt with you.',
  },
};

const TYPED_SAMPLE = 'Good morning. The bus is late today.\nPlease wait inside.';

/** The sentences the mock-up can translate: [pattern, German, Russian, Hebrew]. Any other sentence is shown in ‹ ›. */
const SENTENCES = [
  ['Dear Anna,', 'Liebe Anna,', 'Дорогая Анна,', 'אנה היקרה,'],
  ['thank you for the parcel.', 'vielen Dank für das Paket.', 'спасибо за посылку.', 'תודה על החבילה.'],
  ['It arived on Tuesday, and the childrens opened it before I could say a word.', 'Es kam am Dienstag an, und die Kinder öffneten es, bevor ich ein Wort sagen konnte.', 'Она пришла во вторник, и дети открыли её, прежде чем я успел сказать хоть слово.', 'היא הגיעה ביום שלישי, והילדים פתחו אותה לפני שהספקתי לומר מילה.'],
  ['It arrived on Tuesday, and the children opened it before I could say a word.', 'Es kam am Dienstag an, und die Kinder öffneten es, bevor ich ein Wort sagen konnte.', 'Она пришла во вторник, и дети открыли её, прежде чем я успел сказать хоть слово.', 'היא הגיעה ביום שלישי, והילדים פתחו אותה לפני שהספקתי לומר מילה.'],
  ['The weather here is cold, but the stoue works well.', 'Das Wetter hier ist kalt, aber das Stoue funktioniert gut.', 'Погода здесь холодная, но стоуэ работает хорошо.', 'מזג האוויר כאן קר, אבל הסטואה עובד היטב.'],
  ['The weather here is cold, but the stove works well.', 'Das Wetter hier ist kalt, aber der Ofen funktioniert gut.', 'Погода здесь холодная, но печка работает хорошо.', 'מזג האוויר כאן קר, אבל התנור עובד היטב.'],
  ['We will visit you in March.', 'Wir werden euch im März besuchen.', 'Мы навестим вас в марте.', 'נבקר אתכם במרץ.'],
  ['Please write soon.', 'Bitte schreib bald.', 'Пожалуйста, напиши поскорее.', 'בבקשה כתבי בקרוב.'],
  ['Yours, Tom', 'Dein Tom', 'Твой Том', 'שלך, תום'],
  ['Good morning, this is Daniel from the workshop.', 'Guten Morgen, hier ist Daniel aus der Werkstatt.', 'Доброе утро, это Даниэль из мастерской.', 'בוקר טוב, מדבר דניאל מהסדנה.'],
  ['Your bicycle is ready.', 'Ihr Fahrrad ist fertig.', 'Ваш велосипед готов.', 'האופניים שלך מוכנים.'],
  ['We changed the chain and both brakes.', 'Wir haben die Kette und beide Bremsen gewechselt.', 'Мы заменили цепь и оба тормоза.', 'החלפנו את השרשרת ואת שני הבלמים.'],
  ["You can collect it until six o'clock today.", 'Sie können es heute bis sechs Uhr abholen.', 'Вы можете забрать его сегодня до шести часов.', 'אפשר לאסוף אותם היום עד שש.'],
  ['Please bring the receipt with you.', 'Bitte bringen Sie den Beleg mit.', 'Пожалуйста, возьмите с собой квитанцию.', 'נא להביא את הקבלה.'],
  ['Good morning.', 'Guten Morgen.', 'Доброе утро.', 'בוקר טוב.'],
  ['The bus is late today.', 'Der Bus hat heute Verspätung.', 'Автобус сегодня опаздывает.', 'האוטובוס מאחר היום.'],
  ['Please wait inside.', 'Bitte warten Sie drinnen.', 'Пожалуйста, подождите внутри.', 'נא להמתין בפנים.'],
];

/** The states the review bar can jump to; each is a state the real app can be in. */
const SCENES = {
  empty: 'Empty, first start',
  read: 'Image read and translated',
  outdated: 'Text edited, translation outdated',
  corrected: 'Read online, with corrections',
  doubtful: 'The reading looks wrong',
  audio: 'Audio file chosen',
  typed: 'Typed text, no file',
  hebrew: 'Translation into Hebrew',
};
