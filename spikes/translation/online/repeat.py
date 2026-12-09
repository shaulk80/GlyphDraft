"""Experiment A2: how often is the answer the source text unchanged (or not a translation)? Same request, N times.

    python repeat.py <model> <effort> <pair> <runs>

An answer counts as "echo" when its chrF against the source is above 60 (a translation scores under 30 against the source,
except between close languages); the average chrF against the reference is printed for the others.
"""

import sys
from concurrent.futures import ThreadPoolExecutor

import sentences
from translate import translate
from chrf import chrf


def one(model, effort, pair):
    source, target = pair.split("-")
    src = sentences.lines(source)
    out, answer, problem = translate(model, effort, source, target, "\n".join(src))
    got = out.split("\n") if not problem else ["(%s)" % problem]
    echo = chrf(got, src) > 60 if len(got) == len(src) else False
    ok = chrf(got, sentences.lines(target)) if len(got) == len(src) else -1
    return echo, ok, len(got), answer


def main():
    model, effort, pair, runs = sys.argv[1], sys.argv[2], sys.argv[3], int(sys.argv[4])
    effort = "" if effort == "none" else effort
    with ThreadPoolExecutor(4) as pool:
        results = list(pool.map(lambda _: one(model, effort, pair), range(runs)))
    echoes = sum(1 for r in results if r[0])
    good = [r[1] for r in results if not r[0] and r[1] >= 0]
    print("%s %s %s: %d of %d echo; wrong line counts %d; mean chrF of the others %.1f; mean %.1f s; %.5f USD" % (
        model, effort or "none", pair, echoes, runs, sum(1 for r in results if r[2] != 30),
        sum(good) / len(good) if good else 0, sum(r[3].seconds for r in results) / runs, sum(r[3].usd for r in results)))


if __name__ == "__main__":
    main()
