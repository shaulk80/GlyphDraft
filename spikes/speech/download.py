"""Downloads the models listed in models.tsv into data/spike-models/m5 (git-ignored) and checks them.

Run from the repository root: python -I spikes/speech/download.py [folder ...]
The downloading and checking is that of the M4 spike (spikes/handwriting/download.py), pointed at this spike's list.
"""

import sys
from pathlib import Path

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE.parent / "handwriting"))

import download as shared  # noqa: E402  (found through the path above)

shared.HERE = HERE
shared.TARGET = HERE.parent.parent / "data" / "spike-models" / "m5"

if __name__ == "__main__":
    sys.exit(shared.main(set(sys.argv[1:])))
