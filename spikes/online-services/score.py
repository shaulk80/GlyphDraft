"""The tables of the M10 spike, from what is in data/spike-readings/m10.

    python score.py read [real|ai|photos|printed]    CER per run and language, mistakes, strange words, lines, cost
    python score.py pages [real|ai|photos|printed]   CER per page and run
    python score.py set                              chrF of the translated reference set
    python score.py calls                            calls, tokens, time and cost per model and step

CER is that of HandwritingScore.kt (whitespace ignored, quote and dash shapes folded, decision 0022). The app lays the
lines out again before it shows them, which changes no character CER counts.
"""

import json
import re
import sys
import unicodedata
from collections import Counter

from api import DATA, LOG, ROOT
from read import FIXTURES, pages, rows

sys.path.insert(0, str(ROOT / "spikes/translation/online"))

from chrf import chrf  # noqa: E402

SHAPES = str.maketrans({**{c: "'" for c in "‘’‚‛׳"}, **{c: '"' for c in "“”„‟«»״"}, **{c: "-" for c in "‐‑‒–—―−־"}})
MISTAKES = ROOT / "spikes/handwriting/cloud/mistakes.tsv"
REFERENCES = ROOT / "engine/src/test/resources/translation"
HEBREW = re.compile("[א-ת]")


def normalised(text, either_case):
    plain = re.sub("_+", "_", unicodedata.normalize("NFKC", text).translate(SHAPES))
    return "".join((plain.lower() if either_case else plain).split())


def distance(a, b):
    previous = list(range(len(b) + 1))
    for i, x in enumerate(a, 1):
        current = [i]
        for j, y in enumerate(b, 1):
            current.append(min(previous[j] + 1, current[j - 1] + 1, previous[j - 1] + (x != y)))
        previous = current

    return previous[-1]


def source_of(name):
    """(path of the expected text, language, whether either letter case is right) of a fixture image."""
    handwriting = {row[0]: row for row in rows("handwriting/manifest.tsv")}
    photos = {row[0]: row for row in rows("photos/manifest.tsv")}
    printed = {row[0]: row for row in rows("manifest.tsv")}
    if name in photos:
        return FIXTURES / (photos[name][1] + ".txt"), photos[name][2], photos[name][5] == "either"
    if name in handwriting:
        return FIXTURES / "handwriting" / (name + ".txt"), handwriting[name][1], handwriting[name][5] == "either"

    return FIXTURES / (name + ".txt"), printed[name][1], False


def cer(name, text):
    expected, _, either = source_of(name)
    a = normalised(expected.read_text(encoding="utf-8"), either)

    return 100.0 * distance(a, normalised(text, either)) / len(a)


def words(text):
    return [word for word in (w.strip(".,:;!?()[]-\"'") for w in text.split()) if word]


def strange(name, text):
    """(Hebrew words read that are not on the page, Hebrew words read)."""
    there = Counter(words(source_of(name)[0].read_text(encoding="utf-8")))
    got = Counter(w for w in words(text) if HEBREW.search(w))

    return sum((got - there).values()), sum(got.values())


def lines_off(name, text):
    """True when the reading has another number of non-blank lines than the page."""
    count = lambda value: sum(1 for line in value.split("\n") if line.strip())

    return count(text.strip()) != count(source_of(name)[0].read_text(encoding="utf-8").strip())


def mistakes(folder, names):
    """Of the writer's mistakes on the pages of a run: kept as written; mended; hidden ones changed."""
    kept = mended = changed = visible_total = hidden_total = total = 0
    missed = []
    for row in MISTAKES.read_text(encoding="utf-8").splitlines()[1:]:
        name, written, intended, visible = row.split("\t")
        if name not in names:
            continue
        total += 1
        kept += written in (folder / (name + ".txt")).read_text(encoding="utf-8")
        corrected = folder / (name + ".corrected.txt")
        if not corrected.exists():
            continue
        text = corrected.read_text(encoding="utf-8")
        if visible == "yes":
            visible_total += 1
            fixed = intended in text and written not in text
            mended += fixed
            if not fixed:
                missed.append("%s %s" % (name, written))
        else:
            hidden_total += 1
            changed += written not in text

    return kept, total, mended, visible_total, changed, hidden_total, missed


def meta(folder, name):
    return dict(line.split("\t", 1) for line in (folder / (name + ".meta.tsv")).read_text(encoding="utf-8").splitlines())


def runs_of(group):
    wanted = pages(group)
    for folder in sorted((DATA / "read").iterdir()):
        names = [name for name in wanted if (folder / (name + ".txt")).exists()]
        if names:
            yield folder, names


def read_table(group):
    print("| Run | pages | CER by language | strange he words | kept | mended | hidden changed | lines off | mean s | max s | cents/page | not finished | no corrected text |")
    print("|---" * 13 + "|")
    for folder, names in runs_of(group):
        texts = {name: (folder / (name + ".txt")).read_text(encoding="utf-8") for name in names}
        rates = {}
        for name in names:
            rates.setdefault(source_of(name)[1], []).append(cer(name, texts[name]))
        odd = [strange(name, texts[name]) for name in names if source_of(name)[1] == "he"]
        read_words = sum(total for _, total in odd)
        kept, total, mended, visible, changed, hidden, missed = mistakes(folder, names)
        metas = {name: meta(folder, name) for name in names}
        seconds = [float(m["seconds"]) for m in metas.values()]
        unfinished = [name for name, m in metas.items() if m["stop"] not in ("STOP", "completed")]
        uncorrected = [name for name in names if "_correcting" in folder.name and not (folder / (name + ".corrected.txt")).exists()]
        print("| %s | %d | %s | %s | %d/%d | %d/%d | %d/%d | %d | %.1f | %.1f | %.2f | %s | %s |" % (
            folder.name, len(names),
            ", ".join("%s %.1f" % (language, sum(v) / len(v)) for language, v in sorted(rates.items())),
            "%.0f %%" % (100.0 * sum(n for n, _ in odd) / read_words) if read_words else "-",
            kept, total, mended, visible, changed, hidden, sum(lines_off(name, texts[name]) for name in names),
            sum(seconds) / len(seconds), max(seconds), 100 * sum(float(m["usd"]) for m in metas.values()) / len(names),
            ", ".join(unfinished) or "-", ", ".join(uncorrected) or "-"))
        if missed:
            print("<!-- %s not mended: %s -->" % (folder.name, "; ".join(missed)))


def pages_table(group):
    runs = list(runs_of(group))
    print("| Page | " + " | ".join(folder.name for folder, _ in runs) + " |")
    print("|---" * (len(runs) + 1) + "|")
    for name in pages(group):
        cells = []
        for folder, names in runs:
            cells.append("%.1f" % cer(name, (folder / (name + ".txt")).read_text(encoding="utf-8")) if name in names else "-")
        print("| %s | %s |" % (name, " | ".join(cells)))


def set_table():
    folders = sorted(folder for folder in (DATA / "set").iterdir() if folder.is_dir())
    pairs = list(dict.fromkeys(file.stem for folder in folders for file in folder.glob("??-??.txt")))
    print("| Pair | " + " | ".join(folder.name for folder in folders) + " |")
    print("|---" * (len(folders) + 1) + "|")
    for pair in sorted(pairs):
        reference = (REFERENCES / (pair.split("-")[1] + ".txt")).read_text(encoding="utf-8").strip().split("\n")
        cells = []
        for folder in folders:
            file = folder / (pair + ".txt")
            if not file.exists():
                cells.append("-")
                continue
            got = file.read_text(encoding="utf-8").strip().split("\n")
            cells.append("%.1f" % chrf(got, reference) if len(got) == len(reference) else "%d lines" % len(got))
        print("| %s | %s |" % (pair, " | ".join(cells)))


def calls_table():
    groups = {}
    for line in LOG.read_text(encoding="utf-8").splitlines():
        call = json.loads(line)
        groups.setdefault((call["model"], call["effort"], call["label"].split()[0]), []).append(call)
    print("| Model, effort | Step | Calls | Tokens in/out | of it reasoning | Largest answer | Longest s | USD | Stop | Errors |")
    print("|---" * 10 + "|")
    total = 0.0
    for (model, effort, step), group in sorted(groups.items()):
        total += sum(call["usd"] for call in group)
        print("| %s %s | %s | %d | %d/%d | %d | %d | %.1f | %.4f | %s | %d |" % (
            model, effort, step, len(group), sum(c["input_tokens"] for c in group), sum(c["output_tokens"] for c in group),
            sum(c["reasoning_tokens"] for c in group), max(c["output_tokens"] for c in group), max(c["seconds"] for c in group),
            sum(c["usd"] for c in group), dict(Counter(c["stop"] for c in group if c["stop"])), sum(bool(c["error"]) for c in group)))
    print("Total: %.3f US dollars" % total)


if __name__ == "__main__":
    sys.stdout.reconfigure(encoding="utf-8")
    command = sys.argv[1]
    group = sys.argv[2] if len(sys.argv) > 2 else "real"
    if command == "read":
        read_table(group)
    elif command == "pages":
        pages_table(group)
    else:
        {"set": set_table, "calls": calls_table}[command]()
