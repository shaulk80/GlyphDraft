"""Sends speech clips to a candidate online model and logs what comes back: text, detected language, time, usage, cost.

    python -I spikes/online-speech/transcribe.py <model> [--hint] [--piece <seconds>] <wav>...

Only synthetic clips, generated noise and public speech (FLEURS) may be given to it, never a recording of the owner.
The keys are read from the variables OPENAI_API_KEY and GEMINI_API_KEY and are neither logged nor printed. The log is
data/spike-readings/m9/calls.jsonl (git-ignored). A call that is already in the log with an answer is not made again.
No call is made once the paid calls have cost LIMIT_USD (Gemini is on its unpaid tier: its cost is what the paid tier
would charge and does not count towards the limit).

The language of a clip is the start of its file name (`he-01.wav`); --hint tells it to the model. --piece cuts a file at
the quietest place in the second half of each window of that many seconds and sends the pieces one by one, as the app
would with a long file.
"""

import argparse
import array
import base64
import io
import json
import math
import os
import time
import wave
from pathlib import Path

import requests

ROOT = Path(__file__).resolve().parents[2]
LOG = ROOT / "data/spike-readings/m9/calls.jsonl"
OPENAI = "https://api.openai.com/v1/audio/transcriptions"
GEMINI = "https://generativelanguage.googleapis.com/v1beta/models/%s:generateContent"
LIMIT_USD = 1.80
TIMEOUT_SECONDS = 600
ATTEMPTS = 3
RETRY_SECONDS = 40
# 30 requests a minute is the unpaid limit of gemini-transcribe-1 (rate-limits page, 2026-12-12).
GEMINI_PAUSE_SECONDS = 2.1
FRAME_SECONDS = 0.1
# US dollars, checked 2026-12-12 on both pricing pages: OpenAI per minute, Gemini per million tokens (input, output).
OPENAI_PER_MINUTE = {"gpt-transcribe": 0.0045}
GEMINI_PRICES = {
    "gemini-transcribe-1": (1.25, 7.50),
    "gemini-3.5-flash-lite": (0.30, 2.50),
    "gemini-3.8-flash": (0.75, 3.75),
}
# The least thinking each general model accepts: gemini-3.8-flash refuses "minimal".
THINKING = {"gemini-3.8-flash": "low"}
# A general model has to be asked; the speech models take audio alone.
PROMPT = (
    "Write down exactly what is said in this audio, word for word, in the language spoken, with punctuation. Do not "
    "translate, correct, shorten or comment. If there is no speech, give an empty text. Answer with the ISO 639-1 code of "
    "the language spoken (empty without speech) and the text."
)
ANSWER_SCHEMA = {
    "type": "OBJECT",
    "properties": {"language": {"type": "STRING"}, "text": {"type": "STRING"}},
    "required": ["language", "text"],
}


def is_openai(model):
    return model in OPENAI_PER_MINUTE


def logged():
    if not LOG.exists():
        return []

    return [json.loads(line) for line in LOG.read_text(encoding="utf-8").splitlines()]


def paid():
    return sum(line["usd"] for line in logged() if is_openai(line["model"]))


def read_wav(path):
    with wave.open(str(path), "rb") as audio:
        assert (audio.getframerate(), audio.getnchannels(), audio.getsampwidth()) == (16000, 1, 2), "%s: not 16 kHz mono 16 bit" % path

        return array.array("h", audio.readframes(audio.getnframes()))


def wav_bytes(samples):
    buffer = io.BytesIO()
    with wave.open(buffer, "wb") as audio:
        audio.setnchannels(1)
        audio.setsampwidth(2)
        audio.setframerate(16000)
        audio.writeframes(samples.tobytes())

    return buffer.getvalue()


def pieces(samples, seconds):
    if not seconds:
        return [samples]

    frame = int(FRAME_SECONDS * 16000)
    window = int(seconds * 16000)
    result, start = [], 0
    while len(samples) - start > window:
        first = start + window // 2
        cut = min(range(first, start + window - frame, frame), key=lambda at: math.fsum(x * x for x in samples[at : at + frame]))
        result.append(samples[start : cut + frame // 2])
        start = cut + frame // 2
    result.append(samples[start:])

    return result


def ask_openai(model, audio, language):
    data = [("model", model)]
    if language:
        data.append(("languages[]", language))

    return requests.post(
        OPENAI,
        headers={"Authorization": "Bearer " + os.environ["OPENAI_API_KEY"]},
        data=data,
        files={"file": ("audio.wav", audio, "audio/wav")},
        timeout=TIMEOUT_SECONDS,
    )


def gemini_request(model, audio, language):
    sound = {"inlineData": {"mimeType": "audio/wav", "data": base64.b64encode(audio).decode("ascii")}}
    if "transcribe" in model:
        body = {"contents": [{"parts": [sound]}]}
        if language:
            body["generationConfig"] = {"audioTranscriptionConfig": {"languageCodes": [language]}}

        return body

    prompt = PROMPT if not language else PROMPT + " The language spoken is: %s." % language

    return {
        "contents": [{"parts": [sound, {"text": prompt}]}],
        "generationConfig": {
            "responseMimeType": "application/json",
            "responseSchema": ANSWER_SCHEMA,
            "thinkingConfig": {"thinkingLevel": THINKING.get(model, "minimal")},
        },
    }


def ask_gemini(model, audio, language):
    time.sleep(GEMINI_PAUSE_SECONDS)

    return requests.post(
        GEMINI % model,
        headers={"x-goog-api-key": os.environ["GEMINI_API_KEY"]},
        json=gemini_request(model, audio, language),
        timeout=TIMEOUT_SECONDS,
    )


def openai_answer(model, body):
    languages = body.get("languages") or []
    seconds = (body.get("usage") or {}).get("seconds", 0)

    return {
        "text": body.get("text", ""),
        "detected": ",".join(language["code"] for language in languages),
        "usage": body.get("usage"),
        "usd": seconds / 60 * OPENAI_PER_MINUTE[model],
    }


def gemini_answer(model, body):
    candidate = (body.get("candidates") or [{}])[0]
    parts = (candidate.get("content") or {}).get("parts") or []
    usage = body.get("usageMetadata") or {}
    price_in, price_out = GEMINI_PRICES[model]
    out = usage.get("candidatesTokenCount", 0) + usage.get("thoughtsTokenCount", 0)
    text = "".join(part.get("text", "") for part in parts if not part.get("thought"))
    detected = ",".join(dict.fromkeys(part["audioTranscription"].get("languageCode", "") for part in parts if "audioTranscription" in part))
    if "transcribe" not in model and text:
        try:
            reading = json.loads(text)
            text, detected = reading.get("text", ""), reading.get("language", "")
        except ValueError:
            detected = "unreadable answer"

    return {
        "text": text,
        "detected": detected,
        "stop": candidate.get("finishReason"),
        "usage": {key: usage.get(key) for key in ("promptTokenCount", "candidatesTokenCount", "thoughtsTokenCount")},
        "usd": (usage.get("promptTokenCount", 0) * price_in + out * price_out) / 1e6,
    }


def record(line):
    LOG.parent.mkdir(parents=True, exist_ok=True)
    with LOG.open("a", encoding="utf-8") as log:
        log.write(json.dumps(line, ensure_ascii=False) + "\n")


def call(model, audio, language, about):
    """One request, repeated when the service says to wait or fails; every try is logged."""
    for attempt in range(ATTEMPTS):
        started = time.monotonic()
        try:
            ask = ask_openai if is_openai(model) else ask_gemini
            response = ask(model, audio, language)
        except requests.RequestException as error:
            record({**about, "status": 0, "seconds": round(time.monotonic() - started, 1), "usd": 0.0, "error": type(error).__name__})
            print("  no answer: %s" % type(error).__name__, flush=True)
            continue

        line = {**about, "status": response.status_code, "seconds": round(response.elapsed.total_seconds(), 1), "usd": 0.0}
        if response.status_code == 200:
            answer = openai_answer if is_openai(model) else gemini_answer
            record({**line, **answer(model, response.json())})

            return True

        record({**line, "error": response.text[:2000]})
        print("  HTTP %d: %s" % (response.status_code, " ".join(response.text.split())[:300]), flush=True)
        if response.status_code == 429 and "PerDay" in response.text:
            raise SystemExit("%s: the daily limit of the unpaid tier is reached." % model)
        if response.status_code not in (429, 500, 502, 503, 504) or attempt == ATTEMPTS - 1:
            return False
        time.sleep(RETRY_SECONDS)

    return False


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("model", choices=[*OPENAI_PER_MINUTE, *GEMINI_PRICES])
    parser.add_argument("files", nargs="+", type=Path)
    parser.add_argument("--hint", action="store_true")
    parser.add_argument("--piece", type=int, default=0)
    args = parser.parse_args()

    done = {(x["model"], x["file"], x["hint"], x["piece"], x["part"]) for x in logged() if x["status"] == 200}
    failed = 0
    for file in args.files:
        prefix = file.name.split("-")[0]
        language = prefix if args.hint and len(prefix) == 2 else None
        parts = pieces(read_wav(file), args.piece)
        for index, samples in enumerate(parts):
            key = (args.model, file.resolve().as_posix(), args.hint, args.piece, index)
            if key in done:
                continue
            if is_openai(args.model) and paid() >= LIMIT_USD:
                raise SystemExit("The spending limit of $%.2f is reached." % LIMIT_USD)

            about = {
                "model": args.model,
                "file": key[1],
                "hint": args.hint,
                "piece": args.piece,
                "part": index,
                "parts": len(parts),
                "audio": round(len(samples) / 16000, 1),
            }
            if not call(args.model, wav_bytes(samples), language, about):
                failed += 1
    print("%s: done, %d failed; paid so far $%.4f" % (args.model, failed, paid()), flush=True)


if __name__ == "__main__":
    main()
