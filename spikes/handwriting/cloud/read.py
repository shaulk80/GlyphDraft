"""Reads the handwriting fixtures with cloud models and saves what they answer. `handwriting-spike score` scores it.

Usage, from the repository root:
  python spikes/handwriting/cloud/read.py <model:level:prompt> [...] [--pages=real|ai|all|name,name] [--out=folder] [--again]

A model name starting with "claude-" is read through Claude Code (claude_code.py), "api-claude-" through the Claude API
(claude_api.py), "gemini-" through the Gemini API (gemini.py). The level is Gemini's thinking level or Claude's effort. The prompt is "written" (the text as written)
or "both" (as written, then with the writer's mistakes corrected). Each run gets a folder `<model>_<level>_<prompt>`;
pages that are already there are not asked again unless --again is given.
"""

import sys
from dataclasses import asdict
from pathlib import Path

import claude_api
import claude_code
import gemini
from results import Failure

FIXTURES = Path("engine/src/test/resources/fixtures/handwriting")
DEFAULT_OUT = "data/spike-readings/m4"
PROVIDERS = {"claude-": claude_code, claude_api.PREFIX + "claude-": claude_api, "gemini-": gemini}
SEPARATOR = "==="
PROMPTS = {
    "written": (
        "Transcribe all the handwritten text in this image exactly as written, keeping the line breaks. "
        "Do not correct spelling or grammar, do not add, drop or reorder words. Reply with the text only."
    ),
    "both": (
        "First transcribe all the handwritten text in this image exactly as written, keeping the line breaks, "
        "mistakes included. Then write a line containing only " + SEPARATOR + " and after it the same text with obvious "
        "spelling, grammar and missing-letter mistakes of the writer corrected. In the second text change nothing else: "
        "keep every sentence, its order, its line and its meaning. Reply with the two texts only."
    ),
}
# A run is given up after this many pages in a row without a reading.
FAILURES_IN_A_ROW = 3


def pages(wanted):
    """The names of the fixture pages that `wanted` selects: real, ai, all, or a list of names, read in that order."""
    rows = [line.split("\t") for line in (FIXTURES / "manifest.tsv").read_text(encoding="utf-8").splitlines()[1:] if line]
    if wanted == "all":
        return [row[0] for row in rows]

    if wanted in ("real", "ai"):
        return [row[0] for row in rows if row[2] == wanted]

    known = {row[0] for row in rows}
    return [name for name in wanted.split(",") if name in known]


def save(folder, name, prompt, reading):
    written, separator, corrected = reading.text.partition("\n" + SEPARATOR) if prompt == "both" else (reading.text, "", "")
    corrected_file = folder / (name + ".corrected.txt")
    # An earlier answer may have had a corrected text where this one has none.
    corrected_file.unlink(missing_ok=True)
    if separator:
        _write(corrected_file, corrected.strip())

    meta = asdict(reading)
    del meta["text"]
    _write(folder / (name + ".meta.tsv"), "".join("%s\t%s\n" % item for item in meta.items()))
    # Written last: its presence marks the page as done.
    _write(folder / (name + ".txt"), written.strip())


def _write(path, text):
    path.write_text(text, encoding="utf-8", newline="\n")


def run(spec, names, out, again):
    """Reads the pages of one run and returns how many have no reading."""
    parts = spec.split(":")
    provider = next((module for prefix, module in PROVIDERS.items() if parts[0].startswith(prefix)), None)
    if len(parts) != 3 or provider is None or parts[2] not in PROMPTS:
        print("Not a run (model:level:prompt): " + spec)
        return len(names)

    model, level, prompt = parts
    folder = out / "_".join(parts)
    folder.mkdir(parents=True, exist_ok=True)
    todo = [name for name in names if again or not (folder / (name + ".txt")).exists()]
    print("== %s: %d page(s) to read, %d already there" % (spec, len(todo), len(names) - len(todo)), flush=True)

    failed = 0
    in_a_row = 0
    for position, name in enumerate(todo):
        result = provider.read(model, level, PROMPTS[prompt], (FIXTURES / (name + ".jpg")).read_bytes())
        if isinstance(result, Failure):
            failed += 1
            in_a_row += 1
            print("%s %s: %s" % (spec, name, result.message), flush=True)
            if result.ends_run or in_a_row >= FAILURES_IN_A_ROW:
                left = len(todo) - position - 1
                print("%s: given up, %d further page(s) not asked." % (spec, left), flush=True)
                return failed + left
            continue

        in_a_row = 0
        save(folder, name, prompt, result)
        print(
            "%s %s: %.1f s, %d in, %d out (%d thinking), $%.4f, %s"
            % (spec, name, result.seconds, result.input_tokens, result.output_tokens, result.thinking_tokens, result.usd, result.finish),
            flush=True,
        )

    return failed


def main(arguments):
    sys.stdout.reconfigure(encoding="utf-8", errors="replace")
    options = dict(argument[2:].partition("=")[::2] for argument in arguments if argument.startswith("--"))
    runs = [argument for argument in arguments if not argument.startswith("--")]
    if not runs or not (FIXTURES / "manifest.tsv").is_file():
        print(__doc__)
        return 1

    names = pages(options.get("pages", "real"))
    if not names:
        print("No fixture page matches --pages.")
        return 1

    out = Path(options.get("out") or DEFAULT_OUT)
    missing = sum(run(spec, names, out, "again" in options) for spec in runs)
    if claude_code.usage():
        print("Claude plan usage after these runs: %s" % claude_code.usage())

    return 1 if missing else 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
