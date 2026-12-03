# Audio format fixtures

One second of a 440 Hz tone (amplitude 1/8) in the formats the decoders meet. No voice, nothing recorded. `JvmAudioDecoderTest` reads them on the desktop; the debug `AudioProbe` of the Android app reads the same files on a device. WAV files are made by the test itself.

Made on 2026-12-03 with `ffmpeg` from its sine source (`-f lavfi -i "sine=frequency=440:sample_rate=<rate>:duration=1"`).

| File | Content |
|---|---|
| `tone-48k-mono.mp3` | MPEG-1, 48 kHz, mono, 64 kbit/s, no ID3 tag |
| `tone-44k-stereo.mp3` | MPEG-1, 44.1 kHz, stereo, 96 kbit/s, no ID3 tag |
| `tone-44k-tagged.mp3` | MPEG-1, 44.1 kHz, mono, variable bit rate, an ID3v2 tag with a title and a cover picture |
| `tone-22k-mono.mp3` | MPEG-2, 22.05 kHz: refused on the desktop |
| `tone.m4a`, `tone.ogg`, `tone.flac` | AAC, Vorbis and FLAC at 44.1 kHz: refused on the desktop, read on Android |
