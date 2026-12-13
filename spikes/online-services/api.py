"""One request to OpenAI or Google Gemini, with a log of every call and a spending limit.

The keys come from OPENAI_API_KEY and GEMINI_API_KEY and are never printed. Every call is appended to
data/spike-readings/m10/calls.jsonl (git-ignored) with its tokens, time and cost at list price; no call is made once
the log holds LIMIT US dollars.
"""

import base64
import json
import os
import threading
import time
import urllib.error
import urllib.request
from dataclasses import asdict, dataclass
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
DATA = ROOT / "data/spike-readings/m10"
LOG = DATA / "calls.jsonl"
LIMIT = float(os.environ.get("SPIKE_LIMIT_USD", "2.90"))

OPENAI_URL = "https://api.openai.com/v1/responses"
GEMINI_URL = "https://generativelanguage.googleapis.com/v1beta/models/%s:generateContent"
# USD per million tokens (input, output), standard paid tier, from the vendors' pricing pages on 2026-12-13.
# gemini-3.8-flash doubles on 2027-01-01.
PRICES = {
    "gpt-6-luna": (0.10, 0.50),
    "gpt-6.1-terra": (1.00, 5.00),
    "gpt-6.2-sol": (2.00, 10.00),
    "gemini-3.5-flash-lite": (0.30, 2.50),
    "gemini-3.8-flash": (0.75, 3.75),
    "gemini-4-hydrogen": (1.50, 7.50),
}
BUSY = {429, 500, 502, 503, 529}
ATTEMPTS = 4
PAUSE_SECONDS = 15
TIMEOUT_SECONDS = 300

_lock = threading.Lock()


@dataclass
class Answer:
    text: str = ""
    stop: str = ""
    error: str = ""
    input_tokens: int = 0
    output_tokens: int = 0  # billed output, reasoning included
    reasoning_tokens: int = 0
    seconds: float = 0.0
    usd: float = 0.0
    served: str = ""
    attempts: int = 0


def spent():
    if not LOG.exists():
        return 0.0

    return sum(json.loads(line)["usd"] for line in LOG.read_text(encoding="utf-8").splitlines())


def mime_of(image):
    """The fixtures are JPEG; the images without text that the spike makes itself are PNG."""
    return "image/png" if image.startswith(b"\x89PNG") else "image/jpeg"


def ask(label, model, effort, system, prompt, image=None, max_tokens=16000, detail="original"):
    """The answer to one request; [label] says in the log what it was for. A failure is an Answer with [error]."""
    if spent() >= LIMIT:
        return Answer(error="The spending limit of %.2f US dollars is reached." % LIMIT)

    openai = model.startswith("gpt-")
    request = (_openai if openai else _gemini)(model, effort, system, prompt, image, max_tokens, detail)
    answer = _send(request, _openai_answer if openai else _gemini_answer)
    input_price, output_price = PRICES[model]
    answer.usd = (answer.input_tokens * input_price + answer.output_tokens * output_price) / 1e6
    _log(label, model, effort, answer)

    return answer


def _send(request, read):
    answer = Answer()
    for attempt in range(1, ATTEMPTS + 1):
        started = time.monotonic()
        try:
            with urllib.request.urlopen(request, timeout=TIMEOUT_SECONDS) as response:
                body = json.load(response)
            answer = read(body)
            answer.seconds = time.monotonic() - started
            answer.attempts = attempt
            return answer
        except urllib.error.HTTPError as error:
            text = error.read().decode("utf-8", "replace")
            answer = Answer(error="HTTP %d %s" % (error.code, " ".join(text.split())[:600]), attempts=attempt)
            if error.code not in BUSY or "PerDay" in text:
                return answer
        except (urllib.error.URLError, TimeoutError, ConnectionError, json.JSONDecodeError) as error:
            answer = Answer(error="%s: %s" % (type(error).__name__, error), attempts=attempt)

        print("  attempt %d failed: %s" % (attempt, answer.error[:200]), flush=True)
        if attempt < ATTEMPTS:
            time.sleep(PAUSE_SECONDS * attempt)

    return answer


def _openai(model, effort, system, prompt, image, max_tokens, detail):
    content = []
    if image is not None:
        url = "data:%s;base64,%s" % (mime_of(image), base64.b64encode(image).decode("ascii"))
        content.append({"type": "input_image", "image_url": url, "detail": detail})
    content.append({"type": "input_text", "text": prompt})
    body = {
        "model": model,
        "instructions": system,
        "input": [{"role": "user", "content": content}],
        "reasoning": {"effort": effort},
        "max_output_tokens": max_tokens,
        # Without it the Responses API keeps the request and the answer for 30 days.
        "store": False,
    }
    headers = {"Content-Type": "application/json", "Authorization": "Bearer " + os.environ.get("OPENAI_API_KEY", "")}

    return urllib.request.Request(OPENAI_URL, data=json.dumps(body).encode("utf-8"), headers=headers)


def _openai_answer(body):
    parts = [part for item in body.get("output", []) if item.get("type") == "message" for part in item.get("content", [])]
    stop = body.get("status", "")
    if stop != "completed":
        stop = "%s %s" % (stop, (body.get("incomplete_details") or {}).get("reason", ""))
    if any(part.get("type") == "refusal" for part in parts):
        stop = "refusal"
    usage = body.get("usage") or {}

    return Answer(
        text="".join(part.get("text", "") for part in parts if part.get("type") == "output_text"),
        stop=stop,
        input_tokens=usage.get("input_tokens", 0),
        output_tokens=usage.get("output_tokens", 0),
        reasoning_tokens=(usage.get("output_tokens_details") or {}).get("reasoning_tokens", 0),
        served=body.get("model", ""),
    )


def _gemini(model, effort, system, prompt, image, max_tokens, detail):
    parts = []
    if image is not None:
        parts.append({"inlineData": {"mimeType": mime_of(image), "data": base64.b64encode(image).decode("ascii")}})
    parts.append({"text": prompt})
    generation = {"maxOutputTokens": max_tokens, "thinkingConfig": {"thinkingLevel": effort}}
    # "original" is OpenAI's word; for Gemini it leaves the default (1120 tokens an image).
    if detail != "original":
        generation["mediaResolution"] = detail
    body = {
        "systemInstruction": {"parts": [{"text": system}]},
        "contents": [{"role": "user", "parts": parts}],
        "generationConfig": generation,
    }
    headers = {"Content-Type": "application/json", "x-goog-api-key": os.environ.get("GEMINI_API_KEY", "")}

    return urllib.request.Request(GEMINI_URL % model, data=json.dumps(body).encode("utf-8"), headers=headers)


def _gemini_answer(body):
    candidate = (body.get("candidates") or [{}])[0]
    parts = (candidate.get("content") or {}).get("parts", [])
    usage = body.get("usageMetadata") or {}
    thinking = usage.get("thoughtsTokenCount", 0)

    return Answer(
        text="".join(part.get("text", "") for part in parts if not part.get("thought")),
        stop=candidate.get("finishReason") or (body.get("promptFeedback") or {}).get("blockReason", "unknown"),
        input_tokens=usage.get("promptTokenCount", 0),
        output_tokens=usage.get("candidatesTokenCount", 0) + thinking,
        reasoning_tokens=thinking,
        served=body.get("modelVersion", ""),
    )


def _log(label, model, effort, answer):
    record = {"label": label, "model": model, "effort": effort, **asdict(answer)}
    with _lock:
        DATA.mkdir(parents=True, exist_ok=True)
        with LOG.open("a", encoding="utf-8", newline="\n") as log:
            log.write(json.dumps(record, ensure_ascii=False) + "\n")
