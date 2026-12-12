"""Picks the real-speech clips of the spike from the dev split of Google's FLEURS (CC BY 4.0) and writes them as a folder of
private fixtures (manifest.tsv, <name>.wav, <name>.txt), so that SpeechBaselineTest reads them with the models on the
device when GLYPHDRAFT_PRIVATE_SPEECH_DIR names that folder.

    python -I spikes/online-speech/fleurs.py <download folder> <new folder for the clips>

The download folder holds he_il/ and ru_ru/, each with dev.tsv and dev.tar.gz of
https://huggingface.co/datasets/google/fleurs/tree/main/data. Both folders stay outside the repository. Picked: 20
different sentences per language, without digits (they would be counted as errors when a model writes them as words), in
clips of 8 to 30 seconds, with a fixed seed.
"""

import csv
import random
import subprocess
import sys
import tarfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
PREPARE = ROOT / "scripts/fixtures/PrepareSpeech.java"
LANGUAGES = {"he": "he_il", "ru": "ru_ru"}
CLIPS = 20
SHORTEST_SECONDS = 8
LONGEST_SECONDS = 30
RATE = 16000
SEED = 7


def candidates(table):
    with table.open(encoding="utf-8", newline="") as rows:
        for row in csv.reader(rows, delimiter="\t", quoting=csv.QUOTE_NONE):
            sentence, file, text, samples = row[0], row[1], row[2], int(row[5])
            if not any(c.isdigit() for c in text) and SHORTEST_SECONDS <= samples / RATE <= LONGEST_SECONDS:
                yield sentence, file, text


def picked(table):
    by_sentence = {}
    for sentence, file, text in candidates(table):
        by_sentence.setdefault(sentence, (file, text))

    return random.Random(SEED).sample([by_sentence[key] for key in sorted(by_sentence)], CLIPS)


def extract(archive, wanted, folder):
    """Writes each wanted member under its own plain name; names inside the archive never become paths."""
    with tarfile.open(archive, "r:gz") as tar:
        for member in tar:
            name = member.name.rsplit("/", 1)[-1]
            if member.isfile() and name in wanted:
                (folder / wanted[name]).write_bytes(tar.extractfile(member).read())


def main():
    download, out = Path(sys.argv[1]), Path(sys.argv[2])
    originals = out / "originals"
    fixtures = out / "fixtures"
    originals.mkdir(parents=True)
    fixtures.mkdir()
    manifest = ["name\tlanguage\tsource\trecording"]
    for code, folder in LANGUAGES.items():
        clips = picked(download / folder / "dev.tsv")
        wanted = {file: "%s-%02d.wav" % (code, i) for i, (file, _) in enumerate(clips, 1)}
        extract(download / folder / "dev.tar.gz", wanted, originals)
        for file, text in clips:
            name = wanted[file].removesuffix(".wav")
            subprocess.run(["java", str(PREPARE), str(originals / wanted[file]), str(fixtures / wanted[file])], check=True)
            (fixtures / (name + ".txt")).write_text(text + "\n", encoding="utf-8")
            manifest.append("%s\t%s\treal\tquiet" % (name, code))
    (fixtures / "manifest.tsv").write_text("\n".join(manifest) + "\n", encoding="utf-8")
    print("%d clips in %s" % (len(manifest) - 1, fixtures))


if __name__ == "__main__":
    main()
