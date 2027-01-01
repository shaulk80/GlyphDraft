// The sample that is "spoken" in the M14 mock-up, and the live recognizer that hears it by the rule of decision 0076.
'use strict';

const WORD_SECONDS = 0.38;
const PAUSE_SECONDS = 0.8;
/** A reading starts after this much new speech, or at a pause. */
const READING_EVERY = 3;
/** Words older than this are finished: a change of the language does not reach them any more. */
const WINDOW_SECONDS = 15;
/** From the end of a word until the text that has it is there, on a computer that keeps up. */
const USUAL_LAG = 1.5;

/** The sentences of [speech] with the second each one starts at. */
function timesOf(speech) {
  let at = 1;
  return speech.sentences.map((sentence) => {
    const start = at;
    const length = sentence.split(' ').length * WORD_SECONDS;
    at += length + PAUSE_SECONDS;
    return { start, length };
  });
}

/** The words of [speech] as they are heard in [lang], from sentence [first] on, each with its guesses and its time. */
function wordsIn(speech, lang, first = 0) {
  const sentences = speech.heardAs?.[lang] ?? speech.sentences;
  return timesOf(speech).flatMap(({ start, length }, index) => {
    const words = index < first ? [] : sentences[index].split(' ');
    return words.map((word, place) => {
      const [guess, settled = guess, final = settled] = word.split('~');
      return { guess, settled, final, sentence: index, at: start + (length * (place + 1)) / words.length, ends: place === words.length - 1 };
    });
  });
}

const joined = (words, form) => words.map((word) => word[form]).join(' ');

/** What the reading after Stop finds in the first [seconds] of [speech]. */
const finalText = (speech, lang, seconds) => joined(wordsIn(speech, lang).filter((word) => word.at <= seconds), 'final');

/** `state`: 'on', 'off' (no model on the device) or 'failed'. `lang` stays empty until a language is chosen or detected. */
function freshLive(speech, lang, state) {
  return { speech, state, lang, words: lang ? wordsIn(speech, lang) : [], kept: '', heard: 0, count: 0, settled: 0, readAt: 0, lag: USUAL_LAG, smaller: false };
}

/** Lets the recognizer hear up to [seconds]; true when there is something new to show. */
function listen(live, seconds) {
  const reached = seconds - live.lag;
  if (live.state !== 'on') {
    return false;
  }
  if (!live.lang) {
    if (reached < READING_EVERY) {
      return false;
    }
    live.lang = live.speech.detected;
    live.words = wordsIn(live.speech, live.lang);
  }
  while (live.heard < live.words.length && live.words[live.heard].at <= reached) {
    live.heard += 1;
  }
  return readAgain(live, seconds);
}

function readAgain(live, seconds) {
  const waited = seconds - live.readAt >= READING_EVERY;
  const fresh = live.heard > live.count;
  const atPause = fresh && live.words[live.heard - 1].ends;
  if (!(fresh && (waited || atPause)) && !(waited && live.settled < live.count)) {
    return false;
  }
  Object.assign(live, { settled: live.count, count: live.heard, readAt: seconds });
  return true;
}

/** From now on the speech is heard in [lang]; what is finished stays as it is until the reading after Stop. */
function changeLiveLanguage(live, lang, seconds) {
  const wanted = lang || live.speech.detected;
  if (!live.lang || live.lang === wanted) {
    live.lang = lang ? wanted : live.lang;
    live.words = live.lang ? wordsIn(live.speech, live.lang, live.words[0]?.sentence ?? 0) : [];
    return;
  }
  const starts = timesOf(live.speech).map((time) => time.start);
  const open = Math.max(live.words[0].sentence, starts.findIndex((start) => start >= seconds - live.lag - WINDOW_SECONDS));
  const finished = live.words.slice(0, live.count).filter((word) => word.sentence < open);
  live.kept = [live.kept, joined(finished, 'settled')].filter(Boolean).join(' ');
  live.words = wordsIn(live.speech, wanted, open);
  Object.assign(live, { lang: wanted, heard: 0, count: 0, settled: 0, readAt: 0 });
  listen(live, seconds);
}

/** What is settled and what may still change. */
function liveParts(live) {
  const settled = joined(live.words.slice(0, live.settled), 'settled');
  return { settled: [live.kept, settled].filter(Boolean).join(' '), open: joined(live.words.slice(live.settled, live.count), 'guess') };
}

function liveText(live) {
  const { settled, open } = liveParts(live);
  return [settled, open].filter(Boolean).join(' ');
}

const isSpeaking = (live, seconds) => timesOf(live.speech).some(({ start, length }) => seconds >= start && seconds <= start + length);
