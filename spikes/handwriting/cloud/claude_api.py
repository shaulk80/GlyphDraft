"""Reads a page with the Claude API, as the app does. The key comes from CLAUDE_API_KEY and is never printed.

The variable is deliberately not ANTHROPIC_API_KEY: Claude Code would bill that key instead of the plan. A model is
named with the prefix "api-" ("api-claude-sonnet-5-5"), so that its answers get a folder of their own beside those read
through Claude Code. No fallback model is asked for: the figures are about the named model, and a refusal shows as one.

Standard library only, like the rest of this spike: the Anthropic SDK is not installed on the owner's machine.
"""

import json
import os
import time
import urllib.error
import urllib.request

from claude_code import PRICES, SYSTEM_PROMPT, image_content
from results import Failure, Reading, list_price

URL = "https://api.anthropic.com/v1/messages"
VERSION = "2026-10-21"
PREFIX = "api-"
# Room for the thinking and for both texts of a long page.
MAX_TOKENS = 16000
BUSY = {429, 500, 529}
ATTEMPTS = 4
PAUSE_SECONDS = 20
TIMEOUT_SECONDS = 600


def read(model, level, prompt, image):
    key = os.environ.get("CLAUDE_API_KEY")
    if not key:
        return Failure("CLAUDE_API_KEY is not set.", ends_run=True)

    name = model.removeprefix(PREFIX)
    if name not in PRICES:
        return Failure("No price is listed for " + name, ends_run=True)

    request = _request(name, level, prompt, image, key)
    last = ""
    for attempt in range(1, ATTEMPTS + 1):
        started = time.monotonic()
        pause = PAUSE_SECONDS * attempt
        try:
            with urllib.request.urlopen(request, timeout=TIMEOUT_SECONDS) as response:
                answer = json.load(response)
            return _reading(name, answer, time.monotonic() - started)
        except urllib.error.HTTPError as error:
            last = "HTTP %d %s" % (error.code, _error_message(error.read().decode("utf-8", "replace")))
            if error.code not in BUSY:
                return Failure(last, ends_run=True)

            pause = max(pause, _asked_pause(error.headers.get("retry-after", "")))
        except (urllib.error.URLError, TimeoutError, ConnectionError, json.JSONDecodeError) as error:
            last = "%s: %s" % (type(error).__name__, error)

        print("  attempt %d failed: %s" % (attempt, last), flush=True)
        if attempt < ATTEMPTS:
            time.sleep(pause)

    return Failure(last)


def _request(model, level, prompt, image, key):
    body = {
        "model": model,
        "max_tokens": MAX_TOKENS,
        "system": SYSTEM_PROMPT,
        "output_config": {"effort": level},
        "messages": [{"role": "user", "content": image_content(prompt, image)}],
    }
    headers = {"content-type": "application/json", "x-api-key": key, "anthropic-version": VERSION}
    return urllib.request.Request(URL, data=json.dumps(body).encode("utf-8"), headers=headers)


def _reading(model, answer, seconds):
    """Every answer is a reading, an empty or cut one too: it counts against the model, and `finish` shows why."""
    text = "".join(block.get("text", "") for block in answer.get("content", []) if block.get("type") == "text")
    usage = answer.get("usage", {})
    input_tokens = sum(usage.get(name) or 0 for name in ("input_tokens", "cache_creation_input_tokens", "cache_read_input_tokens"))
    output_tokens = usage.get("output_tokens", 0)
    details = answer.get("stop_details") or {}
    finish = answer.get("stop_reason") or "unknown"
    if details.get("category"):
        finish += " (%s)" % details["category"]

    return Reading(
        text=text,
        seconds=seconds,
        input_tokens=input_tokens,
        output_tokens=output_tokens,
        thinking_tokens=(usage.get("output_tokens_details") or {}).get("thinking_tokens", 0),
        usd=list_price(PRICES, model, input_tokens, output_tokens),
        finish=finish,
        served_model=answer.get("model", model),
    )


def _error_message(body):
    try:
        message = json.loads(body).get("error", {}).get("message", "")
    except (json.JSONDecodeError, AttributeError):
        message = body

    return " ".join(message.split())[:300]


def _asked_pause(value):
    """The seconds of a retry-after header, or 0."""
    return float(value) if value.isdigit() else 0
