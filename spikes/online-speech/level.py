"""Brings every clip of one language to the same peak level, to test whether quiet speech is what a long file loses.

    python -I spikes/online-speech/level.py <language code> <folder of clips> <new folder>

Join the new clips with `PrepareSpeech.java --join` afterwards, as for the other long files.
"""

import array
import shutil
import sys
import wave
from pathlib import Path

PEAK = 0.7 * 32767


def levelled(source, target):
    with wave.open(str(source), "rb") as audio:
        layout = audio.getparams()
        samples = array.array("h", audio.readframes(audio.getnframes()))
    gain = PEAK / max(1, max(map(abs, samples)))
    with wave.open(str(target), "wb") as audio:
        audio.setparams(layout)
        audio.writeframes(array.array("h", (int(sample * gain) for sample in samples)).tobytes())


def main():
    code, source, target = sys.argv[1], Path(sys.argv[2]), Path(sys.argv[3])
    target.mkdir(parents=True)
    for clip in sorted(source.glob(code + "-*.wav")):
        levelled(clip, target / clip.name)
        shutil.copy(clip.with_suffix(".txt"), target)


if __name__ == "__main__":
    main()
