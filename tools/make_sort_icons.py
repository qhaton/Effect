#!/usr/bin/env python3
"""Generate the sort button icons (13x13 RGBA): three descending bars with a
small arrow. Effect's own drawing; replaces the earlier copies of ClientSort's
sprites. Usage: python3 tools/make_sort_icons.py
"""
from pathlib import Path
from PIL import Image

OUT = Path(__file__).resolve().parent.parent / "src/main/resources/assets/effect/textures/gui/sprites/widget"
SIZE = 13

# Bars as (row, width), left aligned at x=1, ending before the arrow column.
BARS = [(2, 7), (5, 5), (8, 3)]
ARROW_X = 10  # arrow column on the right: stem rows 1-8, head rows 9-11


def draw(color):
    img = Image.new("RGBA", (SIZE, SIZE), (0, 0, 0, 0))
    px = img.load()
    for row, width in BARS:
        for x in range(1, 1 + width):
            px[x, row] = color
            px[x, row + 1] = color
    # Arrow: vertical stem at ARROW_X, head rows 9-11.
    for y in range(1, 10):
        px[ARROW_X, y] = color
    for dy, span in ((0, 2), (1, 1), (2, 0)):
        for dx in range(-span, span + 1):
            px[ARROW_X + dx, 9 + dy] = color
    return img


def main():
    OUT.mkdir(parents=True, exist_ok=True)
    draw((220, 220, 228, 255)).save(OUT / "sort.png")
    draw((240, 240, 248, 255)).save(OUT / "sort_highlighted.png")
    draw((90, 90, 98, 255)).save(OUT / "sort_disabled.png")
    print("wrote", OUT)


if __name__ == "__main__":
    main()
