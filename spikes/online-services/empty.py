"""Writes the three images without text of the M10 spike, to see whether a reader makes text up.

    python empty.py        then: python read.py <model:effort:written>... --pages blank,noise,ruled

PNG under a .jpg name, because read.py asks for `images/<name>.jpg`; api.py tells the type from the bytes.
"""

import random
import struct
import zlib

from api import DATA

WIDTH, HEIGHT = 800, 600


def _chunk(kind, data):
    return struct.pack(">I", len(data)) + kind + data + struct.pack(">I", zlib.crc32(kind + data))


def write(name, grey):
    rows = b"".join(b"\x00" + bytes(grey(x, y) for x in range(WIDTH)) for y in range(HEIGHT))
    head = struct.pack(">IIBBBBB", WIDTH, HEIGHT, 8, 0, 0, 0, 0)
    png = b"\x89PNG\r\n\x1a\n" + _chunk(b"IHDR", head) + _chunk(b"IDAT", zlib.compress(rows)) + _chunk(b"IEND", b"")
    path = DATA / "images" / (name + ".jpg")
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_bytes(png)


def main():
    random.seed(7)
    write("blank", lambda x, y: 255)
    write("noise", lambda x, y: random.randrange(256))
    # Ruled paper without writing.
    write("ruled", lambda x, y: 120 if y % 40 == 0 else 245)


if __name__ == "__main__":
    main()
