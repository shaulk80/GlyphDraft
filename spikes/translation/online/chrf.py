"""Corpus chrF as in spikes/translation Metrics.kt: character n-grams 1 to 6, whitespace ignored, beta 2."""

from collections import Counter

MAX_ORDER = 6
BETA2 = 4.0


def chrf(hypotheses, references):
    match = [0.0] * MAX_ORDER
    hyp_total = [0.0] * MAX_ORDER
    ref_total = [0.0] * MAX_ORDER
    for hypothesis, reference in zip(hypotheses, references):
        h = "".join(hypothesis.split())
        r = "".join(reference.split())
        for order in range(1, MAX_ORDER + 1):
            hg = _grams(h, order)
            rg = _grams(r, order)
            hyp_total[order - 1] += sum(hg.values())
            ref_total[order - 1] += sum(rg.values())
            match[order - 1] += sum(min(count, rg.get(gram, 0)) for gram, count in hg.items())

    precision = sum(m / t if t else 0 for m, t in zip(match, hyp_total)) / MAX_ORDER
    recall = sum(m / t if t else 0 for m, t in zip(match, ref_total)) / MAX_ORDER
    return 100.0 * (1 + BETA2) * precision * recall / max(BETA2 * precision + recall, 1e-12)


def _grams(text, order):
    return Counter(text[i:i + order] for i in range(len(text) - order + 1))
