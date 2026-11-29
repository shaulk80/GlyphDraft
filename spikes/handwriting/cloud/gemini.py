"""Reads a page with the Gemini API. The key comes from GEMINI_API_KEY and is never printed."""

import base64
import json
import os
import time
import urllib.error
import urllib.request

from results import Failure, Reading, list_price

BASE = "https://generativelanguage.googleapis.com/v1beta/models/"
# USD per million tokens (input, output), paid tier, https://aistudio.google.com/docs/pricing on 2026-11-29.
# The 3.6 and 3.8 Flash prices double on 2027-01-01.
PRICES = {
    "gemini-4-hydrogen": (1.50, 7.50),
    "gemini-3.8-flash": (0.75, 3.75),
    "gemini-3.6-flash": (0.75, 3.75),
    "gemini-3.5-flash-lite": (0.30, 2.50),
}
BUSY = {429, 500, 503}
ATTEMPTS = 4
PAUSE_SECONDS = 20
TIMEOUT_SECONDS = 300


def read(model, level, prompt, image):
    key = os.environ.get("GEMINI_API_KEY")
    if not key:
        return Failure("GEMINI_API_KEY is not set.", ends_run=True)

    if model not in PRICES:
        return Failure("No price is listed for " + model, ends_run=True)

    request = _request(model, level, prompt, image, key)
    last = ""
    for attempt in range(1, ATTEMPTS + 1):
        started = time.monotonic()
        pause = PAUSE_SECONDS * attempt
        try:
            with urllib.request.urlopen(request, timeout=TIMEOUT_SECONDS) as response:
                answer = json.load(response)
            return _reading(model, answer, time.monotonic() - started)
        except urllib.error.HTTPError as error:
            body = error.read().decode("utf-8", "replace")
            last = "HTTP %d %s" % (error.code, _error_message(body))
            if error.code not in BUSY:
                return Failure(last, ends_run=True)

            if _daily_quota_used_up(body):
                return Failure("The daily free quota of %s is used up: %s" % (model, last), ends_run=True)

            pause = max(pause, _asked_pause(body))
        except (urllib.error.URLError, TimeoutError, ConnectionError, json.JSONDecodeError) as error:
            last = "%s: %s" % (type(error).__name__, error)

        print("  attempt %d failed: %s" % (attempt, last), flush=True)
        if attempt < ATTEMPTS:
            time.sleep(pause)

    return Failure(last)


def _request(model, level, prompt, image, key):
    body = {
        "contents": [
            {
                "parts": [
                    {"text": prompt},
                    {"inline_data": {"mime_type": "image/jpeg", "data": base64.b64encode(image).decode("ascii")}},
                ]
            }
        ],
        "generationConfig": {"thinkingConfig": {"thinkingLevel": level}},
    }
    return urllib.request.Request(
        BASE + model + ":generateContent",
        data=json.dumps(body).encode("utf-8"),
        headers={"Content-Type": "application/json", "x-goog-api-key": key},
    )


def _reading(model, answer, seconds):
    candidates = answer.get("candidates") or [{}]
    parts = candidates[0].get("content", {}).get("parts", [])
    text = "".join(part.get("text", "") for part in parts if not part.get("thought"))
    finish = candidates[0].get("finishReason") or answer.get("promptFeedback", {}).get("blockReason", "unknown")
    usage = answer.get("usageMetadata", {})
    thinking = usage.get("thoughtsTokenCount", 0)
    input_tokens = usage.get("promptTokenCount", 0)
    output_tokens = usage.get("candidatesTokenCount", 0) + thinking

    return Reading(
        text=text,
        seconds=seconds,
        input_tokens=input_tokens,
        output_tokens=output_tokens,
        thinking_tokens=thinking,
        usd=list_price(PRICES, model, input_tokens, output_tokens),
        finish=finish,
        served_model=answer.get("modelVersion", model),
    )


def _error(body):
    try:
        return json.loads(body).get("error", {})
    except (json.JSONDecodeError, AttributeError):
        return {"message": body}


def _error_message(body):
    return " ".join(_error(body).get("message", "").split())[:300]


def _details(body):
    return _error(body).get("details", [])


def _daily_quota_used_up(body):
    violations = [violation for detail in _details(body) for violation in detail.get("violations", [])]
    return any("PerDay" in violation.get("quotaId", "") for violation in violations)


def _asked_pause(body):
    """The seconds the server asks to wait (RetryInfo, for example "34s"), or 0."""
    for detail in _details(body):
        delay = detail.get("retryDelay", "")
        if delay.endswith("s") and delay[:-1].replace(".", "", 1).isdigit():
            return float(delay[:-1]) + 1

    return 0
