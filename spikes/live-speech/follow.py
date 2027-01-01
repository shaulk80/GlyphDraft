"""How a draft could be shown, worked out from the logs that `live` keeps (log-*.txt in data/spike-readings/m14).

Usage, from the repository root: python -I spikes/live-speech/follow.py data/spike-readings/m14/log-small-*.txt

Ways to show what is read in the middle of a phrase: all of it; all but the last 1, 2 or 3 words; or only the words that
two readings in a row agree on as settled, and the rest in grey. For each: how many words changed or went after they were
shown (% of the final words), and how much later than at once a word is there (mean, s). `phrase`: from the end of a phrase
until its reading is there (median, 95 %).
"""
import glob
import re
import sys
from difflib import SequenceMatcher


def words(text, cjk):
    plain = "".join(c if c.isalnum() else " " for c in text.lower())
    return [c for c in plain if c != " "] if cjk else plain.split()


def kept(old, new):
    return sum(block.size for block in SequenceMatcher(None, old, new, autojunk=False).get_matching_blocks())


def common(a, b):
    count = 0
    while count < min(len(a), len(b)) and a[count] == b[count]:
        count += 1
    return count


def follow(rows, cjk, policy):
    done, draft, before, shown, gone, times = [], [], [], [], 0, []
    for start, finished, commits, careful, reads, text in rows:
        if reads:
            now = words(text, cjk)
            whole = careful or commits
            if policy == "agree":
                draft = now if commits else now[: common(before, now)]
            elif whole:
                draft = now
            else:
                draft = now[: max(0, len(now) - policy * (2 if cjk else 1))]
            before = now
        if commits:
            done, draft, before = done + (draft if reads else before), [], []
        screen = done + draft
        same = common(shown, screen)
        gone += len(shown) - same - kept(shown[same:], screen[same:])
        shown = screen
        while len(times) < len(shown):
            times.append(finished)
    return 100 * gone / max(1, len(shown)), times


def at(values, share):
    return sorted(values)[int((len(values) - 1) * share)]


print("log\tphrase\t" + "\t".join(f"{name}: rewritten, later" for name in ["all", "but 1", "but 2", "but 3", "agreed"]))
for path in [found for argument in sys.argv[1:] for found in sorted(glob.glob(argument))]:
    rows, phrase = [], []
    for line in open(path, encoding="utf-8"):
        start, to, began, finished, commits, careful, reads, hold, text = line.rstrip("\n").split("\t")
        rows.append((float(start), float(finished), commits == "true", careful == "true", reads == "true", text))
        if careful == "true" and reads == "true" and hold == "false":
            phrase.append(float(finished) - float(to) + 0.2)
    cjk = re.search(r"-(zh|ja)-", path) is not None
    cells = []
    first = None
    for policy in [0, 1, 2, 3, "agree"]:
        gone, times = follow(rows, cjk, policy)
        first = first or times
        count = min(len(first), len(times))
        later = sum(b - a for a, b in zip(first, times)) / max(1, count)
        cells.append(f"{gone:.1f}, {later:.1f}")
    name = re.split(r"[\\/]", path)[-1][4:-4]
    print(f"{name}\t{at(phrase, 0.5):.1f}, {at(phrase, 0.95):.1f}\t" + "\t".join(cells))
