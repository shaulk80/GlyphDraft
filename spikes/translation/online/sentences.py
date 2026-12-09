"""Experiment A: the 30-sentence reference set (engine/src/test/resources/translation), one request per direction.

    python sentences.py <model> <effort> <pair>...      (a pair is "en-de"; "all" is the directions of the M3 spike)

Prints one table row per pair: chrF against the hand translation, lines in and out, seconds, tokens, US dollars.
The answers are written to data/spike-readings/m7/sentences/<model>-<effort>/<pair>.txt (git-ignored).
"""

import sys
from concurrent.futures import ThreadPoolExecutor
from pathlib import Path

from translate import translate
from chrf import chrf

ROOT = Path(__file__).resolve().parents[3]
SET = ROOT / "engine/src/test/resources/translation"
OUT = ROOT / "data/spike-readings/m7/sentences"
M3_PAIRS = [a + "-" + b for a, b in [("en", x) for x in "de fr es ru zh ja he".split()] + [(x, "en") for x in "de fr es ru zh ja he".split()]]
EXTRA_PAIRS = ["he-ru", "ja-ru", "ru-he", "ru-ja", "de-ru", "zh-fr", "ru-de", "he-de"]


def lines(language):
    return (SET / (language + ".txt")).read_text(encoding="utf-8").strip().split("\n")


def run(model, effort, pair):
    source, target = pair.split("-")
    text = "\n".join(lines(source))
    out, answer, problem = translate(model, effort, source, target, text)
    folder = OUT / ("%s-%s" % (model, effort or "none"))
    folder.mkdir(parents=True, exist_ok=True)
    (folder / (pair + ".txt")).write_text(out + "\n", encoding="utf-8")
    got = out.split("\n") if out else []
    reference = lines(target)
    score = chrf(got, reference) if len(got) == len(reference) else chrf(["".join(got)], ["".join(reference)])
    return pair, score, len(got), answer, problem


def main():
    model, effort, pairs = sys.argv[1], sys.argv[2], sys.argv[3:]
    effort = "" if effort == "none" else effort
    if pairs == ["all"]:
        pairs = M3_PAIRS + EXTRA_PAIRS
    with ThreadPoolExecutor(4) as pool:
        results = list(pool.map(lambda p: run(model, effort, p), pairs))
    total = 0.0
    print("| Pair | chrF | Lines out/30 | Seconds | Tokens in/out | USD | Stop |")
    print("|---|---|---|---|---|---|---|")
    for pair, score, count, a, problem in results:
        total += a.usd
        print("| %s | %.1f | %d | %.1f | %d/%d | %.5f | %s%s |" % (pair, score, count, a.seconds, a.input_tokens, a.output_tokens, a.usd, a.stop, " " + (a.error or problem)))
    print("Total: %.4f USD" % total)


if __name__ == "__main__":
    main()
