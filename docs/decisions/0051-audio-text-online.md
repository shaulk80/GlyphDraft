# 0051: The text of audio may be translated online

Date: 2026-12-12. Status: proposed (M9 task 2; accepted by merging its pull request). Follows the owner's decision of 2026-12-12 in `docs/plan.md`. Replaces point 7 of 0045 and "audio text stays on the device" of 0046. Point 2 is replaced by 0060.

## Decision

1. **The chosen online translator takes the text of audio too**, also text heard on the device. The device stays the default for translation.
2. **A consent of its own.** Each translator is asked once for text from images (`translationConsents`) and once for text from audio (`audioTranslationConsents`); neither answer counts for the other. So a user who agreed under 0046 is asked again before the text of speech is first sent. The question names text from audio and says that only the text goes to the translator. A "no" sends nothing and the text is not translated; it is not translated on the device instead.
3. **A long line is cut at sentence ends.** A transcript has a blank line only where there was a long pause, so an hour of steady speech can be one line, and a request is not cut inside a paragraph (0045, point 5). A line over 9,000 characters that is a paragraph by itself is now cut at sentence ends (between words where there is none), with the splitters of the on-device translator; the translated parts are joined into one line again, without spaces in Japanese and Chinese.

The audio itself is still not sent: online recognition is a later task of M9, with its own consent (0050).

## Checked

- Controller tests (both consents, a "no", a yes for one kind only), the settings file, the cutting and joining, and a desktop click-through from audio to translation with a fake translator.
- Not run: a real call with a transcript. How Haiku takes one line of 9,000 characters is not measured; it has to answer with one line (0045, point 2). No test sends such a line to the real service yet; a call costs money, so it waits for the owner's word.
