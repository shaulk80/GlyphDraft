"""Experiment C: long texts. A text of about N words is built from English fixtures and sentences (paragraphs, blank lines),
translated in one request; time, tokens, line count and the share of lines that are still English are printed.

    python long.py <model> <effort> <target> <words>...
"""

import sys
from pathlib import Path

import sentences
from translate import translate

ROOT = Path(__file__).resolve().parents[3]
FIX = ROOT / "engine/src/test/resources/fixtures"


def build(words):
    parts = [(FIX / n).read_text(encoding="utf-8").strip() for n in ("en-clean.txt", "en-skew.txt", *["handwriting/en-0%d.txt" % i for i in range(1, 6)])]
    sents = sentences.lines("en")
    paragraphs = parts + ["\n".join(sents[i:i + 5]) for i in range(0, 30, 5)]
    out, count, i = [], 0, 0
    while count < words:
        p = paragraphs[i % len(paragraphs)]
        out.append(p)
        count += len(p.split())
        i += 1
    return "\n\n".join(out)


def main():
    model, effort, target, sizes = sys.argv[1], sys.argv[2], sys.argv[3], [int(x) for x in sys.argv[4:]]
    print("| Words | Target | Seconds | Tokens in/out | USD | Lines in/out | Lines still English | Stop |")
    print("|---|---|---|---|---|---|---|---|")
    for size in sizes:
        text = build(size)
        out, a, problem = translate(model, effort, "en", target, text, max_tokens=64000)
        src = text.split("\n")
        got = out.split("\n")
        same = sum(1 for s, g in zip(src, got) if s.strip() and s == g)
        print("| %d | %s | %.1f | %d/%d | %.4f | %d/%d | %d | %s %s%s |" % (len(text.split()), target, a.seconds, a.input_tokens, a.output_tokens, a.usd, len(src), len(got) if not problem else 0, same, a.stop, problem, a.error[:80]))
        sys.stdout.flush()


if __name__ == "__main__":
    main()
