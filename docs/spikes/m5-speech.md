# M5 task 3: speech engine spike

Date: 2026-12-03. Code: `spikes/speech` (stand-alone Gradle build, not part of the product build). Gate: decision 0032.

## How to run

From the repository root, in PowerShell:

```
python -I spikes/speech/download.py                 # models.tsv into data/spike-models/m5, SHA-256 checked
.\gradlew -p spikes/speech installDist deviceJars
$env:NUMBERS = 'spikes\speech\numbers.tsv'
spikes\speech\build\install\speech-spike\bin\speech-spike.bat data\spike-models\m5\base data\spike-readings\m5\base.tsv engine\src\test\resources\fixtures\speech $env:GLYPHDRAFT_PRIVATE_SPEECH_DIR
python -I spikes/speech/report.py                   # tables; "diff small" lists the differences of the synthetic clips
```

Switches (environment variables): `THREADS` (4), `QUICK=1` (one clip per language, no "no speech" inputs), `ARENA=0`, `PREPACK=0`, `STAGES=1` (peak memory after each stage). On the emulator: the `deviceJars` and the `classes.jar` of the ONNX Runtime AAR go through `d8`, the two x86_64 libraries of the AAR are pushed beside the dex, and `app_process` runs `spike.MainKt`.

Machine: Windows 10, i5-10600K, 4 ORT threads, ONNX Runtime 1.32.0. Emulator: AVD `Medium_Phone_API_37.0` on the same machine, x86_64, 4 GB. No real phone.

## Engine candidates

| Candidate | License | Result |
|---|---|---|
| Whisper int8 ONNX (`Xenova/whisper-*`), our own code on the ONNX Runtime we ship | models: Apache 2.0 on the hub card | **Run, works** on the desktop and the emulator. No new library. The spike needed a log-mel spectrogram, a byte-level BPE decoder and a greedy loop, about 300 lines. |
| sherpa-onnx 2.0.3 | Apache 2.0 | **Not run.** JVM jar plus one native jar per desktop platform (8 to 13 MB) and AARs, on the GitHub release (Maven Central not checked). The plain AAR brings its own ONNX Runtime; there is a `static-link-onnxruntime` AAR (40 MB) that avoids the clash by carrying a second copy. |
| whisper.cpp 1.9.6 | MIT | **Not run.** Its build releases carry Windows and Linux binaries; no Android library was among the files listed. We would need our own JNI layer and three native builds. |

## Accuracy

Mean error over the clips, in percent: words for en, ru, he, de, es, fr; characters for zh, ja. Lower case, no punctuation, ё as е, and the digits the models wrote turned into words by `numbers.tsv` (only the forms that occurred). In brackets: clips whose language the model detected. The error figures are with the language **given**. `fp32enc` is base with the full precision encoder and the int8 decoder.

| Set | Language | tiny | base | base fp32enc | small |
|---|---|---|---|---|---|
| own voice | en | 53.0 (3/4) | 11.2 (4/4) | 10.5 (3/4) | **4.6** (4/4) |
| own voice | ru | 48.1 (4/4) | 21.0 (4/4) | 19.6 (4/4) | **4.8** (4/4) |
| own voice | he | 73.3 (2/4) | 61.1 (2/4) | 53.9 (2/4) | **35.2** (2/4) |
| synthetic | en | 8.1 (4/4) | 2.0 (4/4) | 2.2 (4/4) | 2.1 (4/4) |
| synthetic | ru | 20.0 (4/4) | 16.1 (4/4) | 13.1 (4/4) | 5.4 (4/4) |
| synthetic | he | 71.0 (4/4) | 45.4 (4/4) | 44.1 (4/4) | 29.4 (4/4) |
| synthetic | de | 33.8 (4/4) | 9.0 (4/4) | 8.4 (4/4) | 3.7 (4/4) |
| synthetic | es | 25.0 (4/4) | 5.7 (4/4) | 7.2 (4/4) | 0.0 (4/4) |
| synthetic | zh | 28.1 (4/4) | 30.4 (4/4) | 23.3 (4/4) | 2.1 (4/4) |
| synthetic | ja | 32.9 (4/4) | 15.4 (4/4) | 15.2 (4/4) | 11.6 (4/4) |
| synthetic | fr | 275.6 (1/4) | 209.4 (2/4) | 283.2 (2/4) | 32.1 (2/4) |

- **Chinese on tiny and base comes out in traditional characters**, which counts as errors against the simplified texts. After conversion to simplified (Windows `StrConv`, not part of the spike code): tiny 23.1, base 10.5, base fp32enc 9.5, small 2.1.
- **French does not measure the model.** `fr-02` and `fr-03` are read badly by all three sizes (over 100 % is a repetition loop) and `fr-01` and `fr-03` are taken for English. The other two clips read at 4.3 and 2.8 % on small. The likely cause is the synthetic voice (`serena`, French), not verified: nobody has judged its accent by ear. *Later the same day the clips were made again with the Gemini voice: tiny 30.4, base 14.5, small 1.9, all detected as French (decision 0032). The French row above is of the first clips.*
- **Hebrew** detection fails on the owner's voice half of the time with every size (small: `he-01` as Armenian, `he-03` as Russian), so the app must let the user give the language.
- Four clips per language and one speaker per set: read these as a ranking and a rough level, not as exact figures.

## Invented text on silence

Every size writes something on speech-free input: `you`, `1.5%`, subtitle credits in Russian, "thanks for watching" in Japanese, and loops of up to 224 tokens. The no-speech probability separates base and small on what was tried:

| Model | Fixture `silence-01` | Generated zero and noise inputs | Highest on any speech clip |
|---|---|---|---|
| tiny | 0.79 | 0.39 to 0.93 (**overlaps speech**) | 0.49 |
| base | 0.90 | 0.83 to 0.95 | 0.13 |
| small | 0.85 | 0.77 to 0.92 | 0.54 (`he-01`, own voice) |

The pause clips (8 s of silence in the middle) had no invented text on base and small, as far as their error figures show. OpenAI's own rule (no-speech above 0.6 **and** mean log probability below -1) would miss `you` on small (-0.94), so task 6 needs: no-speech above about 0.65 alone, an energy check before the model for plain silence, and a repetition guard.

## Size, speed, memory

Download is encoder plus merged decoder plus 1 MB of vocabulary. Real-time factor: time for one full 30 s window of English (about 110 tokens) divided by 30 s. Memory: peak working set of the whole process (JVM or ART, no app UI).

| Model | Download | Desktop factor | Emulator factor | Desktop memory | Emulator memory |
|---|---|---|---|---|---|
| tiny | 42 MB | 0.06 | 0.13 | 0.8 GB | 0.7 GB |
| base | 78 MB | 0.08 | 0.14 | 1.2 GB | 1.2 GB |
| base fp32enc | 137 MB | 0.05 (48 tokens only) | not run | 1.3 GB | not run |
| small | 250 MB | 0.16 | 0.31 | 2.6 GB | 2.4 GB |

- On the desktop an hour of audio takes about 5 minutes with base and 10 with small. A phone CPU is not measured; the emulator runs on the desktop CPU and says nothing about it.
- **Memory is mostly the encoder.** Peak after loading, after the encoder, after the first decoder step: base 253, 848, 995 MB; small 538, 1948, 2225 MB.
- Turning off the ORT arena (`ARENA=0`) saves 150 to 500 MB and makes a window 1.6 to 1.8 times slower; turning off prepacking changes nothing. Other exports (fp16, fused attention) were not tried.

## Audio decoding

Android: `MediaExtractor` and `MediaCodec` read WAV, MP3, M4A (AAC), Ogg and FLAC with no library (platform feature, not run in this spike).

Desktop: `javax.sound` reads WAV only. Pure Java decoders, licenses from the Maven Central POMs and the repositories (2026-12-03). The allow-list is Apache 2.0 and MIT.

| Format | Library | License | Usable |
|---|---|---|---|
| MP3 | `fr.delthas:javamp3` 1.0.1 (39 KB) | MIT | yes; the repository is archived (2023) |
| MP3 | JLayer | LGPL | no |
| M4A (AAC) | `de.sfuhrm:jaad` 0.8.7 (596 KB) | declared "Public Domain" | **no**: the label is doubtful, see below |
| FLAC | `org.jflac:jflac-codec` | LGPL 2.1 | no |
| FLAC | `com.io7m.flannel` | LGPL 2.1 and Apache 2.0, archived | no (LGPL parts) |
| FLAC | Nayuki FLAC-library-Java | GPL 3.0 | no |
| Ogg Vorbis | `org.jcraft:jorbis` | LGPL | no |
| Ogg Vorbis | `de.jarnbjo:j-ogg-all` | its own "free use with attribution" text | only after review |
| Ogg Opus | Concentus (`io.github.jaredmdobson:concentus`) | BSD 3-clause | only with a new allow-list entry |

**JAAD's origin.** Of the 124 fields of the SBR structure in FAAD2 (`libfaad/sbr_dec.h`, GPL 2 or later, Nero AG), 112 appear under the same names in JAAD's `aac/sbr/SBR.java` (compared 2026-12-03, sources read only). That points to a port of GPL code, which a "Public Domain" label by the porter would not free. It is not a legal finding, but it is reason enough not to ship it. JCodec (declared FreeBSD) carries a copy of JAAD, so it is no way around. The headers of the JAAD files read (`HCR`, `RVLC`, `Decoder`, `SBR`) have no copyright or license notice.

**AAC patents.** The Via LA AAC pool says developers of end-user decoder products need a license ([programme page](https://www.via-la.com/licensing-programs/aac/), found by search, not read in full). This concerns any AAC decoder we would ship, not the decoder of an operating system or one the user installed. No source settled whether the AAC-LC patents have expired.

**No decoder was run.** Reading real MP3 files with `javamp3` is the first thing task 5 must do. The origin of `javamp3`'s code has not been checked either; task 5 does that too.

## Not measured

A real phone; Linux; audio longer than one window (cutting at pauses, joining, memory over time); beam search and temperature fallback (greedy only); the effect of int8 on small (no full precision run of it); a larger or Hebrew-tuned model for Hebrew; sherpa-onnx and whisper.cpp speed and accuracy.

## Result

Our own code on the ONNX Runtime we ship works, so no new engine library is needed. small is far more accurate than base for ru, zh, de, es and Hebrew, at 250 MB and about 2.4 GB of memory; base fits the 150 MB ceiling and 1.2 GB. Hebrew is poor with both. See decision 0032.
