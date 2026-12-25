# GlyphDraft: plan of M12 (closed 2026-12-25)

## M12 - The app in English, Russian and Hebrew

Goal: everything the app itself says is in the chosen language, Hebrew reads right to left, and another language is added by adding one text file. Released as `v0.11.0`.

DoD: the three languages run on Windows, Linux and Android; existing tests pass in English; UI tests cover the Hebrew direction; a test shows that each language has every text with the same values; the owner has tried Russian and Hebrew by hand (`docs/manual/m12.md`).

Agreed with the owner 2026-12-23:
- **Language:** English on first start, whatever the system's language is. Settings, General offers English, Russian and Hebrew; the choice is kept. No "System language" entry.
- **Texts:** Compose Multiplatform string resources, one file per language, with plural forms for Russian.
- **Errors and progress:** `core` and `engine` return a message key with its values in place of an English sentence; `ui` words it. Logs stay English.
- **Hebrew layout:** the screen is mirrored; the picture, the audio timeline, keys, prices and model names keep their direction. Recognized text keeps following its own language.
- **Not translated:** README, release notes, logs, prompts, product names, error details quoted from a service.
- **Who checks:** Claude drafts the Russian and Hebrew; the owner reviews them, the consent and price texts above all.

Tasks, one pull request each:
1. **Trial and base:** resources and the language setting, shown on Settings; check the switch without restart and the Hebrew resource code on Windows and Android.
2. **Screen texts:** move the texts of `ui` into resources (two pull requests if over about 800 lines).
3. **Messages:** message keys for failures and progress from `core`, `engine` and the apps.
4. **Lists:** language names, model packs, notes and terms of the online services.
5. **Russian and Hebrew:** the two files and the completeness test, which also compares the numbers in prices and terms (decision 0066).
6. **Right to left and fit:** mirroring on PC and phone, longer Russian texts, menus, system dialogs where the system allows it.
7. **Smoke script, docs and hand test;** then `/release 0.11.0`.
