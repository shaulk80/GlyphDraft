# 0038: Reading a window again when speech was left out

Date: 2026-12-03. Status: done, issue #92. Builds on decisions 0035 and 0037.

## Decision

A window that gave too little text is read again, and the longest reading wins (`SkippedSpeechReader`, `engine/speech`). Everything else is read as before.

- **Too little:** the window has 5 s of sound or more, the model heard speech, and it wrote fewer than 2 text ids per second of sound. Windows read whole had 2.5 and more, the Spanish windows that lost text 1.3 at most.
- **Read again** three ways: with the timestamp rules of OpenAI's code (`TimestampRules`); not told to write no times, but only words taken; and cut in two at the longest pause of the middle half.
- **Taken** only when more than 1.2 times as long as the first reading.

## What was tried

Base model, the long files of decision 0037 and the same clips joined in three other orders (5 minutes each, all eight languages).

| Variant | Result |
|---|---|
| Timestamps for every window | es 24.2 to 6.5, but zh 10.8 to 24.0, own en 8.9 to 15.0, short zh clips 7.6 to 20.0: **dropped** |
| Timestamps with OpenAI's resume, or resuming after any end time with sound left | the same: **dropped** |
| Retry short windows, one way only | improves; each way misses spots another finds |
| Retry short windows, three ways, longest wins | the best: **kept** |

Resuming at the last time inside the retry was not kept: it changed one file (es 10.4 to 8.7).

## Measured with the pipeline

Word error in percent (characters for zh), base. Files not listed have no short window and read as before.

| File | before | now |
|---|---|---|
| es, 10 min (the file of #92) | 24.2 | 7.3 |
| es, other orders | 40.0 / 30.7 / 23.8 | 9.5 / 10.4 / 7.5 |
| de, other order | 29.0 | 11.1 |
| zh, other order | 19.5 | 8.1 |

- Short clips (decision 0035), both models: every figure unchanged. small on four long files: unchanged.
- No file got worse: 41 long files, own voice among them.
- Time: only short windows cost more. A 5 minute file with 5 short windows of 14 took 47 s, its neighbours without any 27 s.
- Noise, melody and clicks without speech give a made-up sentence with base, before and after; the retry changed one of them to another made-up sentence (#93). Quiet noise and silence still give no text.

## Left open

- A window that lost only a little has enough ids and is not noticed.
- The thresholds come from clips that fail in a few places. A slow speaker with few pauses could be read again without need; the first reading then stays unless a retry is clearly longer.
- Cancel waits for the encoder run in progress (measured: 0.6 s base, 1.8 s small).
- Not run: Android, a long real recording compared by ear.
