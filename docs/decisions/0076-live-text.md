# 0076: Live text from the microphone

Date: 2027-01-01. Status: **accepted** by the owner on 2027-01-01 (M14 task 2, the gate: go). Evidence: `docs/spikes/m14-live-text.md`.

## Context

M14 goes on with live text only if the text comes within about 5 s after a phrase, the model keeps up for 30 minutes and the draft can be followed. Otherwise the app records first and writes down after Stop.

## Measured

Owner's computer (i5-10600K), Whisper small: the text of a phrase is there 2.6 to 3.4 s after its end (median; 95 % within 4.6 to 6.6 s). 30 minutes of Russian with a translation model beside it: no growing delay, 3.3 GB. Of the words shown, 4 to 17 % change later. Counted for a computer half as fast, small is 7 to 8 s behind and base 3 to 4 s.

## Decision

1. **Go:** live text on the computer, as a draft.
2. **How it is read:** the open window is read again after every 3 s of new speech and at each pause of 0.5 s; at a pause after 10 s or more it is finished. A reading in the middle of a phrase starts only when the recognizer is free, so a slow computer falls behind by seconds, not more and more.
3. **The model:** the installed one that the settings use; where small is too slow, base if it is installed. How "too slow" is found (for example from the time of the first readings) is part of task 5. With base the window is 15 s, which was more exact in Spanish.
4. **The voice detector Silero VAD** (MIT, 2.2 MB, about 4 ms per second of sound, on the ONNX Runtime the app has) finds the pauses, and nothing without speech is read. This keeps the made-up sentences of #93 out of live text. Whether it also helps with files is a question for #93, not for M14.
5. **On the screen:** everything is shown at once; what two readings in a row agree on in the normal colour, the rest in grey. The mock-up (task 3) shows it.
6. **The second reading after Stop stays.** In Chinese the draft lost a whole sentence in 4 of 5 places.
7. **The language:** the screen asks the user to choose it. Without a choice it is detected after 3 s of speech, and can be changed while recording. The owner's Hebrew was taken for Russian in 2 of 4 clips.

Not chosen: each phrase read by itself (German, Chinese and English get much worse); drafts by base and the finished text by small (a second sooner, but 25 to 69 % of the words change, and both models are in memory).

## Consequences

- Small keeps the recognizer busy 60 to 85 % of the time and uses about 3 of 12 threads. A translation beside it (M15) fitted in; anything larger may not.
- Memory: 3.3 GB with small and a translation model, 2.1 GB with base. A computer with 8 GB gets tight with small (as in 0075).
- Hebrew stays poor (#101): more than a third of the words are wrong, live or not.
- Open until tasks 4 and 5: a real microphone, Linux, and a computer that really is slow.
