"""Downloads the Silero voice detector (MIT) into data/spike-models/m14 (git-ignored) and checks it.

Run from the repository root: python -I spikes/live-speech/download.py
"""

import hashlib
import sys
import urllib.request
from pathlib import Path

COMMIT = "446da2ad95fc90d67a3b12e12ea3f5410b9b3ec4"
NAME = "silero_vad.onnx"
# The id git gives the file at that commit (GitHub's contents API).
GIT_BLOB = "f3aa68d990e039c19832edc9c04f79e473bf71b3"
URL = f"https://raw.githubusercontent.com/snakers4/silero-vad/{COMMIT}/src/silero_vad/data/{NAME}"
TARGET = Path(__file__).resolve().parents[2] / "data" / "spike-models" / "m14" / NAME


def main() -> int:
    with urllib.request.urlopen(URL, timeout=60) as answer:
        data = answer.read()

    blob = hashlib.sha1(b"blob %d\0" % len(data) + data).hexdigest()
    if blob != GIT_BLOB:
        print(f"{NAME}: wrong content, git id {blob}", file=sys.stderr)
        return 1

    TARGET.parent.mkdir(parents=True, exist_ok=True)
    TARGET.write_bytes(data)
    print(f"{TARGET}: {len(data)} bytes, sha256 {hashlib.sha256(data).hexdigest()}")
    return 0


if __name__ == "__main__":
    sys.exit(main())
