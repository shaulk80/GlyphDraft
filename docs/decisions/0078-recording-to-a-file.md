# 0078: Recording from the microphone into a temporary file

Date: 2027-01-01. Status: proposed (M14 task 4; accepted by merging its pull request). Carries out the agreement in `docs/plan.md` and 0077; the studio screen comes with task 6.

## Decision

1. **`AudioRecorder` is a seam in `core`:** `check` (may a recording start, without opening the microphone, so that it can come before the questions of 0077), `start`, and a `RunningRecording` with one state to show and `stop`. A finished `Recording` is an `AudioInput` like any audio file.
2. **The default microphone through `javax.sound`,** mono, 16 bit, 16 kHz: what the speech models take, 1.9 MB a minute. The line holds 2 s, so a busy computer loses nothing. Only what is there is read: asking for more would wait for ever on an unplugged microphone.
3. **Windows is asked for two things that `javax.sound` does not tell** (through JNA, which the app has): whether the privacy settings keep the microphone from apps, for an app may then get silence instead of an error; and the name of the default microphone. On Linux the name is not known.
4. **A recording ends by itself** when the microphone gives nothing for 3 s, when less than 50 MB are free on the disk (looked at before the start and every 5 s), or when the file cannot be written. What there is until then is kept, and the state says why it ended.
5. **No sound** means nothing above -60 dB for 5 s. This is a hint; the recording goes on.
6. **Each recording has a folder of its own** in `<data>/recordings/`, with a lock file that the app holds for as long as the recording is needed. At the start the app deletes every folder that nobody holds, so a second window does not delete the recording of the first.
7. **WAV, folder and recorder are shared with Android,** only the microphone is not (part 2).

## Accepted

- The live recognizer gets the sound in task 5; until then the recorder only writes the file.
- "Save recording" and what happens on closing come with the screen (task 6). Until then the app only cleans up; nothing in it starts a recording.
- A WAV file ends at 2 GB, which is 18 hours; the recording then stops as in point 4.
- The texts name the Windows setting in the words of Windows 10; Windows 11 words it a little differently.

## Checked

- Tests with a made-up microphone on a made-up clock: every sample until Stop is in the file, silence, a lost microphone, a full disk, a start that fails and leaves nothing behind, the clean-up beside a recording in use.
- The owner's microphone (Realtek, Windows 10), with the owner's consent: 20 s recorded and read back, then deleted. The quietest moments were at about -50 dB, 10 dB above the limit of point 5.
- The packaged app on Windows: it deleted a recording left behind and kept one that another process held.
- Not run: a microphone pulled out, blocked by Windows or taken by another app; a disk that is really full; Linux with a microphone.
