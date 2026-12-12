"""Scores what transcribe.py logged, beside what base and small read on this computer.

    python -I spikes/online-speech/score.py <speech test folder>

The folder holds fleurs/picked/fixtures (written by fleurs.py) and m9-long (the 10-minute files), outside the repository.

Error: words, characters for zh and ja, by the rules of SpeechScore.kt (NFKC, lower case, no punctuation, ё as е;
numbers written as digits turned back into words for the fixtures). Skipped and added: the words of the reference that
are missing and the words that are not in it, as shares of the reference. Marks: sentence marks read, as a share of those
of the reference. Base and small come from engine/build/reports/speech/clips.md, written by SpeechBaselineTest with
GLYPHDRAFT_PRIVATE_SPEECH_DIR naming the FLEURS clips; the port of the score is checked against its error column.

Writes the tables to standard output and every text read to data/spike-readings/m9/readings.tsv (git-ignored).
"""

import json
import re
import sys
import unicodedata
from collections import defaultdict
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
READINGS = ROOT / "data/spike-readings/m9"
NUMBERS = ROOT / "engine/src/test/resources/fixtures/speech-numbers.tsv"
CLIPS = ROOT / "engine/build/reports/speech/clips.md"
CHARACTER_LANGUAGES = ("zh", "ja")
SENTENCE_MARKS = ".!?。！？…"
REPOSITORY_CLIPS = ROOT / "engine/src/test/resources/fixtures/speech"


def numbers():
    rows = NUMBERS.read_text(encoding="utf-8").splitlines()[1:]

    return [row.split("\t") for row in rows if row.strip()]


def units(language, text):
    plain = unicodedata.normalize("NFKC", text).lower().replace("ё", "е")
    plain = "".join(c if c.isalpha() or c.isdecimal() else " " for c in plain)
    if language in CHARACTER_LANGUAGES:
        return list(plain.replace(" ", ""))

    return plain.split()


def aligned(reference, read):
    """Edit distance with how many units of the reference are missing and how many are extra in the reading."""
    previous = [(j, 0, j) for j in range(len(read) + 1)]
    for i, expected in enumerate(reference, 1):
        current = [(i, i, 0)]
        for j, got in enumerate(read, 1):
            cost, missing, extra = previous[j - 1]
            best = (cost + (expected != got), missing, extra)
            cost, missing, extra = previous[j]
            best = min(best, (cost + 1, missing + 1, extra))
            cost, missing, extra = current[j - 1]
            current.append(min(best, (cost + 1, missing, extra + 1)))
        previous = current

    return previous[-1]


class Scored:
    def __init__(self, language, expected, read, table):
        for code, written, spoken in table:
            if code == language:
                read = read.replace(written, spoken)
        reference = units(language, expected)
        words = units(language, read)
        self.units = len(reference)
        self.distance, self.missing, self.extra = aligned(reference, words)
        self.marks = sum(read.count(mark) for mark in SENTENCE_MARKS)
        self.expected_marks = sum(expected.count(mark) for mark in SENTENCE_MARKS)
        # A long stretch without a mark is what made the translator lose text (decision 0040).
        self.longest_stretch = max(map(len, re.split("[%s]" % re.escape(SENTENCE_MARKS), read)))

    @property
    def error(self):
        if self.units == 0:
            return 0.0 if self.distance == 0 else 1.0

        return self.distance / self.units


def voice_of(file):
    if "/fixtures/speech/" in file:
        return "synthetic"
    if "/no-speech/" in file:
        return "noise"
    if "fleurs" in file:
        return "FLEURS"

    return "other"


def logged():
    log = READINGS / "calls.jsonl"

    return [json.loads(line) for line in log.read_text(encoding="utf-8").splitlines()]


def online_readings():
    """One reading per model, file, hint and piece length: the texts of its pieces in order."""
    parts = defaultdict(dict)
    for line in logged():
        if line["status"] == 200:
            parts[(line["model"], line["file"], line["hint"], line["piece"])][line["part"]] = line
    for (model, file, hint, piece), answers in parts.items():
        lines = [answers[i] for i in sorted(answers)]
        if len(lines) != lines[0]["parts"]:
            continue
        separator = "" if Path(file).name.split("-")[0] in CHARACTER_LANGUAGES else " "
        yield {
            "model": model,
            "file": file,
            "hint": hint,
            "piece": piece,
            "text": separator.join(line["text"].strip() for line in lines if line["text"].strip()),
            "detected": ",".join(dict.fromkeys(code for line in lines for code in line["detected"].split(",") if code)),
            "seconds": sum(line["seconds"] for line in lines),
            "audio": sum(line["audio"] for line in lines),
            "usd": sum(line["usd"] for line in lines),
        }


def device_readings(clip_folders):
    for row in CLIPS.read_text(encoding="utf-8").splitlines()[2:]:
        cells = [cell.strip() for cell in row.strip("|").split("|")]
        model, name, error, detected, text = cells[0], cells[1], cells[2], cells[3], cells[4]
        for folder in clip_folders:
            file = folder / (name + ".wav")
            if file.exists():
                yield {"model": model, "file": file.as_posix(), "hint": True, "piece": 0, "text": text.replace(" ¶ ", "\n"),
                       "detected": detected, "reported": float(error)}
                break


def device_long_readings(long_folder):
    """Beside calls.jsonl, one folder per device model with the long-<file>.txt that LongSpeechTest wrote."""
    for text in READINGS.glob("device-*/long-*.txt"):
        yield {"model": text.parent.name.removeprefix("device-"), "file": (long_folder / text.name[len("long-"):-len(".txt")]).as_posix(),
               "hint": True, "piece": 0, "text": text.read_text(encoding="utf-8"), "detected": "-"}


def percent(part, whole):
    return "-" if not whole else "%.1f" % (100 * part / whole)


def table(header, rows):
    print("| " + " | ".join(header) + " |")
    print("|" + "---|" * len(header))
    for row in rows:
        print("| " + " | ".join(str(cell) for cell in row) + " |")
    print()


def main():
    tests = Path(sys.argv[1])
    spoken = numbers()
    readings = list(online_readings())
    readings += device_readings((REPOSITORY_CLIPS, tests / "fleurs/picked/fixtures"))
    readings += device_long_readings(tests / "m9-long")
    worst_difference = 0.0
    listing = ["model\tfile\thint\tpiece\tdetected\terror\ttext"]
    for reading in readings:
        file = Path(reading["file"])
        language = file.name.split("-")[0]
        expected = file.with_suffix(".txt")
        reading["voice"] = voice_of(reading["file"])
        reading["language"] = "none" if reading["voice"] == "noise" or file.stem.startswith("silence") else language
        reference = expected.read_text(encoding="utf-8") if reading["language"] != "none" else ""
        reading["score"] = Scored(language, reference, reading["text"], spoken)
        if "reported" in reading and reading["language"] != "none":
            worst_difference = max(worst_difference, abs(reading["score"].error * 100 - reading["reported"]))
        listing.append("\t".join(str(x) for x in (reading["model"], file.name, reading["hint"], reading["piece"], reading["detected"],
                                                  "%.3f" % reading["score"].error, " ".join(reading["text"].split()))))
    (READINGS / "readings.tsv").write_text("\n".join(listing) + "\n", encoding="utf-8")
    print("The score differs from SpeechScore.kt by %.2f points at most.\n" % worst_difference)

    report_clips([r for r in readings if r["language"] != "none" and r["voice"] in ("synthetic", "FLEURS")])
    report_long([r for r in readings if r["language"] != "none" and r["voice"] == "other"])
    report_silence([r for r in readings if r["language"] == "none"])
    report_calls()


def report_clips(readings):
    groups = defaultdict(list)
    for reading in readings:
        groups[(reading["voice"], reading["language"], reading["model"])].append(reading)
    rows = []
    for (voice, language, model), group in sorted(groups.items()):
        given = [r for r in group if r["hint"]]
        detect = [r for r in group if not r["hint"]] or given
        units_given = sum(r["score"].units for r in given)
        rows.append([
            voice, language, model, len(detect),
            mean_error([r for r in group if not r["hint"]]),
            mean_error(given),
            "%.1f" % (100 * max(r["score"].error for r in given)) if given else "-",
            "%d/%d" % (sum(1 for r in detect if r["detected"].split(",")[0].split("-")[0] in (language, "iw" if language == "he" else language)), len(detect)),
            percent(sum(r["score"].missing for r in given), units_given),
            percent(sum(r["score"].extra for r in given), units_given),
            percent(sum(r["score"].marks for r in given or detect), sum(r["score"].expected_marks for r in given or detect)),
        ])
    print("## Short clips: mean error per clip, percent\n")
    table(["voice", "language", "model", "clips", "error, detecting", "error, language given", "worst", "detected", "skipped", "added", "marks"], rows)


def mean_error(group):
    return "-" if not group else "%.1f" % (100 * sum(r["score"].error for r in group) / len(group))


def report_long(readings):
    rows = [[Path(r["file"]).name, r["model"], r["hint"], r["piece"] or "whole", "%.1f" % (100 * r["score"].error),
             percent(r["score"].missing, r["score"].units), percent(r["score"].extra, r["score"].units),
             percent(r["score"].marks, r["score"].expected_marks), r["score"].longest_stretch, "%.0f" % r["seconds"] if "seconds" in r else "-",
             "%.3f" % r["usd"] if "usd" in r else "-"]
            for r in sorted(readings, key=lambda r: (r["file"], r["model"], r["piece"]))]
    print("## Long files\n")
    table(["file", "model", "given", "piece, s", "error", "skipped", "added", "marks", "longest stretch", "seconds", "USD"], rows)


def report_silence(readings):
    rows = [[Path(r["file"]).name, r["model"], r["hint"], " ".join(r["text"].split())[:80] or "(no text)"]
            for r in sorted(readings, key=lambda r: (r["file"], r["model"]))]
    print("## Sound without speech\n")
    table(["file", "model", "given", "read"], rows)


def report_calls():
    groups = defaultdict(list)
    for line in logged():
        groups[line["model"]].append(line)
    rows = []
    for model, lines in sorted(groups.items()):
        good = [x for x in lines if x["status"] == 200]
        minutes = sum(x["audio"] for x in good) / 60
        short = [x["seconds"] for x in good if x["audio"] <= 40]
        rows.append([
            model, len(good),
            sum(1 for x in lines if x["status"] == 429), sum(1 for x in lines if x["status"] not in (200, 429)),
            "%.1f" % minutes, "%.3f" % sum(x["usd"] for x in good), "%.3f" % (sum(x["usd"] for x in good) / minutes * 60) if minutes else "-",
            "%.1f" % (sum(short) / len(short)) if short else "-", "%.1f" % max(x["seconds"] for x in good) if good else "-",
        ])
    print("## Calls (cost at list prices)\n")
    table(["model", "answered", "429", "other failures", "audio, min", "USD", "USD per hour", "mean s, short clips", "longest s"], rows)


if __name__ == "__main__":
    main()
