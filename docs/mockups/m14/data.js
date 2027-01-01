// Content of the M14 mock-up: what is "spoken", how it is heard, and the states of the review bar.
'use strict';

/**
 * A word written "a~b~c" changes: `a` is its first guess, `b` what the next reading makes of it, `c` what the reading after
 * Stop finds. Left out, the later ones are like the one before.
 */
const SPEECHES = {
  workshop: {
    lang: 'en',
    detected: 'en',
    sentences: [
      'Good morning, this is Danielle~Daniel from the workshop.',
      'Your bicycle is ready~ready.',
      'We changed the chain and both breaks.~breaks.~brakes.',
      'The front wheel was band,~bent, so we straightened it.',
      'The light on the back did not work.',
      'It only needed a new battery.',
      'Everything together costs eighty~84 for~euros.',
      "You can collect it until six o'clock today.",
      'Tomorrow we are close,~closed, because it is a holiday.',
      'On Monday we open again at nine.',
      'If somebody else comes for the bicycle, please give them your number.',
      'Please bring the receipt with you.',
      'Thank you, and have a nice day.',
    ],
  },
  /** Hebrew that is taken for Russian, as in 2 of 4 clips of the spike. */
  hebrew: {
    lang: 'he',
    detected: 'ru',
    sentences: [
      'בוקר טוב, מדבר דניאל מהסדנה.',
      'האופניים שלך מוכנים.',
      'החלפנו את השרשרת ואת שני הבלמים.',
      'אפשר לאסוף אותם היום עד שש.',
      'נא להביא את הקבלה.',
    ],
    heardAs: {
      ru: ['Бокер тов, медабер Даниэль мехасадна.', 'Офанаим шелха муханим.', 'Ихлафну эта шаршерет вэт шней блами.', 'Эфшар лесоф отам ха-ём ад шеш.', 'На лехави эта кабала.'],
    },
  },
};
SPEECHES.long = { ...SPEECHES.workshop, sentences: Array.from({ length: 30 }, () => SPEECHES.workshop.sentences).flat() };

const MICROPHONE = 'Headset (USB Audio)';

/** [English, German, Russian, Hebrew], as in M11. The third is the draft's mistake, to show why the text is read again. */
SENTENCES.push(
  ['The front wheel was bent, so we straightened it.', 'Das Vorderrad war verbogen, also haben wir es gerichtet.', 'Переднее колесо было погнуто, и мы его выправили.', 'הגלגל הקדמי היה עקום, אז יישרנו אותו.'],
  ['The light on the back did not work.', 'Das Rücklicht funktionierte nicht.', 'Задний фонарь не работал.', 'הפנס האחורי לא עבד.'],
  ['We changed the chain and both breaks.', 'Wir haben die Kette und beide Pausen gewechselt.', 'Мы заменили цепь и оба перерыва.', 'החלפנו את השרשרת ואת שתי ההפסקות.'],
  ['It only needed a new battery.', 'Es brauchte nur eine neue Batterie.', 'Нужна была только новая батарейка.', 'היה צריך רק סוללה חדשה.'],
  ['Everything together costs 84 euros.', 'Alles zusammen kostet 84 Euro.', 'Всё вместе стоит 84 евро.', 'הכול יחד עולה 84 אירו.'],
  ['Tomorrow we are closed, because it is a holiday.', 'Morgen haben wir geschlossen, weil Feiertag ist.', 'Завтра мы закрыты, потому что праздник.', 'מחר אנחנו סגורים, כי זה חג.'],
  ['On Monday we open again at nine.', 'Am Montag öffnen wir wieder um neun.', 'В понедельник мы снова откроемся в девять.', 'ביום שני נפתח שוב בתשע.'],
  ['If somebody else comes for the bicycle, please give them your number.', 'Wenn jemand anderes das Fahrrad abholt, geben Sie ihm bitte Ihre Nummer.', 'Если за велосипедом придёт кто-то другой, дайте ему, пожалуйста, ваш номер.', 'אם מישהו אחר יבוא לקחת את האופניים, נא לתת לו את המספר שלך.'],
  ['Thank you, and have a nice day.', 'Vielen Dank und einen schönen Tag.', 'Спасибо и хорошего дня.', 'תודה, ויום נעים.'],
);

/** The states the review bar can jump to. They take the place of those of M11. */
Object.keys(SCENES).forEach((id) => delete SCENES[id]);
Object.assign(SCENES, {
  ready: '1. Before recording',
  recording: '2. Recording, language chosen',
  detected: '3. Recording, language detected wrongly',
  long: '4. Recording for 20 minutes',
  again: '5. After Stop: written down again, then translated',
  done: '6. Finished, recording not saved',
  draft: '7. Cancelled after Stop: the draft stays',
  asking: '8. Online service: asked before recording',
  online: '9. Recording, sent to services after Stop',
  typed: '10. Text typed before recording',
  silent: '11. No sound from the microphone',
  behind: '12. Slow computer: live text is behind',
  smaller: '13. Slow computer: smaller model',
  failed: '14. Live text failed, recording goes on',
  nomodel: '15. No speech model yet',
  nomodels: '16. No speech and no translation model yet',
  nomic: '17. No microphone',
  blocked: '18. Windows blocks the microphone',
  full: '19. The disk is full',
  closing: '20. Closing while recording',
});
