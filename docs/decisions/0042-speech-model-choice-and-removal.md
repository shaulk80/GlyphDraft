# 0042: Choosing and removing a speech model

Date: 2026-12-06. Status: **accepted** by the owner (issue #100, found in the first test on a real phone, `docs/manual/android-device.md`).

- **Problem.** With both speech models installed the app always used the more accurate one (decision 0041, point 2). On the Redmi Note 11 that one took 3:33 for 5 minutes against 1:19 for the smaller one, and a user who had downloaded both could neither choose the faster one nor free the space of the other without clearing all app data.

## Decision

1. **A setting `speechModel`** (`Settings`, `settings.properties`): the id of the speech pack that hears audio. Without it, or when that pack is not installed, the most accurate installed one is used, as before. Nobody is asked to choose: the list in Settings, "Language models", shows "In use" or "Use this model" for each speech model only while two are installed.
2. **A speech model can be removed** from the same list ("Remove", after a confirmation that says how much space is freed, that it can be downloaded again, and, for the last speech model, that audio cannot be read until one is downloaded). `ModelInstaller.remove` deletes the files of the pack that no other installed pack needs. Removing the chosen model forgets the choice. A failure (a file that cannot be deleted) is shown, not thrown.
3. **Speech models only for now.** The models of images and of translation are held open by their engines (ONNX sessions, Tesseract), so removing them needs the engines to let go first; that is a separate change. #100 was closed on 2026-12-06 without it; a new issue if storage becomes a problem.
4. `SpeechRecognizer.recognize` takes the chosen pack as a parameter `model`; the controller passes the setting, so the engine does not read settings.

Not chosen: a choice per language (no case for it yet); removing by deleting a folder by hand (the release APK cannot be reached without root).
