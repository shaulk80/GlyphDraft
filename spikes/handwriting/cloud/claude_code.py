"""Reads a page with Claude through Claude Code's headless mode, signed in with the owner's plan (decision 0022).

The image goes into the message itself, no tool is offered and Claude Code's system prompt is replaced, so one request
is made per page. Claude Code still adds some text of its own (about 700 input tokens on 2026-11-29), so the figures
indicate what the API would do and do not prove it. The calls draw on the plan's usage limits: reading stops when a
limit window is used beyond the share given here.
"""

import base64
import json
import os
import subprocess
import tempfile

from results import Failure, Reading, list_price

# USD per million tokens (input, output), API list prices cached 2026-11-03; Haiku's holds up to 100K prompt tokens.
PRICES = {
    "claude-haiku-5-5": (0.10, 0.50),
    "claude-sonnet-5-5": (2.00, 10.00),
    "claude-opus-5-5": (4.00, 20.00),
}
# Share of each limit window beyond which no further request is made.
USAGE_CEILINGS = {"five_hour": 0.80, "seven_day": 0.60}
SYSTEM_PROMPT = "You transcribe images of text."
TIMEOUT_SECONDS = 600

_usage = {}


def read(model, level, prompt, image):
    if model not in PRICES:
        return Failure("No price is listed for " + model, ends_run=True)

    reached = [name for name, ceiling in USAGE_CEILINGS.items() if _usage.get(name, 0) >= ceiling]
    if reached:
        return Failure("The plan's usage is at the ceiling of this script: %s, %s" % (", ".join(reached), _usage), ends_run=True)

    # An empty folder outside the repository: nothing there for the session to pick up.
    with tempfile.TemporaryDirectory(prefix="glyphdraft-claude-") as folder:
        try:
            done = subprocess.run(
                _command(model, level),
                input=json.dumps(_message(prompt, image)) + "\n",
                capture_output=True,
                encoding="utf-8",
                env=_environment(),
                cwd=folder,
                timeout=TIMEOUT_SECONDS,
            )
        except subprocess.TimeoutExpired:
            return Failure("No answer in %d seconds." % TIMEOUT_SECONDS)
        except OSError as error:
            return Failure("claude could not be started: %s" % error, ends_run=True)

    return _outcome(model, done)


def usage():
    """The last used share of each limit window that Claude Code reported."""
    return dict(_usage)


def _command(model, level):
    return [
        "claude", "-p", "--safe-mode", "--tools", "", "--strict-mcp-config", "--disable-slash-commands",
        "--no-session-persistence", "--system-prompt", SYSTEM_PROMPT, "--input-format", "stream-json",
        "--output-format", "stream-json", "--verbose", "--model", model, "--effort", level,
    ]


def image_content(prompt, image):
    """The content of a user message that asks about one JPEG page; the API takes the same (claude_api.py)."""
    source = {"type": "base64", "media_type": "image/jpeg", "data": base64.b64encode(image).decode("ascii")}
    return [{"type": "image", "source": source}, {"type": "text", "text": prompt}]


def _message(prompt, image):
    return {"type": "user", "message": {"role": "user", "content": image_content(prompt, image)}}


def _environment():
    """Without the variables of a surrounding Claude Code session or of an API key, which would be billed."""
    return {name: value for name, value in os.environ.items() if not name.upper().startswith(("CLAUDE", "ANTHROPIC"))}


def _outcome(model, done):
    result = None
    for line in done.stdout.splitlines():
        try:
            event = json.loads(line)
        except json.JSONDecodeError:
            print("  claude printed a line that is not JSON: %s" % line[:200], flush=True)
            continue

        if event.get("type") == "rate_limit_event":
            _note_usage(event.get("rate_limit_info", {}))
        elif event.get("type") == "result":
            result = event

    if result is None:
        return Failure("claude ended with code %d and no result: %s" % (done.returncode, done.stderr.strip()[:500]), ends_run=True)

    if result.get("is_error"):
        message = "claude reported an error (status %s): %s" % (result.get("api_error_status"), str(result.get("result"))[:500])
        return Failure(message, ends_run=result.get("api_error_status") in (401, 403, 429))

    return _reading(model, result)


def _note_usage(info):
    for name, window in info.get("unifiedWindows", {}).items():
        _usage[name] = window.get("utilization", 0)


def _reading(model, result):
    usage_figures = result.get("usage", {})
    input_tokens = sum(usage_figures.get(name, 0) for name in ("input_tokens", "cache_creation_input_tokens", "cache_read_input_tokens"))
    output_tokens = usage_figures.get("output_tokens", 0)

    return Reading(
        text=result.get("result", ""),
        seconds=result.get("duration_api_ms", 0) / 1000,
        input_tokens=input_tokens,
        output_tokens=output_tokens,
        thinking_tokens=usage_figures.get("output_tokens_details", {}).get("thinking_tokens", 0),
        usd=list_price(PRICES, model, input_tokens, output_tokens),
        finish="%s, %s turn(s)" % (result.get("stop_reason"), result.get("num_turns")),
        served_model="+".join(sorted(result.get("modelUsage", {}))) or model,
    )
