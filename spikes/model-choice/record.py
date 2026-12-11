"""A local recorder between the app's engine and the Claude API: forwards each request, logs model, tokens, cost and time,
and refuses every further request once the spending limit is reached.

    python spikes/model-choice/record.py <port> [limit in US dollars]

The real-API tests send their calls here when GLYPHDRAFT_ONLINE_RECORDER_PORT names the port. The key passes through in
the request header and is neither logged nor printed. The log is data/spike-readings/m8/calls.jsonl (git-ignored); the
spending of earlier runs counts towards the limit.
"""

import json
import sys
import threading
import time
import urllib.error
import urllib.request
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
LOG = ROOT / "data/spike-readings/m8/calls.jsonl"
UPSTREAM = "https://api.anthropic.com/v1/messages"
# US dollars per million tokens (input, output), for prompts up to 100K tokens; checked 2026-12-11 (claude-api skill).
PRICES = {"claude-haiku-5-5": (0.10, 0.50), "claude-sonnet-5-5": (2.00, 10.00), "claude-opus-5-5": (4.00, 20.00)}
# A model that is not in the list (a fallback) is counted at the highest price here.
HIGHEST_PRICE = (4.00, 20.00)
FORWARDED_REQUEST = ("content-type", "x-api-key", "anthropic-version", "anthropic-beta", "user-agent")
FORWARDED_ANSWER = ("content-type", "retry-after", "x-should-retry")
TIMEOUT_SECONDS = 600


def spent():
    if not LOG.exists():
        return 0.0

    return sum(json.loads(line)["usd"] for line in LOG.read_text(encoding="utf-8").splitlines())


def described(request):
    content = request["messages"][0]["content"]
    if isinstance(content, str):
        kind = "translate " + request["system"].split(".")[0].replace("You translate text from ", "")
    else:
        kind = "read+correct" if "corrected" in content[-1]["text"] else "read"

    return {
        "model": request["model"],
        "kind": kind,
        "maxTokens": request.get("max_tokens"),
        "effort": (request.get("output_config") or {}).get("effort"),
        "fallbacks": request.get("fallbacks"),
    }


def outcome(model, body):
    data = json.loads(body)
    usage = data.get("usage") or {}
    tokens_in = sum(usage.get(name) or 0 for name in ("input_tokens", "cache_creation_input_tokens", "cache_read_input_tokens"))
    tokens_out = usage.get("output_tokens") or 0
    answered = data.get("model") or model
    price_in, price_out = PRICES.get(answered, HIGHEST_PRICE)

    return {
        "answered": answered,
        "stop": data.get("stop_reason"),
        "in": tokens_in,
        "out": tokens_out,
        "thinking": (usage.get("output_tokens_details") or {}).get("thinking_tokens"),
        "usd": (tokens_in * price_in + tokens_out * price_out) / 1e6,
    }


class Recorder(BaseHTTPRequestHandler):
    limit = 0.90
    lock = threading.Lock()

    def do_POST(self):
        body = self.rfile.read(int(self.headers["content-length"]))
        if spent() >= self.limit:
            message = {"error": {"message": "The spending limit of the spike is reached."}}
            self.reply(400, {"content-type": "application/json", "x-should-retry": "false"}, json.dumps(message).encode())
            return

        headers = {name: self.headers[name] for name in FORWARDED_REQUEST if self.headers[name]}
        started = time.monotonic()
        try:
            with urllib.request.urlopen(urllib.request.Request(UPSTREAM, body, headers), timeout=TIMEOUT_SECONDS) as response:
                status, answer_headers, answer = response.status, response.headers, response.read()
        except urllib.error.HTTPError as error:
            status, answer_headers, answer = error.code, error.headers, error.read()
        except (urllib.error.URLError, TimeoutError, ConnectionError) as error:
            self.record(body, 0, time.monotonic() - started, {"usd": 0.0, "stop": type(error).__name__})
            self.reply(502, {"content-type": "text/plain"}, b"The recorder got no answer.")
            return

        seconds = time.monotonic() - started
        known = json.loads(body)["model"]
        self.record(body, status, seconds, outcome(known, answer) if status == 200 else {"usd": 0.0, "stop": answer.decode("utf-8", "replace")[:300]})
        self.reply(status, {name: answer_headers[name] for name in FORWARDED_ANSWER if answer_headers[name]}, answer)

    def record(self, body, status, seconds, result):
        line = {"time": time.strftime("%H:%M:%S"), "status": status, "seconds": round(seconds, 1), **described(json.loads(body)), **result}
        with self.lock:
            with LOG.open("a", encoding="utf-8") as log:
                log.write(json.dumps(line) + "\n")
        print("%s %s %s %d %.1fs $%.4f total $%.4f" % (line["time"], line["model"], line["kind"], status, seconds, line["usd"], spent()), flush=True)

    def reply(self, status, headers, body):
        try:
            self.send_response(status)
            for name, value in headers.items():
                self.send_header(name, value)
            self.send_header("content-length", str(len(body)))
            self.end_headers()
            self.wfile.write(body)
        except ConnectionError as error:
            print("The app stopped waiting: %s" % type(error).__name__, flush=True)

    def log_message(self, format, *args):
        pass


def main():
    port = int(sys.argv[1])
    if len(sys.argv) > 2:
        Recorder.limit = float(sys.argv[2])
    LOG.parent.mkdir(parents=True, exist_ok=True)
    print("Recording on 127.0.0.1:%d; spent so far $%.4f, limit $%.2f" % (port, spent(), Recorder.limit), flush=True)
    ThreadingHTTPServer(("127.0.0.1", port), Recorder).serve_forever()


if __name__ == "__main__":
    main()
