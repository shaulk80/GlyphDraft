# 0034: Audio decoding, and what `javamp3` turned out to read

Date: 2026-12-03. Status: **accepted** by the owner on 2026-12-03 (M5 task 5). Builds on decision 0032.

## Seam

- `AudioDecoder` (`engine/speech`) opens an `AudioInput` as `AudioSamples`: 16 kHz mono floats in pieces, with the length when the file tells it. `JvmAudioDecoder` and `AndroidAudioDecoder` give a `PcmSource` (the file's own rate and channels); `ResampledSamples` mixes the channels and resamples with our windowed sinc (`Resampler`), the same on both.
- Desktop: the format is told by the content. WAV through `javax.sound` (8 to 32 bit, float, A-law, u-law), MP3 through `javamp3`; anything else is refused with a message that names WAV and MP3.
- Android: `MediaExtractor` and `MediaCodec` decide; nothing the device can read is refused. A file it cannot read gets a message that names WAV, MP3, M4A, Ogg and FLAC.

## `javamp3` 1.0.1 (MIT)

- **Origin.** The layer III code carries the comments of PDMP3 word for word. PDMP3 (Krister Lagerström) is released into the public domain (Unlicense), so this is no copyleft problem. No sign of another source was found; not a legal finding.
- **MPEG-1 only** (32, 44.1, 48 kHz), as its README says. It does not check: an MPEG-2 file would come out as noise. **The desktop therefore refuses MP3 below 32 kHz** and says to convert to WAV. Android reads them. Speech is often saved at these rates (dictaphones, low bit rates, some speech synthesis).
- **Framing is ours** (`Mp3FrameStream`, `Mp3Layout`): the library takes any pair of sync bytes for a frame, also inside the cover picture of an ID3 tag, and fails with an index error on a cut-off frame. It gets whole frames only.
- **Accuracy** against `ffmpeg`'s decode, after resampling to 16 kHz (4 committed speech clips encoded with LAME, 2026-12-03): 64 to 128 kbit/s mono and 192 kbit/s stereo 41 to 75 dB, joint stereo 41 to 53 dB, **32 kbit/s at 48 kHz only 17 to 26 dB** (up to 19 of 143 tenth-seconds below 20 dB). The last is audible distortion, a fault of the library that we did not look for; its effect on recognition is not measured (no recognizer yet).

## Low-rate MP3 on the desktop

**Keep the refusal for `v0.4.0`** and put it into the README (task 9). Look at it again if the hand test (task 10) runs into it. The other way, not taken now: replace `javamp3` by our own Kotlin port of `minimp3` (CC0; MPEG-1, 2 and 2.5), a task of its own and a large piece of signal processing (likely more than a thousand lines; an estimate).

## Measured

A 10 minute MP3 (64 kbit/s, 44.1 kHz) decodes in 3.7 s on the desktop (i5-10600K) and in 34 to 42 s on the emulator, there almost all of it in `MediaCodec` (about 1.7 ms per buffer; resampling 1.4 s). Looked at again with the recognizer in task 8.
