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
  local bounds
  bounds="$(screen_text | grep -o "text=\"$1\"[^>]*bounds=\"\[[0-9]*,[0-9]*\]\[[0-9]*,[0-9]*\]\"" | head -n 1 | grep -o '\[[0-9]*,[0-9]*\]\[[0-9]*,[0-9]*\]' || true)"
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
  local attempt
  for attempt in 1 2 3 4 5 6 7 8 9 10; do
    if screen_text | grep -q "text=\"$1\""; then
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

if adb shell pm list features | grep -q "android.hardware.camera.any"; then
  echo "The emulator has a camera: checking the camera screen"
  check_camera_question
  adb shell pm grant "$APP_ID" android.permission.CAMERA
  tap_when_shown "Take photo" "Home has no Take photo button after the camera question"

  sleep 4
  tap_when_shown "Capture" "The camera screen shows no Capture button"

  sleep 4
  tap_when_shown "Use photo" "No photo came back to be used or retaken"
  expect_text 'photo.jpg ([^"]*' "The used photo is not on Home"

  echo "Camera screen: a photo was taken and is on Home"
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

# Online translation (M7, decisions 0045 and 0046). A real call needs a key, which CI does not have, so this checks the
# screens: Settings offers the choice, choosing it says that the text leaves the device, the key line says no key is
# stored, and the choice survives leaving Settings (Home says it only beside a target language, which the controller
# tests cover). The choice is put back, so a device that ran this keeps translating on the device.
check_online_translation_screens() {
  local online='Online translation: Claude (Anthropic)'
  local on_device='Translate on this device'

  tap_when_shown "Settings" "Home has no Settings button"
  scroll_and_tap "$online" || fail_on_screen "Settings does not offer online translation"
  # The card sits below the options, and on a short screen below the fold.
  scroll_to_text 'Online translation: the text is sent to Claude (Anthropic)\.' || fail_on_screen "Choosing online translation does not say that the text is sent"
  scroll_to_text 'No key is stored\. Online translation needs your own key\.' || fail_on_screen "Online translation without a key does not say that a key is needed"

  press_back
  tap_when_shown "Settings" "Back from Settings did not lead to Home, or the choice was not kept"
  scroll_to_text 'Online translation: the text is sent to Claude (Anthropic)\.' || fail_on_screen "The choice of online translation was not kept"
  scroll_and_tap "$on_device" || fail_on_screen "Settings cannot go back to translating on the device"
  scroll_to_text "Text is translated on this device[^\"]*" || fail_on_screen "Going back does not say that the text stays on the device"
  press_back
  echo "Online translation: Settings says where the text goes"
}

check_online_translation_screens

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

# A text of the user's own (M11, decision 0054): Home leads to an empty text field, what is typed there is the user's own
# text, Home leads back to it, and "Clear" empties it. Nothing is translated, so nothing is sent.
check_own_text() {
  scroll_and_tap 'Type or paste text' || fail_on_screen "Home does not offer to type a text"
  wait_empty_field || fail_on_screen "The empty text field does not show"
  tap_text_field || fail_on_screen "The text field cannot be tapped"
  sleep 1
  adb shell input text 'Good'
  adb shell input text '%sday'
  expect_text 'Good day' "The typed text is not in the text field"
  hide_keyboard
  expect_text 'Your own text\.' "A typed text is not called the user's own"

  press_back
  tap_when_shown 'Back to your text' "Home does not lead back to the typed text"
  expect_text 'Good day' "The typed text was not kept"
  scroll_and_tap 'Clear' || fail_on_screen "The text cannot be cleared"
  wait_empty_field || fail_on_screen "Clear does not empty the text"
  press_back
  expect_text 'Settings' "Back did not lead to Home"
  echo "Own text: typed, kept and cleared"
}

check_own_text

# Swipes the screen down until an element has exactly this text (a regular expression). The screens share one scroll
# position, so on a short screen one opens where another was left, and an element above that is out of reach for
# scroll_to_text, which only goes down.
scroll_up_to_text() {
  local attempt size width height
  size="$(screen_size)"
  width="${size%x*}"
  height="${size#*x}"
  for attempt in 1 2 3 4 5 6 7 8 9 10 11 12; do
    if screen_text | grep -q "text=\"$1\""; then
      return 0
    fi

    adb shell input swipe $((width / 2)) $((height * 35 / 100)) $((width / 2)) $((height * 75 / 100)) 500
    sleep 1
  done

  return 1
}

# Opens Settings from Home at the top of the page.
open_settings() {
  tap_when_shown "Settings" "Home has no Settings button"
  scroll_up_to_text 'Reading' || fail_on_screen "Settings cannot be scrolled to its top"
}

# Opens Settings, scrolls to an element and taps it, and goes back to Home.
tap_in_settings() {
  open_settings
  scroll_and_tap "$1" || fail_on_screen "Settings does not offer: $1"
  press_back
}

# The Claude model of an online step (M8, decision 0049): the models are listed once the step is online, the model id
# under the list follows the tap, and the choice survives leaving Settings. No call is made, so no key is needed. The
# default model and then the on-device choice are put back.
check_model_choice() {
  local online="$1" on_device="$2" title="$3" other="$4" other_id="$5" default="$6"

  tap_in_settings "$online"
  open_settings
  scroll_to_text "$title" || fail_on_screen "Settings has no list of models: $title"
  scroll_and_tap "$other" || fail_on_screen "Settings does not offer the model $other"
  scroll_to_text "Model: $other_id" || fail_on_screen "Choosing $other does not make it the model"
  press_back

  open_settings
  scroll_to_text "Model: $other_id" || fail_on_screen "The choice of $other was not kept"
  press_back

  tap_in_settings "$default"
  tap_in_settings "$on_device"
  echo "$title: $other was chosen and kept"
}

check_model_choice 'Online: Claude (Anthropic)' 'On this device' 'Model that reads' 'Haiku 5.5' 'claude-haiku-5-5' 'Opus 5.5'
check_model_choice 'Online translation: Claude (Anthropic)' 'Translate on this device' 'Model that translates' 'Sonnet 5.5' 'claude-sonnet-5-5' 'Haiku 5.5'

# Reading and translating with OpenAI and Gemini (M10, decision 0052). No image is chosen and no key is stored, so
# nothing is sent: Settings says where the image and the text go, shows the model and the terms, and holds one key field
# for both steps under Reading; the choices survive leaving Settings, and Home says where the image goes. The choices are
# put back. $3 and $4 are sentences that only the reading and only the translating terms of this service have.
check_online_text_service() {
  local service="$1" reading_model="$2" translation_model="$3" reading_term="$4" translation_term="$5"
  local reader="Online: $service"
  local translator="Online translation: $service"
  local image_sent="Online reading: the image leaves this device and is sent to $service\."
  local text_sent="Online translation: the text is sent to $service\."

  tap_in_settings "$reader"
  open_settings
  scroll_to_text "$image_sent" || fail_on_screen "Choosing $service does not say that the image is sent"
  scroll_to_text "$reading_term" || fail_on_screen "Settings does not show what $service does with an image"
  scroll_to_text "Model: $reading_model" || fail_on_screen "Settings does not name the model that $service reads with"
  scroll_to_text 'No key is stored\. Reading online needs your own key\.' || fail_on_screen "$service without a key does not say that reading needs one"
  press_back

  tap_in_settings "$translator"
  open_settings
  scroll_to_text "$image_sent" || fail_on_screen "The choice of $service for reading was not kept"
  scroll_to_text "$text_sent" || fail_on_screen "The choice of $service for translating was not kept"
  scroll_to_text "$translation_term" || fail_on_screen "Settings does not show what $service does with a text"
  scroll_to_text "Model: $translation_model" || fail_on_screen "Settings does not name the model that $service translates with"
  scroll_to_text 'No key is stored\. Enter your own key under Reading above\.' || fail_on_screen "Translation with $service does not say where its key is entered"
  press_back

  scroll_up_to_text '1\. Image' || fail_on_screen "Home does not offer an image"
  scroll_to_text "$image_sent" || fail_on_screen "Home does not say that the image goes to $service"

  tap_in_settings 'Translate on this device'
  tap_in_settings 'On this device'
  echo "Reading and translating with $service: Settings and Home say where the data goes"
}

check_online_text_service 'OpenAI' 'gpt-6\.2-sol' 'gpt-6\.1-terra' \
  'The image is sent to OpenAI and read[^"]*' 'The text is sent to OpenAI and translated[^"]*'
check_online_text_service 'Gemini (Google)' 'gemini-4-hydrogen' 'gemini-4-hydrogen' \
  'The image is sent to Google and read[^"]*' 'The text is sent to Google and translated[^"]*'

# Online speech recognition (M9, decision 0050). No file is chosen and no key is stored, so nothing is sent: Settings
# says where the audio goes and that a key is needed, the choice survives leaving Settings, and Home says it where audio
# is taken. The choice is put back. $2 is a sentence that only the terms of this service have.
check_online_speech() {
  local service="$1" term="$2"
  local online="Online speech recognition: $service"
  local sent="Online speech recognition: the audio is sent to $service\."

  open_settings
  scroll_and_tap "$online" || fail_on_screen "Settings does not offer: $online"
  scroll_to_text "$sent" || fail_on_screen "Choosing $service does not say that the audio is sent"
  scroll_to_text "$term" || fail_on_screen "Settings does not show the terms of $service"
  scroll_to_text 'No key is stored\. Online speech recognition needs your own key\.' || fail_on_screen "$service without a key does not say that a key is needed"
  press_back

  open_settings
  scroll_to_text "$sent" || fail_on_screen "The choice of $service was not kept"
  press_back

  scroll_up_to_text 'Audio' || fail_on_screen "Home does not offer audio"
  tap_text 'Audio'
  scroll_to_text "$sent" || fail_on_screen "Home does not say that the audio goes to $service"

  tap_in_settings 'Write down speech on this device'
  scroll_up_to_text 'Audio' || fail_on_screen "Home does not offer audio after Settings"
  scroll_to_text 'Speech is recognized on this device; the audio never leaves it\.' || fail_on_screen "Going back does not say that the audio stays on the device"
  echo "Online speech with $service: Settings and Home say where the audio goes"
}

check_online_speech 'OpenAI' 'The audio is sent to OpenAI in pieces[^"]*'
check_online_speech 'Gemini (Google)' 'The app cannot tell which kind of key you have\.'

if adb logcat -d | grep -q "FATAL EXCEPTION"; then
  echo "App crashed on the online settings"
  adb logcat -d | grep -A 20 "FATAL EXCEPTION"
  exit 1
fi

echo "Android smoke test passed"
