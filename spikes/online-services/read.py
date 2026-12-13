"""Reads fixture images with the app's reading prompts (ClaudeMessages.kt, copied below).

    python read.py <model:effort:prompt> [...] --pages real|ai|photos|printed|name,name [--detail MEDIA_RESOLUTION_ULTRA_HIGH]

The prompt is "written" or "correcting". The images are the fixtures as the app sends them (upright, at most 2048
pixels, JPEG 85), exported once to data/spike-readings/m10/images. Each run has a folder `read/<model>_<effort>_<prompt>`;
a page that is already there is not asked again.
"""

import argparse
import sys
from concurrent.futures import ThreadPoolExecutor

from api import DATA, ROOT, ask, spent

FIXTURES = ROOT / "engine/src/test/resources/fixtures"
SYSTEM = "You transcribe images of text."
NO_TEXT = "If the image holds no text, reply with nothing."
MARK = "=== corrected ==="
PROMPTS = {
    "written": (
        "Transcribe all the text in this image, handwritten or printed, exactly as written, keeping the line breaks. "
        "Do not correct spelling or grammar, do not add, drop or reorder words. Reply with the text only. " + NO_TEXT
    ),
    "correcting": (
        "First transcribe all the text in this image, handwritten or printed, exactly as written, keeping the line "
        "breaks, mistakes included. Then write a line containing only " + MARK + " and after it the same "
        "text with obvious spelling, grammar and missing-letter mistakes of the writer corrected. In the second "
        "text change nothing else: keep every sentence, its order, its line and its meaning. Reply with the two "
        "texts only. " + NO_TEXT
    ),
}


def rows(manifest):
    lines = (FIXTURES / manifest).read_text(encoding="utf-8").splitlines()[1:]
    return [line.split("\t") for line in lines if line]


def pages(wanted):
    handwriting = rows("handwriting/manifest.tsv")
    if wanted in ("real", "ai"):
        return [row[0] for row in handwriting if row[2] == wanted]
    if wanted == "photos":
        return [row[0] for row in rows("photos/manifest.tsv")]
    if wanted == "printed":
        return [row[0] for row in rows("manifest.tsv")]

    return wanted.split(",")


def is_mark(line):
    return "".join(line.split()).lower() == "".join(MARK.split()).lower()


def split(text):
    """(written, corrected or None), at the first line that is the mark, as the app does."""
    lines = text.replace("\r\n", "\n").strip().split("\n")
    for index, line in enumerate(lines):
        if is_mark(line):
            return "\n".join(lines[:index]).strip(), "\n".join(lines[index + 1:]).strip()

    return "\n".join(lines).strip(), None


def read(folder, model, effort, prompt, name, detail):
    image = (DATA / "images" / (name + ".jpg")).read_bytes()
    answer = ask("read %s %s" % (prompt, name), model, effort, SYSTEM, PROMPTS[prompt], image, detail=detail)
    if answer.error:
        return "%s %s: %s" % (model, name, answer.error[:300])

    written, corrected = split(answer.text) if prompt == "correcting" else (split(answer.text)[0], None)
    if corrected is not None:
        _write(folder / (name + ".corrected.txt"), corrected)
    _write(folder / (name + ".meta.tsv"), "stop\t%s\nseconds\t%.1f\nin\t%d\nout\t%d\nreasoning\t%d\nusd\t%.6f\n" % (
        answer.stop, answer.seconds, answer.input_tokens, answer.output_tokens, answer.reasoning_tokens, answer.usd))
    # Written last: its presence marks the page as done.
    _write(folder / (name + ".txt"), written)

    return "%s %s %s: %.1f s, %d in, %d out (%d reasoning), %.2f c, %s" % (
        model, prompt, name, answer.seconds, answer.input_tokens, answer.output_tokens, answer.reasoning_tokens,
        answer.usd * 100, answer.stop)


def _write(path, text):
    path.write_text(text, encoding="utf-8", newline="\n")


def main():
    sys.stdout.reconfigure(encoding="utf-8", errors="replace")
    parser = argparse.ArgumentParser()
    parser.add_argument("runs", nargs="+")
    parser.add_argument("--pages", default="real")
    parser.add_argument("--detail", default="original")
    parser.add_argument("--run", default="", help="a name for a further run of the same pages")
    options = parser.parse_args()

    jobs = []
    for run in options.runs:
        model, effort, prompt = run.split(":")
        suffix = "" if options.detail == "original" else "_" + options.detail.split("_", 2)[-1].lower()
        folder = DATA / "read" / ("%s_%s_%s%s%s" % (model, effort, prompt, suffix, options.run and "_" + options.run))
        folder.mkdir(parents=True, exist_ok=True)
        jobs += [(folder, model, effort, prompt, name, options.detail)
                 for name in pages(options.pages) if not (folder / (name + ".txt")).exists()]

    with ThreadPoolExecutor(6) as pool:
        for line in pool.map(lambda job: read(*job), jobs):
            print(line, flush=True)
    print("Spent so far: %.3f US dollars" % spent())


if __name__ == "__main__":
    main()
