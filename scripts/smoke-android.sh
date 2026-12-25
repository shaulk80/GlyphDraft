#!/usr/bin/env bash
# Smoke test of the Android package on a running emulator or device:
# install the APK from dist/, launch it, check that the process stays alive and does not crash.
# (A release build is not debuggable, so files in its data folder cannot be inspected with run-as.)
set -euo pipefail

APP_ID="${APP_ID:-com.glyphdraft.app}"   # keep in sync with applicationId in androidApp (decided in M0)
APK="$(ls dist/*.apk | head -n 1)"

echo "Installing $APK"
adb install -r "$APK"

# A device that ran this before remembers how the camera question was answered; start as a new install does.
adb shell pm revoke "$APP_ID" android.permission.CAMERA
adb shell pm clear-permission-flags "$APP_ID" android.permission.CAMERA user-set user-fixed

adb logcat -c
adb shell monkey -p "$APP_ID" -c android.intent.category.LAUNCHER 1
sleep 8

if ! adb shell pidof "$APP_ID" > /dev/null; then
  echo "App process is not running"
  # The tail of the full log is emulator noise; show the crash buffer and what concerns the app.
  echo "--- crash buffer"
  adb logcat -d -b crash | tail -n 60
  echo "--- lines about the app"
  adb logcat -d | grep -i "glyphdraft\|AndroidRuntime\|FATAL\|am_crash\|am_proc_died\|Process: $APP_ID\|libc *: Fatal\|DEBUG *:" | tail -n 60
  exit 1
fi

if adb logcat -d | grep -q "FATAL EXCEPTION"; then
  echo "App crashed"
  adb logcat -d | grep -A 20 "FATAL EXCEPTION"
  exit 1
fi

# The app runs a tiny ONNX model at start (engine self-test) and logs the result.
if ! adb logcat -d -s GlyphDraft:I | grep -q "engine self-test: ok"; then
  echo "Engine self-test did not report ok"
  adb logcat -d -s GlyphDraft:V | tail -n 40
  adb logcat -d | grep -i -B2 -A12 "UnsatisfiedLinkError\|onnxruntime" | tail -n 60
  exit 1
fi

# Same for the JavaCPP Tesseract and Leptonica native libraries.
if ! adb logcat -d -s GlyphDraft:I | grep -q "tesseract self-test: ok"; then
  echo "Tesseract self-test did not report ok"
  adb logcat -d -s GlyphDraft:V | tail -n 40
  adb logcat -d | grep -i -B2 -A12 "UnsatisfiedLinkError\|javacpp\|tesseract" | tail -n 60
  exit 1
fi

# The camera screen (M6, decision 0043). The emulator of CI may have no camera: then the button must be hidden. With a
# camera: every answer to the camera question leads to its screen; then, with the permission granted, the button opens
# the preview, the shutter takes a photo, "Use photo" accepts it, and Home shows it. Screens are read with uiautomator.
screen_text() {
  # MSYS_NO_PATHCONV: Git Bash on Windows would turn /sdcard into a Windows path before adb sees it (no effect on Linux).
  MSYS_NO_PATHCONV=1 adb shell uiautomator dump /sdcard/glyphdraft-ui.xml > /dev/null
  MSYS_NO_PATHCONV=1 adb shell cat /sdcard/glyphdraft-ui.xml
}

# Taps the element with exactly this text; false when the screen has none.
tap_text() {
  tap_element "text=\"$1\""
}

# Taps the element that is drawn as a sign and has exactly this name for a screen reader.
tap_named() {
  tap_element "content-desc=\"$1\""
}

# Taps the first element with this attribute (a regular expression).
tap_element() {
  local bounds
  bounds="$(screen_text | grep -o "$1[^>]*bounds=\"\[[0-9]*,[0-9]*\]\[[0-9]*,[0-9]*\]\"" | head -n 1 | grep -o '\[[0-9]*,[0-9]*\]\[[0-9]*,[0-9]*\]' || true)"
  if [ -z "$bounds" ]; then
    return 1
  fi

  local numbers
  numbers="$(echo "$bounds" | tr -c '0-9' ' ')"
  set -- $numbers
  adb shell input tap $(( ($1 + $3) / 2 )) $(( ($2 + $4) / 2 ))
}

# Waits until an element has exactly this text (a regular expression); false when it does not come.
wait_text() {
  wait_element "text=\"$1\""
}

# Waits until an element has this attribute (a regular expression); false when it does not come.
wait_element() {
  local attempt
  for attempt in 1 2 3 4 5 6 7 8 9 10; do
    if screen_text | grep -q "$1"; then
      return 0
    fi

    sleep 1
  done

  return 1
}

# Ends the smoke test with the reason and what the screen shows.
fail_on_screen() {
  echo "$1"
  screen_text | grep -o 'text="[^"]\+"' | head -n 30
  adb logcat -d -s GlyphDraft:V | tail -n 30
  exit 1
}

expect_text() {
  wait_text "$1" || fail_on_screen "$2"
}

# Taps the element as soon as the screen has it.
tap_when_shown() {
  expect_text "$1" "$2"
  sleep 1
  tap_text "$1"
}

press_back() {
  adb shell input keyevent KEYCODE_BACK
}

# Home of the phone has the button of Settings, which is a sign without a word.
expect_home() {
  wait_element 'content-desc="Settings"' || fail_on_screen "$1"
}

open_tab() {
  tap_when_shown "$1" "Home has no tab $1"
}

# A text of the app in one of its languages, by its name in the string file, so that a new wording needs no change here.
app_text() {
  local folder='values'
  if [ "$1" != 'en' ]; then
    folder="values-$1"
  fi

  sed -n "s:.*<string name=\"$2\">\(.*\)</string>.*:\1:p" "ui/src/commonMain/composeResources/$folder/strings.xml"
}

# Opens Settings, General, where everything has the words of the language $1.
open_general_in() {
  tap_named "$(app_text "$1" settings_title)" || fail_on_screen "Home has no Settings button in the language $1"
  tap_when_shown "$(app_text "$1" settings_general)" "Settings have no page General in the language $1"
  expect_text "$(app_text "$1" app_language_title)" "The page General does not open in the language $1"
}

# From the page General to Home, which both have the words of the language $1.
leave_general_in() {
  press_back
  expect_text "$(app_text "$1" settings_api_keys)" "Back from General does not lead to the list of pages in the language $1"
  press_back
  expect_home_in "$1"
}

expect_home_in() {
  wait_element "content-desc=\"$(app_text "$1" settings_title)\"" || fail_on_screen "Home does not show in the language $1"
  expect_text "$(app_text "$1" translation_title)" "The tabs of Home do not show in the language $1"
}

# The checks below look for English words. A device that ran the app before may still have it in another language.
start_in_english() {
  local folder code
  for folder in ui/src/commonMain/composeResources/values-*; do
    code="${folder##*values-}"
    if screen_text | grep -q "content-desc=\"$(app_text "$code" settings_title)\""; then
      echo "The app is in the language $code: putting it back to English"
      open_general_in "$code"
      tap_when_shown "$(app_text en language_name)" "Settings do not offer English"
      expect_text "$(app_text en app_language_title)" "English does not show at once"
      leave_general_in 'en'
    fi
  done
}

# Every answer to the camera question: closed without an answer, refused, refused for good, and opened again after
# that. Android tells a closed question and a refusal for good apart only when a refusal came just before.
check_camera_question() {
  local deny='Don[^"]*t allow'
  local no_access='GlyphDraft has no access to the camera[^"]*'

  tap_when_shown "Take photo" "The device has a camera but Home has no Take photo button"
  expect_text "$deny" "The camera question did not appear"
  press_back
  expect_text "$no_access" "A closed camera question does not lead to the no-access screen"

  tap_when_shown "Allow camera" "The no-access screen cannot ask again"
  tap_when_shown "$deny" "The camera question did not appear again"
  expect_text "GlyphDraft needs the camera[^\"]*" "A first refusal is not followed by the explanation"

  tap_when_shown "Allow camera" "The explanation cannot ask again"
  tap_when_shown "$deny" "The camera question did not appear after the explanation"
  expect_text "The camera is turned off for GlyphDraft[^\"]*" "A second refusal does not send the user to the app settings"

  press_back
  tap_when_shown "Take photo" "Back did not lead to Home"
  expect_text "$no_access" "A camera refused for good, opened again, does not lead to the no-access screen"
  expect_text "Open app settings" "The no-access screen does not offer the app settings"

  press_back
  echo "Camera question: every answer led to its screen"
}

start_in_english

has_photo=false
if adb shell pm list features | grep -q "android.hardware.camera.any"; then
  echo "The emulator has a camera: checking the camera screen"
  check_camera_question
  adb shell pm grant "$APP_ID" android.permission.CAMERA
  tap_when_shown "Take photo" "Home has no Take photo button after the camera question"

  sleep 4
  tap_when_shown "Capture" "The camera screen shows no Capture button"

  sleep 4
  wait_element 'content-desc="Picture of photo\.jpg"' || fail_on_screen "The taken photo does not show to be looked at"
  tap_when_shown "Use photo" "No photo came back to be used or retaken"
  expect_text 'photo.jpg ([^"]*' "The used photo is not on Home"

  # The picture of the photo (decision 0058). A turn shows it whole again, so the zoom tells that the turn was taken.
  expect_text "100 %" "Home does not show the zoom of the photo"
  tap_when_shown "+" "The photo cannot be zoomed"
  expect_text "125 %" "The photo was not zoomed"
  tap_when_shown "Turn" "The photo cannot be turned"
  expect_text "100 %" "The photo was not turned"

  echo "Camera screen: a photo was taken, is on Home, and was zoomed and turned"
  has_photo=true
else
  echo "The emulator has no camera: checking that Home hides the Take photo button"
  if screen_text | grep -q 'text="Take photo"'; then
    echo "Home offers Take photo on a device without a camera"
    exit 1
  fi
fi

if adb logcat -d | grep -q "FATAL EXCEPTION"; then
  echo "App crashed on the camera screen"
  adb logcat -d | grep -A 20 "FATAL EXCEPTION"
  exit 1
fi

# Width and height of the screen in pixels, as "WxH".
screen_size() {
  adb shell wm size | grep -o '[0-9]*x[0-9]*' | tail -n 1 | tr -d '\r'
}

# Swipes the content up by this many percent of the screen height (a fling can carry it a little further, so the steps
# stay well under a screen).
swipe_up() {
  local size width height
  size="$(screen_size)"
  width="${size%x*}"
  height="${size#*x}"
  adb shell input swipe $((width / 2)) $((height * 75 / 100)) $((width / 2)) $((height * (75 - $1) / 100)) 500
}

# Swipes the screen up until an element has exactly this text (a regular expression); false when it never shows.
scroll_to_text() {
  local attempt
  for attempt in 1 2 3 4 5 6; do
    if screen_text | grep -q "text=\"$1\""; then
      return 0
    fi

    swipe_up 40
    sleep 1
  done

  return 1
}

# Scrolls to an element and taps it. An element in the lowest part of the screen is lifted first, because a tap there can
# fall on the navigation bar.
scroll_and_tap() {
  scroll_to_text "$1" || return 1

  local bottom size height
  size="$(screen_size)"
  height="${size#*x}"
  bottom="$(screen_text | grep -o "text=\"$1\"[^>]*bounds=\"\[[0-9]*,[0-9]*\]\[[0-9]*,[0-9]*\]\"" | head -n 1 | grep -o '\]\[[0-9]*,[0-9]*\]' | grep -o '[0-9]*$')"
  if [ -n "$bottom" ] && [ "$bottom" -gt $((height * 85 / 100)) ]; then
    swipe_up 15
    sleep 1
  fi

  tap_text "$1"
}

# Puts the on-screen keyboard away when there is one; without one, Back would leave the screen instead.
hide_keyboard() {
  if adb shell dumpsys input_method | grep -q 'mInputShown=true'; then
    press_back
    sleep 1
  fi
}

# Waits until the empty text field shows, by the hint it gives to a screen reader; false when it does not come.
wait_empty_field() {
  local attempt
  for attempt in 1 2 3 4 5; do
    if screen_text | grep -q 'content-desc="Recognize a file, or type or paste text here\.'; then
      return 0
    fi

    sleep 1
  done

  return 1
}

# Taps the first text field of the screen; false when the screen has none.
tap_text_field() {
  local numbers
  numbers="$(screen_text | grep -o 'class="android.widget.EditText"[^>]*bounds="[^"]*"' | head -n 1 | grep -o 'bounds=.*' | tr -c '0-9' ' ' || true)"
  set -- $numbers
  if [ "$#" -ne 4 ]; then
    return 1
  fi

  adb shell input tap $(( ($1 + $3) / 2 )) $(( ($2 + $4) / 2 ))
}

# Left, top, right and bottom of the first element whose attributes match (a regular expression); empty without one.
element_bounds() {
  screen_text | grep -o "$1[^>]*bounds=\"[^\"]*\"" | head -n 1 | grep -o 'bounds=.*' | tr -c '0-9' ' ' || true
}

field_bounds() {
  element_bounds 'class="android.widget.EditText"'
}

# One number of field_bounds: 1 left, 2 top.
field_edge() {
  field_bounds | awk -v edge="$1" '{ print $edge }'
}

keyboard_shown() {
  adb shell dumpsys input_method | grep -q 'mInputShown=true'
}

# The file above the text (M11, decision 0062): the Text tab has it under its name, the line with the name folds it away
# and unfolds it, it stays while the keyboard is open, and a phone on its side has it left of the text.
check_strip() {
  open_tab 'Text'
  expect_text 'photo\.jpg' "The Text tab does not show the photo above the text"

  local open_top folded_top
  open_top="$(field_edge 2)"
  tap_text 'photo.jpg'
  sleep 1
  folded_top="$(field_edge 2)"
  if [ -z "$open_top" ] || [ -z "$folded_top" ] || [ "$folded_top" -ge "$open_top" ]; then
    fail_on_screen "Folding the photo does not give its room to the text ($open_top, then $folded_top)"
  fi

  tap_text 'photo.jpg'
  sleep 1
  if [ "$(field_edge 2)" != "$open_top" ]; then
    fail_on_screen "The photo does not unfold again"
  fi

  tap_text_field || fail_on_screen "The text field cannot be tapped below the photo"
  sleep 2
  if keyboard_shown; then
    expect_text 'photo\.jpg' "The photo is not there while the keyboard is open"
    tap_when_shown 'Done' "There is no way out of typing while the keyboard is open"
    sleep 2
    if keyboard_shown; then
      fail_on_screen "Done does not put the keyboard away"
    fi

    echo "Strip: stays with the keyboard open, which Done puts away"
  else
    echo "Strip: the device shows no keyboard, so that was not checked"
  fi

  check_strip_sideways
  open_tab 'Source'
  echo "Strip: folded and unfolded"
}

check_strip_sideways() {
  local auto_rotate
  auto_rotate="$(adb shell settings get system accelerometer_rotation | tr -d '\r')"
  adb shell settings put system accelerometer_rotation 0
  adb shell settings put system user_rotation 1
  sleep 3

  expect_text 'photo\.jpg' "A phone on its side does not show the photo with the text"
  local line field
  line="$(element_bounds 'text="photo\.jpg"' | awk '{ print $3 }')"
  field="$(field_edge 1)"
  if [ -z "$line" ] || [ -z "$field" ] || [ "$line" -gt "$field" ]; then
    fail_on_screen "On a phone on its side the photo is not left of the text ($line, $field)"
  fi

  adb shell settings put system user_rotation 0
  adb shell settings put system accelerometer_rotation "$auto_rotate"
  sleep 3
  expect_text 'photo\.jpg' "The photo is gone after the phone was turned back"
  echo "Strip: left of the text on a phone on its side"
}

# A text of the user's own (M11, decisions 0054 and 0061): the Text tab has an empty text field, what is typed there is the
# user's own text, stays while another tab shows, and "Clear" empties it. Nothing is translated, so nothing is sent.
check_own_text() {
  open_tab 'Text'
  wait_empty_field || fail_on_screen "The empty text field does not show"
  tap_text_field || fail_on_screen "The text field cannot be tapped"
  sleep 1
  adb shell input text 'Good'
  adb shell input text '%sday'
  expect_text 'Good day' "The typed text is not in the text field"
  hide_keyboard
  expect_text 'Your own text\.' "A typed text is not called the user's own"

  press_back
  expect_text 'Image' "Back from the Text tab does not lead to the source"
  open_tab 'Text'
  expect_text 'Good day' "The typed text was not kept"
  check_kept_text
  tap_when_shown 'Clear' "The text cannot be cleared"
  wait_empty_field || fail_on_screen "Clear does not empty the text"
  open_tab 'Source'
  echo "Own text: typed, kept and cleared"
}

# Android may close an app in the background to get its memory. The text is there when the user comes back (decision 0061).
check_kept_text() {
  local before after
  before="$(adb shell pidof "$APP_ID" | tr -d '\r')"
  adb shell input keyevent KEYCODE_HOME
  sleep 3
  adb shell am kill "$APP_ID"
  sleep 2
  if adb shell pidof "$APP_ID" > /dev/null; then
    fail_on_screen "The app is still running after the system was told to close it"
  fi

  adb shell monkey -p "$APP_ID" -c android.intent.category.LAUNCHER 1
  # The notice goes by itself, so it is looked for first.
  if [ "$has_photo" = true ]; then
    expect_text '[^"]*Choose photo\.jpg again[^"]*' "No notice asks for the file after the system closed the app"
  fi

  expect_text 'Good day' "The text is lost after the system closed the app in the background"
  after="$(adb shell pidof "$APP_ID" | tr -d '\r')"
  if [ "$before" = "$after" ]; then
    fail_on_screen "The app was not started again, so nothing was checked"
  fi

  echo "Own text: there again after the system closed the app"
}

if [ "$has_photo" = true ]; then
  check_strip
else
  echo "No photo, so no file for the strip above the text"
fi

check_own_text

# Opens a page of Settings from Home (M11, decision 0055: a list of pages, each on a screen of its own).
open_settings_page() {
  expect_home "Home has no Settings button"
  sleep 1
  tap_named 'Settings'
  expect_text 'Version [^"]*, credits' "Settings do not show the list of their pages"
  tap_when_shown "$1" "Settings have no page: $1"
  expect_text "$2" "The page $1 does not open"
}

# Opens the page of a step.
open_step() {
  open_settings_page "$1" 'Where it is done'
}

# From a page back to Home: the list of pages is in between.
leave_settings() {
  press_back
  expect_text 'Version [^"]*, credits' "Back from a page does not lead to the list of pages"
  press_back
  expect_home "Back from the list of pages does not lead to Home"
}

# Opens the page of a step, scrolls to an element and taps it, and goes back to Home.
tap_in_step() {
  open_step "$1"
  scroll_and_tap "$2" || fail_on_screen "The page $1 does not offer: $2"
  leave_settings
}

# The pages that set no online service: the keys name each service, About names the license.
check_settings_pages() {
  open_settings_page 'API keys' 'Claude (Anthropic)'
  scroll_to_text 'OpenAI' || fail_on_screen "The API keys do not list OpenAI"
  scroll_to_text 'Gemini (Google)' || fail_on_screen "The API keys do not list Gemini"
  leave_settings
  open_settings_page 'About' 'Licensed under Apache-2.0[^"]*'
  leave_settings
  echo "Settings: the list leads to the pages and Back leads home"
}

check_settings_pages

# The tab Source comes first where the language is read from: on the right in Hebrew ($2 is rtl), else on the left.
check_direction() {
  local source translation direction='ltr'
  source="$(element_bounds "text=\"$(app_text "$1" source_title)\"" | awk '{ print $1 }')"
  translation="$(element_bounds "text=\"$(app_text "$1" translation_title)\"" | awk '{ print $1 }')"
  if [ -z "$source" ] || [ -z "$translation" ]; then
    fail_on_screen "Home does not show its tabs in the language $1"
  fi

  if [ "$source" -gt "$translation" ]; then
    direction='rtl'
  fi

  if [ "$direction" != "$2" ]; then
    fail_on_screen "In the language $1 the tabs go $direction, not $2"
  fi
}

# The app's own language (M12, decisions 0064 and 0068): chosen from the language $1 by its own name, it shows at once,
# gives the direction, and is there again after the app was started anew.
check_app_language() {
  local from="$1" to="$2" direction="$3"

  open_general_in "$from"
  tap_when_shown "$(app_text "$to" language_name)" "Settings do not offer the language $to"
  expect_text "$(app_text "$to" app_language_title)" "The language $to does not show at once"
  leave_general_in "$to"
  check_direction "$to" "$direction"

  adb shell am force-stop "$APP_ID"
  adb shell monkey -p "$APP_ID" -c android.intent.category.LAUNCHER 1
  expect_home_in "$to"
  check_direction "$to" "$direction"
  echo "App language $to: shown at once, $direction, and kept"
}

check_app_languages() {
  check_app_language 'en' 'ru' 'ltr'
  check_app_language 'ru' 'he' 'rtl'
  check_app_language 'he' 'en' 'ltr'
}

check_app_languages

# One online service of one step (M7 to M10, decisions 0045, 0050 and 0052). No file is chosen and no key is stored, so
# nothing is sent: the page says where the data goes, that a key is missing and leads to the page of the keys, shows what
# the service does with the data, and that nothing was agreed to; the choice survives leaving the page. The choice is
# left as it is made. $4 is a sentence that only the terms of this service have, $5 the model it names (none for speech).
# The terms are folded, but not those of Gemini, which have conditions.
check_service() {
  local step="$1" service="$2" sent="$3" term="$4" model="$5"
  local leaves="Leaves this device: $sent is sent to $service\."

  open_step "$step"
  scroll_and_tap "Online: $service" || fail_on_screen "The page $step does not offer $service"
  scroll_to_text "$leaves" || fail_on_screen "Choosing $service does not say that $sent is sent"
  scroll_to_text "No key for $service is stored\." || fail_on_screen "$step with $service does not say that the key is missing"
  scroll_and_tap 'Enter a key' || fail_on_screen "$step with $service does not lead to the API keys"
  expect_text 'One key for each service[^"]*' "The page of the API keys does not open"
  scroll_to_text "No key is stored\. Used for: [^\"]*$step[^\"]*\." || fail_on_screen "The API keys do not say that $step uses $service"

  press_back
  expect_text 'Where it is done' "Back from the API keys does not lead to $step"
  scroll_to_text "$leaves" || fail_on_screen "The choice of $service was not kept"
  scroll_to_text "You are asked before anything is sent to $service for the first time\." || fail_on_screen "$step does not say that nothing was agreed to"
  if [ "$service" != 'Gemini (Google)' ]; then
    scroll_and_tap "What $service does with $sent" || fail_on_screen "$step does not offer the terms of $service"
  fi
  scroll_to_text "$term" || fail_on_screen "$step does not show what $service does with $sent"
  if [ -n "$model" ]; then
    scroll_to_text "Model: $model" || fail_on_screen "$step does not name the model of $service"
  fi
  leave_settings
  echo "$step with $service: Settings say where the data goes"
}

# Puts a step back on the device, so a device that ran this keeps working there.
back_on_device() {
  tap_in_step "$1" 'On this device'
}

# The Claude model of an online step (M8, decision 0049): the choice survives leaving Settings. The default model and
# then the on-device choice are put back. The step is online with Claude already.
check_model_choice() {
  local step="$1" sent="$2" title="$3" other="$4" other_id="$5" default="$6"

  open_step "$step"
  scroll_to_text "$title" || fail_on_screen "The page $step has no list of models: $title"
  scroll_and_tap "$other" || fail_on_screen "The page $step does not offer the model $other"
  leave_settings

  open_step "$step"
  scroll_and_tap "What Claude (Anthropic) does with $sent" || fail_on_screen "$step does not offer the terms of Claude"
  scroll_to_text "Model: $other_id" || fail_on_screen "The choice of $other was not kept"
  leave_settings

  tap_in_step "$step" "$default"
  back_on_device "$step"
  echo "$title: $other was chosen and kept"
}

check_service 'Translation' 'Claude (Anthropic)' 'the text' 'The text is sent to Anthropic and translated[^"]*' 'claude-haiku-5-5'
check_model_choice 'Translation' 'the text' 'Model that translates' 'Sonnet 5.5' 'claude-sonnet-5-5' 'Haiku 5.5'
check_service 'Reading' 'Claude (Anthropic)' 'the image' 'The image is sent to Anthropic and read[^"]*' 'claude-opus-5-5'
check_model_choice 'Reading' 'the image' 'Model that reads' 'Haiku 5.5' 'claude-haiku-5-5' 'Opus 5.5'

# Reading and translating with OpenAI and Gemini: both at once, and Home says where the image goes.
check_online_text_service() {
  local service="$1" reading_model="$2" translation_model="$3" reading_term="$4" translation_term="$5"

  check_service 'Reading' "$service" 'the image' "$reading_term" "$reading_model"
  check_service 'Translation' "$service" 'the text' "$translation_term" "$translation_model"

  tap_when_shown 'Image' "Home does not offer an image"
  expect_text "Sends the image to $service[^\"]*" "Home does not say that the image goes to $service"
  check_options "$service"

  back_on_device 'Translation'
  back_on_device 'Reading'
}

# The language line unfolds the options in place, which say the same and offer the other choices, and Back folds them.
check_options() {
  tap_text "Sends the image to $1[^\"]*"
  expect_text 'Read with' "The language line does not unfold the options"
  scroll_to_text "Leaves this device: the image to $1[^\"]*" || fail_on_screen "The options do not say that the image goes to $1"
  press_back
  sleep 1
  if screen_text | grep -q 'text="Read with"'; then
    fail_on_screen "Back does not fold the options"
  fi
}

check_online_text_service 'OpenAI' 'gpt-6\.2-sol' 'gpt-6\.1-terra' \
  'The image is sent to OpenAI and read[^"]*' 'The text is sent to OpenAI and translated[^"]*'
check_online_text_service 'Gemini (Google)' 'gemini-4-hydrogen' 'gemini-4-hydrogen' \
  'The image is sent to Google and read[^"]*' 'The text is sent to Google and translated[^"]*'

# Online speech recognition: Home says where the audio goes, and after going back that it stays.
check_online_speech() {
  local service="$1" term="$2"

  check_service 'Speech' "$service" 'the audio' "$term" ''
  tap_when_shown 'Audio' "Home does not offer audio"
  expect_text "Sends the audio to $service" "Home does not say that the audio goes to $service"

  back_on_device 'Speech'
  expect_text 'On this device' "Going back does not say that the audio stays on the device"
}

check_online_speech 'OpenAI' 'The audio is sent to OpenAI in pieces[^"]*'
check_online_speech 'Gemini (Google)' 'The app cannot tell which kind of key you have\.'

if adb logcat -d | grep -q "FATAL EXCEPTION"; then
  echo "App crashed on the settings"
  adb logcat -d | grep -A 20 "FATAL EXCEPTION"
  exit 1
fi

echo "Android smoke test passed"
