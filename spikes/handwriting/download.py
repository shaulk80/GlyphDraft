"""Downloads the models listed in models.tsv into data/spike-models/m4 (git-ignored) and checks them.

Run from the repository root: python -I spikes/handwriting/download.py [folder ...]
Without folders every row is downloaded. A file that is already there is only checked. The SHA-256 of every file is
compared with the one in models.tsv; a row with "-" there prints the hash so that it can be pinned.
"""

import hashlib
import sys
import urllib.request
from pathlib import Path

HERE = Path(__file__).resolve().parent
TARGET = HERE.parent.parent / "data" / "spike-models" / "m4"
CHUNK = 1024 * 1024


def rows():
    lines = (HERE / "models.tsv").read_text(encoding="utf-8").splitlines()
    for line in lines[1:]:
        if line.strip():
            yield line.split("\t")


def sha256_of(path):
    digest = hashlib.sha256()
    with path.open("rb") as file:
        while chunk := file.read(CHUNK):
            digest.update(chunk)
    return digest.hexdigest()


def download(url, path):
    path.parent.mkdir(parents=True, exist_ok=True)
    part = path.with_name(path.name + ".part")
    request = urllib.request.Request(url, headers={"User-Agent": "model-spike"})
    with urllib.request.urlopen(request, timeout=120) as response, part.open("wb") as file:
        while chunk := response.read(CHUNK):
            file.write(chunk)
    part.replace(path)


def main(wanted):
    failures = 0
    for folder, repository, revision, remote, expected in rows():
        if wanted and folder not in wanted:
            continue
        path = TARGET / folder / Path(remote).name
        try:
            if not path.exists():
                download(f"https://huggingface.co/{repository}/resolve/{revision}/{remote}", path)
            actual = sha256_of(path)
        except OSError as error:
            print(f"FAILED {folder}/{path.name}: {error}", flush=True)
            failures += 1
            continue
        if expected == "-":
            print(f"UNPINNED {folder}/{path.name} {actual} {path.stat().st_size}", flush=True)
        elif actual != expected:
            print(f"MISMATCH {folder}/{path.name}: {actual}", flush=True)
            failures += 1
        else:
            print(f"ok {folder}/{path.name} {path.stat().st_size}", flush=True)
    return 1 if failures else 0


if __name__ == "__main__":
    sys.exit(main(set(sys.argv[1:])))
