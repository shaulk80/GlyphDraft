# 0080: The screen for recording, as built

Date: 2027-01-02. Status: proposed (M14 task 6; accepted by merging its pull requests). Carries out 0077 over the recorder (0078) and the live recognizer (0079). This file holds only what 0077 does not say, or what came out otherwise.

## Decision

1. **The voice detector is asked for with the speech model,** in the one question for all missing models. Whoever has a speech model from an earlier version is asked once for the detector alone (2.2 MB) and can record without live text instead; the recording is then still written down after Stop.
2. **The plan is made before the recording and does not change:** live text or not, written down or not, translated or not (`RecordingPlan`). The screen says what comes after Stop by it.
3. **The second reading starts when the live recognizer has let go of its models,** never beside it: each needs more than a gigabyte. The screen shows the second reading at once; the models can take a few seconds to go.
4. **A recording is the chosen audio file until another one takes its place,** then it is deleted, saved or not. An unsaved one is asked about also when an audio file is dropped on the window or a result of the batch is opened in the studio. Opening a picture does not touch it.
5. **Closing the app asks through `AppExit`,** before the window goes. "Save recording…" ends the recording without writing it down; a cancelled save dialog keeps the app open, with the recording and its draft.
6. **Time and loudness are apart from the state of the app.** They change ten times a second, and only what shows them is drawn again.
7. **A draft of a few words can have no language yet** (less than 3 s of speech). Then the language of the written text is taken; the second reading decides.
8. **Files are called "Recording 2027-01-02 14-32.wav",** in the language of the app.

## Other than in the mock-up

- The line under a draft says that it was written on this device, not that "the audio was not sent": after a cancelled reading by a service a part of the audio may have been sent.
- When both kinds of models are missing, the third answer is "Record without them", not "Only record": a service can still write the recording down.
- The tip about the smaller model shows only while another model than the smallest is at work.
- "Batch processing" stays in the empty pane for audio.

## Accepted

- The live text cannot be selected with the mouse; "Copy" takes all of it.
- In the smallest window (940 x 600) a hint leaves two lines for the live text. The line between the panes can be moved.
- On Linux a recording that the user does not save is deleted like on Windows, but this was not tried.

## Checked

- `RealRecordingTest` on Windows, with the real models, the screen and the recorder, and a clip at speaking speed in place of the microphone: live text, the second reading, the translation into German, "Save recording", and leaving the app in the middle of a recording; no recording stayed behind.
- Tests with made-up recorders and recognizers: the questions and their answers, missing models, a recording that ends by itself or cannot be finished, cancelling the second reading, another language while recording, the hints, scrolling, closing.
- The screens drawn into files and looked at: English (1440 x 900), Hebrew (1200 x 800), Russian in dark at 940 x 600. This showed that "Newest words" stood there although all the text was visible; it has a test now.
- The built app on Windows: it starts, deletes a recording left behind, and ends when its window is closed.
- The owner with the real microphone on Windows, 2027-01-02: it works (`docs/manual/m14.md`).
- Not run: a microphone that is unplugged, blocked or taken, the system's save dialog, Linux. 30 minutes: below.

## Measured in the package (task 7, 2027-01-02)

The Windows package, its jars unchanged, on a desktop of its own; a sound card made for the test (`javax.sound` takes one from a jar beside the app) gave it a clip at speaking speed, and its buttons were pressed from inside the process. Another program used about half of the processor meanwhile.

- **30 minutes of Russian (`ru-own30`), translated into English:** no sound lost, small kept to the end, the screen answered within 7 ms. Memory level, 3.9 GB committed at most. The second reading took 7 min 12 s, the translation 1 min 40 s. After closing nothing was left in `recordings`.
- **The second reading was no more exact than the draft:** 8.5 % and 8.4 % of the words wrong, counted plainly (digits for numbers are wrong, so this is not the figure of 0079). This is what the spike found for most languages; the gain is in what a draft leaves out, as in Chinese. The README says so, and the texts on the screen no longer promise a more exact text (owner, 2027-01-02).
- **5 minutes of English while the full build ran:** base took over after about a minute and a half and the screen said so; the recorded file was bit for bit the clip. "Go on recording" and "Close without saving" did what they say, and nothing was left behind.
