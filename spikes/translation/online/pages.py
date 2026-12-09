"""Experiment B: whole pages (the fixture texts, with their line breaks) translated by two models and judged blind by a third.

    python pages.py <model A> <effort A> <model B> <effort B> <judge model> <judge effort>

The judge sees the source and the two translations in random order. It is a model, not a native reader: its scores are a
second opinion beside the chrF of experiment A and the reading in the spike document. Outputs go to data/spike-readings/m7/pages.
"""

import json
import random
import sys
from concurrent.futures import ThreadPoolExecutor
from pathlib import Path

import claude
import prompt
from translate import translate

ROOT = Path(__file__).resolve().parents[3]
FIX = ROOT / "engine/src/test/resources/fixtures"
OUT = ROOT / "data/spike-readings/m7/pages"
# (fixture, source, target): printed pages, handwriting read by the app's reader, and the case that took 45 s on the phone.
CASES = [
    ("en-clean", "en", "ru"), ("en-clean", "en", "ja"), ("handwriting/en-01", "en", "he"),
    ("ru-clean", "ru", "en"), ("handwriting/ru-05", "ru", "en"), ("ru-noise", "ru", "de"),
    ("he-clean", "he", "ru"), ("handwriting/he-school", "he", "ru"), ("handwriting/he-school", "he", "en"),
    ("de-clean", "de", "en"), ("handwriting/de-03", "de", "ru"), ("ja-clean", "ja", "en"), ("zh-clean", "zh", "en"),
    ("mixed-clean", "ru", "en"),
]
JUDGE_SYSTEM = (
    "You are a strict professional translator reviewing two translations of the same text. The source text was read from a "
    "page by a program, so it may hold small reading mistakes; do not blame a translation for faithfully carrying one over. "
    "Judge meaning (wrong, missing or invented content), fluency in the target language, and layout (the same lines and "
    "paragraphs as the source, nothing added). Reply with one JSON object only: "
    '{"a": {"meaning": 1-5, "fluency": 1-5, "layout": 1-5, "errors": ["..."]}, "b": {same}, "better": "a" | "b" | "same"}. '
    "5 is flawless. List only real errors, each in a few words, with the source word or line."
)


def path_of(fixture):
    return FIX / (fixture + ".txt")


def case(args):
    (fixture, source, target), cfg_a, cfg_b, judge, rng = args
    text = path_of(fixture).read_text(encoding="utf-8").strip("\n")
    name = "%s_%s-%s" % (fixture.replace("/", "_"), source, target)
    results = []
    for model, effort in (cfg_a, cfg_b):
        out, answer, problem = translate(model, effort, source, target, text)
        folder = OUT / ("%s-%s" % (model, effort))
        folder.mkdir(parents=True, exist_ok=True)
        (folder / (name + ".txt")).write_text(out + "\n", encoding="utf-8")
        results.append((out, answer, problem))

    order = [0, 1]
    rng.shuffle(order)
    shown = "Source (%s):\n<source>\n%s\n</source>\n\nTranslation to %s, version A:\n<a>\n%s\n</a>\n\nVersion B:\n<b>\n%s\n</b>" % (
        prompt.NAMES[source], text, prompt.NAMES[target], results[order[0]][0], results[order[1]][0])
    verdict = claude.ask(judge[0], judge[1], JUDGE_SYSTEM, shown)
    try:
        data = json.loads(verdict.text[verdict.text.index("{"):verdict.text.rindex("}") + 1])
    except ValueError:
        data = {"error": verdict.text[:200] or verdict.error}

    return name, order, results, verdict, data


def main():
    cfg_a, cfg_b, judge = (sys.argv[1], sys.argv[2]), (sys.argv[3], sys.argv[4]), (sys.argv[5], sys.argv[6])
    rng = random.Random(7)
    jobs = [(c, cfg_a, cfg_b, judge, random.Random(rng.random())) for c in CASES]
    with ThreadPoolExecutor(3) as pool:
        done = list(pool.map(case, jobs))

    print("| Case | Words | %s s | %s s | Lines in/%s/%s | Meaning/fluency/layout %s | %s | Judge better |" % (
        cfg_a[0][7:], cfg_b[0][7:], "A", "B", cfg_a[0][7:], cfg_b[0][7:]))
    print("|---|---|---|---|---|---|---|---|")
    totals = [0.0, 0.0, 0.0]
    for (fixture, source, target), (name, order, results, verdict, data) in zip(CASES, done):
        text = path_of(fixture).read_text(encoding="utf-8").strip("\n")
        # data["a"] belongs to results[order[0]].
        by_model = {order[0]: data.get("a"), order[1]: data.get("b")}
        scores = []
        for i in (0, 1):
            s = by_model.get(i) or {}
            scores.append("%s/%s/%s" % (s.get("meaning", "?"), s.get("fluency", "?"), s.get("layout", "?")))
        better = data.get("better", "?")
        better = {"a": "A" if order[0] == 0 else "B", "b": "A" if order[1] == 0 else "B"}.get(better, better)
        totals[0] += results[0][1].usd
        totals[1] += results[1][1].usd
        totals[2] += verdict.usd
        print("| %s %s-%s | %d | %.1f | %.1f | %d/%d/%d | %s | %s | %s |" % (
            fixture, source, target, len(text.split()), results[0][1].seconds, results[1][1].seconds, len(text.split("\n")),
            len(results[0][0].split("\n")), len(results[1][0].split("\n")), scores[0], scores[1], better))
        for i in (0, 1):
            errors = (by_model.get(i) or {}).get("errors") or []
            if errors or results[i][2]:
                print("<!-- %s %s: %s %s -->" % (name, cfg_a[0] if i == 0 else cfg_b[0], results[i][2], "; ".join(map(str, errors))))
    print("Cost: A %.4f, B %.4f, judge %.4f USD" % tuple(totals))


if __name__ == "__main__":
    main()
