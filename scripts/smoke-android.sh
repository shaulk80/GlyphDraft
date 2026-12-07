#!/usr/bin/env bash
# Smoke test of the Android package on a running emulator or device:
# install the APK from dist/, launch it, check that the process stays alive and does not crash.
# (A release build is not debuggable, so files in its data folder cannot be inspected with run-as.)
set -euo pipefail

APP_ID="${APP_ID:-com.glyphdraft.app}"   # keep in sync with applicationId in androidApp (decided in M0)
APK="$(ls dist/*.apk | head -n 1)"

echo "Installing $APK"
adb install -r "$APK"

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
# camera: the button opens the preview (the permission is granted first, the dialog is not what is tested here), the
# shutter takes a photo, "Use photo" accepts it, and Home shows it. Screens are read with uiautomator.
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

if adb shell pm list features | grep -q "android.hardware.camera.any"; then
  echo "The emulator has a camera: checking the camera screen"
  adb shell pm grant "$APP_ID" android.permission.CAMERA
  if ! tap_text "Take photo"; then
    echo "The device has a camera but Home has no Take photo button"
    screen_text | grep -o 'text="[^"]*"' | head -n 30
    exit 1
  fi

  sleep 4
  if ! tap_text "Capture"; then
    echo "The camera screen shows no Capture button"
    screen_text | grep -o 'text="[^"]*"' | head -n 30
    adb logcat -d -s GlyphDraft:V | tail -n 30
    exit 1
  fi

  sleep 8
  if ! tap_text "Use photo"; then
    echo "No photo came back to be used or retaken"
    screen_text | grep -o 'text="[^"]*"' | head -n 30
    adb logcat -d -s GlyphDraft:V | tail -n 30
    exit 1
  fi

  sleep 2
  if ! screen_text | grep -q 'text="photo.jpg ('; then
    echo "The used photo is not on Home"
    screen_text | grep -o 'text="[^"]*"' | head -n 30
    adb logcat -d -s GlyphDraft:V | tail -n 30
    exit 1
  fi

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

echo "Android smoke test passed"
