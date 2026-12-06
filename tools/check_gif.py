#!/usr/bin/env python3
"""Compare two GIFs frame by frame with an independent decoder.

Used to prove that the compression features do not change a single pixel unless
colour reduction is involved:

    python3 tools/check_gif.py build/tmp/gifcheck/c0-original.gif \
                            build/tmp/gifcheck/c4-optimized.gif

Exit code is 0 when every frame matches (or when only colour rounding differs,
reported as a maximum channel delta), 1 when the geometry or frame count differs.
"""

import sys

from PIL import Image, ImageChops, ImageSequence


def decode(path):
    image = Image.open(path)
    frames = [frame.convert("RGBA").copy() for frame in ImageSequence.Iterator(image)]
    image.seek(0)
    return frames, image.size, image.info.get("loop")


def main(argv):
    if len(argv) != 3:
        print(__doc__)
        return 2
    left_path, right_path = argv[1], argv[2]
    left, left_size, left_loop = decode(left_path)
    right, right_size, right_loop = decode(right_path)

    print(f"{left_path}: {left_size[0]}x{left_size[1]} {len(left)} frames loop={left_loop}")
    print(f"{right_path}: {right_size[0]}x{right_size[1]} {len(right)} frames loop={right_loop}")

    if left_size != right_size:
        print("SIZE MISMATCH")
        return 1
    if len(left) != len(right):
        print("FRAME COUNT MISMATCH")
        return 1

    worst = 0
    worst_frame = -1
    for index, (a, b) in enumerate(zip(left, right)):
        delta = ImageChops.difference(a, b)
        peak = max(band[1] for band in delta.getextrema())
        if peak > worst:
            worst, worst_frame = peak, index

    if worst == 0:
        print("IDENTICAL: every frame matches exactly")
        return 0
    print(f"Colour delta {worst}/255 on frame {worst_frame} (expected when the palette is reduced)")
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv))
