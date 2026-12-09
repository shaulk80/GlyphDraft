"""One translation request to the Claude API, as the app would send it. The key comes from CLAUDE_API_KEY, never printed.

Standard library only (no SDK), like the M4 cloud spike. No fallback model is asked for: the figures are about the model named.
"""

import json
import os
import time
import urllib.error
import urllib.request
from dataclasses import dataclass

URL = "https://api.anthropic.com/v1/messages"
VERSION = "2026-10-21"
# US dollars per million tokens (input, output), for prompts up to 100K tokens; checked 2026-12-09 (claude-api skill).
PRICES = {"claude-haiku-5-5": (0.10, 0.50), "claude-sonnet-5-5": (2.00, 10.00), "claude-opus-5-5": (4.00, 20.00)}
BUSY = {429, 500, 502, 503, 504, 529}
ATTEMPTS = 3
TIMEOUT_SECONDS = 900


@dataclass
class Answer:
    text: str
    seconds: float
    input_tokens: int
    output_tokens: int
    usd: float
    stop: str
    error: str = ""


def ask(model, effort, system, user, max_tokens=16000):
    key = os.environ.get("CLAUDE_API_KEY")
    if not key:
        return Answer("", 0, 0, 0, 0, "", "CLAUDE_API_KEY is not set")

    body = {
        "model": model,
        "max_tokens": max_tokens,
        "system": system,
        "messages": [{"role": "user", "content": user}],
    }
    if effort:
        body["output_config"] = {"effort": effort}

    request = urllib.request.Request(
        URL,
        data=json.dumps(body).encode("utf-8"),
        headers={"content-type": "application/json", "x-api-key": key, "anthropic-version": VERSION},
    )
    last = ""
    for attempt in range(1, ATTEMPTS + 1):
        started = time.monotonic()
        try:
            with urllib.request.urlopen(request, timeout=TIMEOUT_SECONDS) as response:
                return _answer(model, json.load(response), time.monotonic() - started)
        except urllib.error.HTTPError as error:
            last = "HTTP %d %s" % (error.code, error.read().decode("utf-8", "replace")[:300])
            if error.code not in BUSY:
                break
        except (urllib.error.URLError, TimeoutError, ConnectionError, json.JSONDecodeError) as error:
            last = "%s: %s" % (type(error).__name__, error)

        time.sleep(15 * attempt)

    return Answer("", 0, 0, 0, 0, "", last)


def _answer(model, data, seconds):
    text = "".join(b.get("text", "") for b in data.get("content", []) if b.get("type") == "text")
    usage = data.get("usage", {})
    tokens_in = sum(usage.get(n) or 0 for n in ("input_tokens", "cache_creation_input_tokens", "cache_read_input_tokens"))
    tokens_out = usage.get("output_tokens", 0)
    price_in, price_out = PRICES[model]
    stop = data.get("stop_reason") or "unknown"
    category = (data.get("stop_details") or {}).get("category")
    if category:
        stop += " (%s)" % category

    return Answer(text, seconds, tokens_in, tokens_out, (tokens_in * price_in + tokens_out * price_out) / 1e6, stop)
