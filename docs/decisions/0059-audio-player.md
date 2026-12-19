# 0059: The audio player, and how it jumps in an MP3 on a computer

Date: 2026-12-19. Status: proposed (M11 task 8; accepted by merging its pull request). Follows the owner's agreement of 2026-12-18 in `docs/plan.md` and the mock-up (`docs/mockups/m11/`). Completes 0034 and 0056.

## The trial: jumping in a one-hour MP3

The question was whether `javamp3`, which only reads forward, can start anywhere. Tried on a 10 minute speech MP3 (64 kbit/s, 44.1 kHz), joined six times to one hour, on a 17 s stereo clip of variable bit rate and on the fixtures:

- **It fails when it starts in the middle:** a frame uses bits that lie in the frames before it (up to 511 bytes back), and the library answers their absence with an index error.
- **One made-up silent frame in front, and a few frames of warm-up that are thrown away, solve it.** From then on the samples are exactly those of reading from the start (300 of 300 random places in each file). The files needed 3 to 8 frames of warm-up; ten are enough for the smallest frames there are.
- **The places of the frames are read once when the file is opened:** 139,350 frames in 20 to 30 ms. So the time shown is exact also with a variable bit rate, where an estimate from the file size is not.

So no other decoder is needed. The limits of `javamp3` stay (no MP3 below 32 kHz, decision 0034).

## Decision

1. **`AudioPlayer` is a seam in `core`** (load, play, pause, seek; one state to show). The host passes it to the UI like the decoder of pictures.
2. **Desktop: `JvmAudioPlayer`,** WAV and MP3, through `javax.sound` (part of the Java runtime). A pause keeps the place and closes the sound output; playing opens a new one there. So a headset that was plugged in meanwhile is used, and a paused app holds no device.
3. **Android: `AndroidAudioPlayer`** over `MediaPlayer`, which jumps in every format the device reads. It pauses when another app takes the sound and when the headphones are pulled out.
4. **It sounds only while its player is on the screen.** Settings, the image as the input, on the phone also the Result screen and leaving the app, pause it and keep the place. Turning the phone does not.
5. **It plays also while a recognition runs.** At the end it goes back to the start.
6. **A file that cannot be played says why at once,** with the message of the decoder, which on a computer names the formats it reads. Before, this came only with "Recognize".
7. **An audio file can be deleted or renamed on Windows while it is open** (`fileAudioInput` opens it through `FileChannel`).

## Accepted

- On the phone the text cannot be read while the audio plays until the workspace comes (tasks 10 and 11).
- An MP3 is read through once when it is chosen; a file on a slow network drive takes as long as copying it.
- Linux needs the ALSA library (`libasound2`) for the sound; without it the app says that there is no sound output.

## Checked

- Tests: the sound from any place is that of the whole file there, for MP3 (mono, stereo, variable bit rate) and WAV (16 and 24 bit, u-law); a jump reads only what it plays; play, pause, jump, end, another file, no sound output; click-throughs of both layouts with buttons, slider, menu and Ctrl+P.
- The real sound output on Windows, muted, with a one-hour MP3 and WAV: opened in 0.12 s and at once; after a jump the sound is heard within about 0.25 s at the asked place (up to 0.9 s while the whole engine test suite kept the processor busy); pause keeps the place, and the end goes back to the start.
- The app on the emulator: an MP3 of 10 minutes through the system's file picker, played, moved on, the phone turned, the app left and opened again. The debug probe plays WAV, MP3, M4A, Ogg and FLAC there.
- Not run: anything that a person heard, the packaged app on Linux, a real phone (hand test, task 9).
