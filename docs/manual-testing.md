# GlyphDraft: manual testing

Steps for the owner to click through the app. Automated tests cover the logic and a scripted desktop click-through of the screens with fake pickers (`.\gradlew jvmTest :desktopApp:test testAndroidHostTest`); this file covers what only a person can judge: the real file dialogs, the look and feel, the layout at different sizes.

Status of this file: written during M1, updated after task 6 (Android pickers). The M2 checklist (real recognition, download, offline, release package) is `docs/manual/m2.md`, the translation checklist `m3.md`, the one for handwriting and the online reader `m4.md`, the one for audio `m5.md`, the one for the Android camera `m6.md`, the one for online translation `m7.md`, the one for the choice of the Claude model `m8.md`, the one for online speech recognition `m9.md`, the one for reading and translating with OpenAI and Gemini `m10.md`. Update the "Known gaps" lists as tasks land.

While reviewing, write down every change you want (wording, layout, flow, missing screen). M1 is done when each one is done or filed as a GitHub issue.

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

Start: `.\gradlew :desktopApp:run` (first start compiles, about a minute).

### 1. Home screen

| Do | Expect |
|---|---|
| Look at the window after start | Title "GlyphDraft", "Settings" top right; card "1. Image" says "No image chosen yet."; language shows "Auto-detect"; "Recognize text" is greyed out |
| Check `%GLYPHDRAFT_DATA_DIR%\logs\glyphdraft.log` | One line "GlyphDraft dev starting" |

### 2. Choose image (real file dialog)

| Do | Expect |
|---|---|
| Click "Choose image…", then Cancel | Nothing changes, no message |
| Click it again, pick your photo | Card shows file name and size in bytes; button now says "Choose another image…"; "Recognize text" is enabled |
| Click "Choose another image…", pick a different file | The name changes |
| Pick `empty.png` from the test-files folder, then "Recognize text" | Red banner "The image 'empty.png' is empty."; you stay on Home; "Dismiss" removes the banner |
| Pick `big.png` (60 MB; the limit is 50 MB, a file of exactly 50 MB is still accepted), if you made it | Red banner: file too large, with the limit (the file is not read) |

Retest of the first round's findings: the dialog should now be the current Windows one (address bar, paste a path, favourites), parented to the app window, with only image files shown (or an "image files" filter). The last folder is remembered: the second dialog opens where the first one ended, and after a restart too (it is stored in `last-folder.txt` in the data folder). Check all three.

### 3. Language and recognize

| Do | Expect |
|---|---|
| Open the language dropdown | "Auto-detect" first, then English, Russian, Hebrew, German, French, Spanish, Chinese, Japanese |
| Leave "Auto-detect", click "Recognize text" | Spinner and "Cancel" for under a second, then the Result screen: "Language: English (detected)" and fixed sample text naming your file |
| Back, choose "Russian", recognize again | "Language: Russian (chosen)" |
| Click "Recognize text" and quickly "Cancel" | Back to idle on Home, no result screen. The stub only takes 0.8 s, so you may need a few tries |
| While the spinner shows, look at "Choose another image…", the dropdown, "Settings" | All disabled |

### 4. Result screen

| Do | Expect |
|---|---|
| Select text with the mouse | It highlights and can be copied with Ctrl+C |
| Click "Copy", paste into Notepad | The full text is pasted; a blue banner "Copied to the clipboard." |
| Click "Save as…" | Save dialog with the suggested name `<image name>.txt` |
| Save it, open the file | Content equals the shown text; banner "Saved." |
| Click "Save as…" and cancel | No banner, nothing written |
| Click "Save as…" and save into a protected folder such as `C:\Windows` (Windows may refuse or ask for admin rights), or over a file that another program has open and locked | Red banner "Cannot save …", and a line with `ERROR Cannot write` in the log file |
| Click "← Back" | Home, with your image and language still chosen |

### 5. Settings

| Do | Expect |
|---|---|
| Click "Settings" | Tabs on the left: General, Reading, Speech, Translation, API keys, About; General is open with the theme and the languages to start with. On Android a list of the same pages, each with a line on what is set, and Back goes from a page to the list |
| Click through the tabs | Reading, Speech and Translation each say where the step is done, what you agreed to send and which models are installed; About shows the version ("GlyphDraft dev" when started with gradle; the packaged app shows the real version, Android shows it too) and the credits |
| In Reading choose "Online: OpenAI", then "Enter a key" | The page says that the image leaves the device; "API keys" opens, with one field for each service, and says that OpenAI is used for Reading. On Android Back leads to Reading again |
| After agreeing to send something, open the page of that step and click "Withdraw" | The line goes away, and the next time the app asks again before anything is sent |
| Choose Dark, then Light | The whole window switches at once; "System" follows Windows |
| In General set "Language of the text" to "Hebrew", go Back | Home dropdown shows Hebrew |
| Restart the app | Theme and language are kept (`<data>/settings.properties`) |
| With one speech model installed, look at Speech, "Models on this device" | The installed speech model says "Installed" and has "Remove"; the other offers "Download" |
| With both speech models installed | Each says "In use" or has "Use this model"; "Use this model" switches at once and survives a restart; recognizing audio then uses the chosen one (the time shows it) |
| Click "Remove" on a speech model, then "Cancel" | Nothing is deleted. The same with "Remove": the dialog names the model, the space freed and, for the last speech model, that audio cannot be read; afterwards the notice "Removed ..." appears, the model offers "Download" again and its folder under `<data>/models/speech` is gone |
| Remove the model that was chosen | The other one is in use; after downloading the removed one again the more accurate one is used (the choice was forgotten) |

### 6. Window size

| Do | Expect |
|---|---|
| Drag the window narrower than about 600 px | The three steps stack in one column |
| Maximise the window | Content stays centred, at most 720 px wide; nothing stretches across the screen |
| Make it very small | A vertical scrollbar appears on the right (drag it, or use the mouse wheel); nothing is cut off with no way to reach it. On Android there is no scrollbar, only touch scrolling |

### Known gaps (desktop)

- No image preview, only file name and size.
- Sections 3 and 4 above were written for the stub engine (fixed sample text, 0.8 s). With the real engine use the M2 checklist, `docs/manual/m2.md`.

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
| Switch Settings → Theme → Dark | Status bar icons turn light |
| Tap "Choose image…" | The system photo picker opens (on some devices the document picker). Choose a photo and confirm; the card shows its name and size. The name may be the provider's own (for example `35.png`), not the original file name. Cancel (Back key or X) changes nothing and shows no message |
| Tap "Recognize text" | Result screen with the language line and sample text |
| Tap "Copy" | Banner "Copied to the clipboard."; Android shows its clipboard preview |
| Tap "Save as…" | The system "save" screen opens with the suggested name `<image name>.txt`. Save: banner "Saved." and the file contains the text (UTF-8). Cancel with the Back key: no banner |
| Press the system Back key on Result or Settings | Goes back one screen (Home keeps the chosen image). On Home it leaves the app. While recognition is running it cancels the recognition instead |
| Rotate the device on Home and on Result (also while the picker or the save screen is open) | Nothing is lost: same screen, image, language and text. A result chosen in the picker after rotating still arrives |
| Check the top and bottom edges | Content is not hidden under the status bar or the gesture bar |
| Try a small and a large phone, and a tablet if you have one | Layout stays readable; the tablet shows the two-column Home |

### Known gaps (Android)

- Tried on one real phone (Redmi Note 11, Android 13, `v0.4.0`, results in `docs/manual/android-device.md`); the emulator is API 37.
- State is lost when Android kills the app process in the background (only rotation is handled).
- Theme and default language are kept (since M2); the real checks are in `docs/manual/m2.md`.

## When something looks wrong

- Desktop log: `<data folder>\logs\glyphdraft.log`.
- Android log: `& "$sdk\platform-tools\adb.exe" logcat -s AndroidRuntime` right after a crash.
- Send me the step number, what you saw and what you expected, or file a GitHub issue.

## Results

Results of each round are recorded per milestone in `docs/manual/` (`m1.md`, then `m2.md` and so on), in the session the owner reports them. A new milestone gets its own file when it starts, with steps taken from the exact labels in the UI (read from the source) and a table: step, expected, result, date.
