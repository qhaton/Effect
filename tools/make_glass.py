#!/usr/bin/env python3
"""Generate the glass.png override used by Effect (vanilla 26.2 base).

User request: the diagonal glint "dots" on glass are too prominent. This
keeps the vanilla 1px frame and SHRINKS + fades the two diagonal streak
clusters: 3px -> 2px (top-left), 2px -> 2px (bottom-right), alpha 255 -> 150,
colors sampled from the original streak pixels.

Usage: python3 tools/make_glass.py
Writes src/main/resources/assets/minecraft/textures/block/glass.png.
"""
from PIL import Image

SRC = "/tmp/mctex/glass.png"
OUT = "src/main/resources/assets/minecraft/textures/block/glass.png"

# Vanilla 26.2 streak pixels (pixel-audited): top-left 3px diagonal,
# bottom-right 2px diagonal.
OLD_TOP = [(4, 2), (3, 3), (2, 4)]
OLD_BOTTOM = [(13, 12), (12, 13)]

NEW_TOP = [(3, 2), (2, 3)]          # one texel shorter, closer to the frame
NEW_BOTTOM = [(13, 12), (12, 13)]   # same place, faded
ALPHA = 150


def main():
    img = Image.open(SRC).convert("RGBA")
    px = img.load()
    color = px[13, 12][:3]  # (208, 234, 233) - vanilla streak color, sampled BEFORE erasing
    for x, y in OLD_TOP + OLD_BOTTOM:
        px[x, y] = (128, 128, 128, 0)
    for x, y in NEW_TOP + NEW_BOTTOM:
        px[x, y] = (color[0], color[1], color[2], ALPHA)
    img.save(OUT)
    print("glass.png override written")
    # preview
    p = img.load()
    for y in range(16):
        print("".join("#" if p[x, y][3] else "." for x in range(16)))


if __name__ == "__main__":
    main()
