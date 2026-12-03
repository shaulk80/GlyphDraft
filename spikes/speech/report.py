"""Tables from the readings in data/spike-readings/m5.

Run from the repository root:
  python -I spikes/speech/report.py                 errors per language and the "no speech" figures of every model
  python -I spikes/speech/report.py diff <model>    where the synthetic clips were read unlike their texts
"""

import difflib
import io
import sys
import unicodedata
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent.parent
READINGS = ROOT / "data" / "spike-readings" / "m5"
FIXTURES = ROOT / "engine" / "src" / "test" / "resources" / "fixtures" / "speech"
MODELS = ["tiny", "base", "base-fp32enc", "small"]


def table(path):
    rows = path.read_text(encoding="utf-8").splitlines()
    header = rows[0].split("\t")
    return [dict(zip(header, row.split("\t"))) for row in rows[1:]]


def errors():
    readings = {model: table(READINGS / f"{model}.tsv") for model in MODELS}
    keys = sorted({(r["set"], r["language"]) for r in readings[MODELS[0]] if r["language"] != "none"})
    print("mean error %, and clips whose language was detected")
    print("set\tlanguage\t" + "\t".join(MODELS))
    for key in keys:
        cells = []
        for model in MODELS:
            group = [r for r in readings[model] if (r["set"], r["language"]) == key]
            mean = sum(float(r["error"]) for r in group) / len(group)
            detected = sum(r["detected"] == r["language"] for r in group)
            cells.append(f"{mean:.1f} ({detected}/{len(group)})")
        print("\t".join([*key, *cells]))

    for model, rows in readings.items():
        speech = max((r for r in rows if r["language"] != "none"), key=lambda r: float(r["noSpeech"]))
        silent = next(r for r in rows if r["language"] == "none")
        print(f"{model}: silence noSpeech {silent['noSpeech']} wrote '{silent['text']}'; "
              f"highest noSpeech on speech {speech['noSpeech']} ({speech['name']})")


def words(language, text):
    plain = unicodedata.normalize("NFKC", text).lower().replace("ё", "е")
    plain = "".join(c if unicodedata.category(c)[0] in "LNM" else " " for c in plain)
    return [c for c in plain if c != " "] if language in ("zh", "ja") else plain.split()


def diff(model):
    numbers = [line.split("\t") for line in (READINGS.parent.parent.parent / "spikes/speech/numbers.tsv")
               .read_text(encoding="utf-8").splitlines()[1:] if line]
    for row in table(READINGS / f"{model}.tsv"):
        if row["set"] != "synthetic":
            continue
        language, text = row["language"], row["text"]
        for number_language, written, spoken in numbers:
            if number_language == language:
                text = text.replace(written, spoken)
        expected = words(language, (FIXTURES / f"{row['name']}.txt").read_text(encoding="utf-8"))
        actual = words(language, text)
        joiner = "" if language in ("zh", "ja") else " "
        changes = [
            f"{joiner.join(expected[a:b]) or '(nothing)'} -> {joiner.join(actual[c:d]) or '(nothing)'}"
            for kind, a, b, c, d in difflib.SequenceMatcher(None, expected, actual, autojunk=False).get_opcodes()
            if kind != "equal"
        ]
        print(f"{row['name']}\t{row['error']}\t{'; '.join(changes)}")


if __name__ == "__main__":
    sys.stdout = io.TextIOWrapper(sys.stdout.buffer, encoding="utf-8")
    diff(sys.argv[2]) if sys.argv[1:2] == ["diff"] else errors()
