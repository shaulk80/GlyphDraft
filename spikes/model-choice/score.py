"""The tables of the M8 model comparison, from what is in data/spike-readings/m8.

    python spikes/model-choice/score.py read     (the copies of the RealAnthropicReadTest results, read/<name>.xml)
    python spikes/model-choice/score.py set      (the translated reference set, set/<model id>/<pair>.txt)
    python spikes/model-choice/score.py calls    (the log of record.py)
"""

import json
import re
import sys
import xml.etree.ElementTree as ElementTree
from collections import Counter
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
sys.path.insert(0, str(ROOT / "spikes/translation/online"))

from chrf import chrf  # noqa: E402

DATA = ROOT / "data/spike-readings/m8"
PAGES = ROOT / "engine/src/test/resources/fixtures/handwriting"
REFERENCES = ROOT / "engine/src/test/resources/translation"
MISTAKES = ROOT / "spikes/handwriting/cloud/mistakes.tsv"
HEADER = re.compile(r"^RealAnthropicReadTest: (\S+) (?:with \S+, CER ([\d.,]+) %, language (\S+)|(corrected))$")
HEBREW = re.compile("[א-ת]")


def pages_of(file):
    """name -> {"cer", "language", "written", "corrected"} from the printed output of one run."""
    output = ElementTree.parse(file).getroot().findtext("system-out") or ""
    pages, lines = {}, None
    for line in output.splitlines():
        header = HEADER.match(line)
        if not header:
            if lines is not None:
                lines.append(line)
            continue

        name, rate, language, corrected = header.groups()
        page = pages.setdefault(name, {"written": [], "corrected": []})
        lines = page["corrected" if corrected else "written"]
        if rate:
            page["cer"], page["language"] = float(rate.replace(",", ".")), language

    return {name: {**page, "written": "\n".join(page["written"]), "corrected": "\n".join(page["corrected"])} for name, page in pages.items()}


def hebrew_words(text):
    words = (word.strip(".,:;!?()[]-\"'") for word in text.split())
    return [word for word in words if HEBREW.search(word)]


def strange_share(pages):
    """The share of the Hebrew words read that are not on the page."""
    read, strange = 0, 0
    for name, page in pages.items():
        if not name.startswith("he"):
            continue
        words = Counter(hebrew_words(page["written"]))
        words_there = Counter(hebrew_words((PAGES / (name + ".txt")).read_text(encoding="utf-8")))
        read += sum(words.values())
        strange += sum((words - words_there).values())

    return 100.0 * strange / read if read else 0.0


def mistakes(pages):
    """Of the writer's mistakes: kept in the text as written; mended and, for those that cannot be seen, changed."""
    kept, mended, changed, missed = 0, 0, 0, []
    for row in MISTAKES.read_text(encoding="utf-8").splitlines()[1:]:
        name, written, intended, visible = row.split("\t")
        if name not in pages:
            continue
        page = pages[name]
        kept += written in page["written"]
        if page["corrected"]:
            fixed = intended in page["corrected"] and written not in page["corrected"]
            if visible == "yes":
                mended += fixed
                if not fixed:
                    missed.append("%s %s" % (name, written))
            else:
                changed += written not in page["corrected"]

    return kept, mended, changed, missed


def read_table():
    for file in sorted((DATA / "read").glob("*.xml")):
        pages = pages_of(file)
        rates = {}
        for name, page in pages.items():
            rates.setdefault(name.split("-")[0], []).append(page["cer"])
        kept, mended, changed, missed = mistakes(pages)
        means = ", ".join("%s %.1f (%d)" % (language, sum(values) / len(values), len(values)) for language, values in sorted(rates.items()))
        print("%s: %d pages; CER %s; strange Hebrew words %.1f %%" % (file.stem, len(pages), means, strange_share(pages)))
        print("    kept as written %d of 9; mended %d of 6 visible; hidden changed %d of 3; not mended: %s" % (kept, mended, changed, missed))
        print("    wrong language: %s" % [name for name, page in pages.items() if page["language"] != name.split("-")[0]])
        print("    per page: %s" % " ".join("%s=%.1f" % (name, page["cer"]) for name, page in sorted(pages.items())))


def lines_of(file):
    return file.read_text(encoding="utf-8").strip().split("\n")


def set_table():
    folders = sorted(folder for folder in (DATA / "set").iterdir() if folder.is_dir())
    pairs = sorted({file.stem for folder in folders for file in folder.glob("*-*.txt") if not file.stem.startswith("long")})
    print("| Pair | " + " | ".join(folder.name for folder in folders) + " |")
    print("|---" * (len(folders) + 1) + "|")
    for pair in pairs:
        reference = lines_of(REFERENCES / (pair.split("-")[1] + ".txt"))
        cells = []
        for folder in folders:
            file = folder / (pair + ".txt")
            if not file.exists():
                cells.append("-")
                continue
            got = lines_of(file)
            cells.append("%.1f" % chrf(got, reference) if len(got) == len(reference) else "%d lines" % len(got))
        print("| %s | %s |" % (pair, " | ".join(cells)))


def calls_table():
    calls = [json.loads(line) for line in (DATA / "calls.jsonl").read_text(encoding="utf-8").splitlines()]
    groups = {}
    for call in calls:
        kind = call["kind"] if call["kind"].startswith("read") else "translate"
        groups.setdefault((call["model"], kind), []).append(call)
    print("| Model | Step | Calls | Tokens in/out | Largest answer | Longest s | USD | Stop | Answered by |")
    print("|---" * 9 + "|")
    for (model, kind), group in sorted(groups.items()):
        stops = Counter(call["stop"] for call in group)
        answered = Counter(call.get("answered", "-") for call in group)
        print("| %s | %s | %d | %d/%d | %d | %.1f | %.4f | %s | %s |" % (
            model, kind, len(group), sum(call.get("in", 0) for call in group), sum(call.get("out", 0) for call in group),
            max(call.get("out", 0) for call in group), max(call["seconds"] for call in group), sum(call["usd"] for call in group),
            dict(stops), dict(answered)))
    print("Total: %d calls, %.4f USD" % (len(calls), sum(call["usd"] for call in calls)))


if __name__ == "__main__":
    sys.stdout.reconfigure(encoding="utf-8")
    {"read": read_table, "set": set_table, "calls": calls_table}[sys.argv[1]]()
