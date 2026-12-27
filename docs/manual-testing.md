# GlyphDraft: manual testing

Steps for the owner to click through the app. Automated tests cover the logic and a scripted desktop click-through of the screens with fake pickers (`.\gradlew jvmTest :desktopApp:test testAndroidHostTest`); this file covers what only a person can judge: the real file dialogs, the look and feel, the layout at different sizes.

Status of this file: written during M1; the desktop part was rewritten for the one screen of M11 (2026-12-19), the Android part for the phone with its tabs (2026-12-23). The M2 checklist (real recognition, download, offline, release package) is `docs/manual/m2.md`, the translation checklist `m3.md`, the one for handwriting and the online reader `m4.md`, the one for audio `m5.md`, the one for the Android camera `m6.md`, the one for online translation `m7.md`, the one for the choice of the Claude model `m8.md`, the one for online speech recognition `m9.md`, the one for reading and translating with OpenAI and Gemini `m10.md`, the one for the studio screen on the PC and the phone `m11.md`, the one for the app in Russian and Hebrew `m12.md`, the one for many files in one run `m13.md`. The labels below are those of the app in English. Update the "Known gaps" list as tasks land.

While reviewing, write down every change you want (wording, layout, flow, missing screen). Each one is then done or filed as a GitHub issue.

## Before you start

Temporary files for manual testing live under **`C:\Vibe\z_tmp\GlyphDraftTests`** (decision 0003), outside the repo, so nothing from testing can end up in a commit. This applies to manual testing only; do not use `%TEMP%` for it.

- **Run commands from the repo root** (`C:\Vibe\GlyphDraft`): `gradlew` and the relative paths below need it.
- **Keep test files in the `files` folder**, never in the repo. Pick files from there in the dialogs and save "Save as…" output there too.
- Write your results next to them, for example `C:\Vibe\z_tmp\GlyphDraftTests\m1.txt`.

```powershell
$root = "C:\Vibe\z_tmp\GlyphDraftTests"

# data folder for the app (keeps the test run away from your real data)
$env:GLYPHDRAFT_DATA_DIR = "$root\data"

# test files
$files = "$root\files"
New-Item -ItemType Directory $files -Force | Out-Null
New-Item "$files\empty.png" -Force | Out-Null                     # empty file
fsutil file createnew "$files\big.png" 62914560 | Out-Null         # 60 MB of zeros (optional); needs an admin shell, skip if it fails
Copy-Item "C:\path\to\any\photo.jpg" "$files\photo.jpg"            # any PNG or JPEG you have
```

The environment variable lasts for that PowerShell window only; set it again in a new window. If you created a test file in the repo by mistake, delete it (`git status` shows stray files as untracked).

## Desktop (Windows, Linux)

Start: `.\gradlew :desktopApp:run` (first start compiles, about a minute). With an empty data folder the first "Recognize" asks to download the models it needs. The full click-through of the screen, its window, the preview, the player and the keys is sections A to I of `docs/manual/m11.md`; below are the checks that stay the same from one milestone to the next.

### 1. Start

| Do | Expect |
|---|---|
| Look at the window after the first start | Maximized, title "GlyphDraft"; menu bar File, Edit, Action, About; "Recognize", "Translate" and "Recognize + translate" are greyed out; "Drop an image here, or open one."; the language shows "Auto-detect" |
| Check `%GLYPHDRAFT_DATA_DIR%\logs\glyphdraft.log` | One line "GlyphDraft dev starting" |

### 2. Open an image (real file dialog)

| Do | Expect |
|---|---|
| Click "Open image…", then Cancel | Nothing changes, no message |
| Click it again, pick your photo | The picture, its name and size; "Recognize" can be pressed |
| Open a different file | The picture and the name change; a text that is there stays |
| Pick `empty.png` from the test-files folder | In the place of the picture: "The file is not an image this app can read (it reads PNG, JPEG, GIF and BMP)." |
| Pick `big.png` (60 MB; the limit is 50 MB, a file of exactly 50 MB is still accepted), if you made it | Red message: file too large, with the limit (the file is not read) |

The dialog should be the current Windows one (address bar, paste a path, favourites), belong to the app window, and show only image files (or have an "image files" filter). The last folder is remembered: the second dialog opens where the first one ended, and after a restart too (it is stored in `last-folder.txt` in the data folder). "Open audio…" does the same for WAV and MP3 files.

### 3. Recognize, copy and save

| Do | Expect |
|---|---|
| Open the language dropdown | "Auto-detect" first, then English, Russian, Hebrew, German, French, Spanish, Chinese, Japanese |
| Leave "Auto-detect", click "Recognize" | Progress in the pane "Text", then the text with the tag "English, detected" |
| Choose "Russian" for a Russian page, recognize again | The tag "Russian, chosen" |
| While it works, look at "Open image…", the dropdowns and "Settings" | All greyed out; "Cancel" stops the work |
| Click "Copy" in the pane "Text", paste into Notepad | The whole text with your changes; the message "Copied to the clipboard.", which goes by itself |
| Click "Save as…", save it, open the file | Suggested name `<image name>.txt`, for a translation `<image name>.<language>.txt`; the content equals the shown text; "Saved." |
| Click "Save as…" and cancel | No message, nothing written |
| Save into a protected folder such as `C:\Windows` (Windows may refuse or ask for admin rights), or over a file that another program has open and locked | Red message "Cannot save …", which stays until "Dismiss", and a line with `ERROR Cannot write` in the log file |

### 4. Window size

| Do | Expect |
|---|---|
| Make the window as small as it goes (940 x 600) | All four panes can be used; what does not fit scrolls |
| Maximise it | The panes take the whole window |
| Close it and start again | The same place and size, or maximized again |

### 5. Settings

| Do | Expect |
|---|---|
| Click "Settings" | Tabs on the left: General, Reading, Speech, Translation, API keys, About; General is open with the language of the app, the theme and the languages to start with. On Android a list of the same pages, each with a line on what is set, and Back goes from a page to the list |
| Click through the tabs | Reading, Speech and Translation each say where the step is done, whether you agreed to send data to the chosen service and which models are installed; About shows the version ("GlyphDraft dev" when started with gradle; the packaged app shows the real version, Android shows it too) and the credits |
| In Reading choose "Online: OpenAI", then "Enter a key" | The page says that the image leaves the device; "API keys" opens, with one field for each service, and says that OpenAI is used for Reading. On Android Back leads to Reading again |
| After agreeing to send data to a service, open "API keys" and click "Withdraw" under that service | "You are asked before anything is sent to … for the first time."; the next time, in any step, the app asks again |
| In General choose "Русский", then "עברית", then "English" | All words change at once; in Hebrew the screen goes from right to left |
| Choose Dark, then Light | The whole window switches at once; "System" follows Windows |
| In General set "Language of the text" to "Hebrew", go Back | Home dropdown shows Hebrew |
| Restart the app | Theme, language of the app and language of the text are kept (`<data>/settings.properties`) |
| With one speech model installed, look at Speech, "Models on this device" | The installed speech model says "Installed" and has "Remove"; the other offers "Download" |
| With both speech models installed | Each says "In use" or has "Use this model"; "Use this model" switches at once and survives a restart; recognizing audio then uses the chosen one (the time shows it) |
| Click "Remove" on a speech model, then "Cancel" | Nothing is deleted. The same with "Remove": the dialog names the model, the space freed and, for the last speech model, that audio cannot be read; afterwards the notice "Removed ..." appears, the model offers "Download" again and its folder under `<data>/models/speech` is gone |
| Remove the model that was chosen | The other one is in use; after downloading the removed one again the more accurate one is used (the choice was forgotten) |

## Android

Needs the emulator or a real device with USB debugging. Paths below are for this machine. Copy the leading `& ` of the commands too: without it PowerShell reads the quoted path as a string and fails with "Unexpected token '-avd'". Run the `$sdk = ...` line first in every new window.

```powershell
$sdk = "C:\Users\Admin\AppData\Local\Android\Sdk"
# emulator (leave it running; remove -no-window to see the screen):
& "$sdk\emulator\emulator.exe" -avd Medium_Phone_API_37.0 -no-audio
# in another terminal:
.\gradlew :androidApp:assembleDebug
& "$sdk\platform-tools\adb.exe" install -r androidApp\build\outputs\apk\debug\androidApp-debug.apk
& "$sdk\platform-tools\adb.exe" shell am start -n com.glyphdraft.app/.MainActivity
```

### Checks

| Do | Expect |
|---|---|
| Start the app | Status bar clock and icons are dark on the light background (this was a bug in v0.0.1) |
| Switch Settings → General → Dark | Status bar icons turn light |
| On the tab Source tap "Choose image…" | The system photo picker opens (on some devices the document picker). Choose a photo and confirm; it shows with its name and size. The name may be the provider's own (for example `35.png`), not the original file name. Cancel (Back key or X) changes nothing and shows no message |
| Tap "Recognize" | The tab Text opens with the text and the tag of its language |
| Tap "Copy" | Banner "Copied to the clipboard."; Android shows its clipboard preview |
| Tap "Save" | The system "save" screen opens with the suggested name `<image name>.txt`. Save: banner "Saved." and the file contains the text (UTF-8). Cancel with the Back key: no banner |
| Press the system Back key | It folds the options if they are unfolded, goes from Text or Translation to Source, and leaves the app from there; from Settings it goes back one screen. While recognition is running it cancels the recognition instead |
| Tap the line with the languages | The options unfold below it and the tabs move down; the buttons at the bottom stay. "Recognize" folds them again |
| Tap into the text | Above the keyboard only the title, the tabs and the text show |
| Change the text, press Home, run `& "$sdk\platform-tools\adb.exe" shell am kill com.glyphdraft.app`, open the app again | The text with the change and the translation are there; a notice names the file to choose again |
| On the tab Text with a file chosen | The picture or the player is above the text; the line with its name folds it away; on its side the phone has it left of the text |
| Rotate the device in each tab (also while the picker or the save screen is open) | Nothing is lost: same tab, image, language and text. A result chosen in the picker after rotating still arrives |
| Check the top and bottom edges | Content is not hidden under the status bar or the gesture bar |
| Try a small and a large phone, and a tablet if you have one | Layout stays readable |

### Known gaps (Android)

- Tried on one real phone (Redmi Note 11, Android 13, `v0.4.0`, results in `docs/manual/android-device.md`); the emulator is API 37.
- When Android closes the app in the background, the image or audio has to be chosen again (decision 0061).
- Theme and default language are kept (since M2); the real checks are in `docs/manual/m2.md`.

## When something looks wrong

- Desktop log: `<data folder>\logs\glyphdraft.log`.
- Android log: `& "$sdk\platform-tools\adb.exe" logcat -s AndroidRuntime` right after a crash.
- Send me the step number, what you saw and what you expected, or file a GitHub issue.

## Results

Results of each round are recorded per milestone in `docs/manual/` (`m1.md`, then `m2.md` and so on), in the session the owner reports them. A new milestone gets its own file when it starts, with steps taken from the exact labels in the UI (read from the source) and a table: step, expected, result, date.
