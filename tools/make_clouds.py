#!/usr/bin/env python3
"""Generate the 256x256 clouds.png used by Effect (replaces vanilla's).

Look (user request, Complementary-Reimagined style): MANY small SQUARE
puffs with ROUNDED CORNERS, evenly scattered, seamless in both axes
(1 texel = one 12x12-block cloud cell).

Usage: python3 tools/make_clouds.py [seed]
Writes src/main/resources/assets/minecraft/textures/environment/clouds.png
and prints coverage/size stats.
"""
import math, random, sys
from PIL import Image

SIZE = 256
OUT = "src/main/resources/assets/minecraft/textures/environment/clouds.png"


def draw_rounded_square(field, cx, cy, half_w, half_h, radius):
    """Paint a filled rounded-corner rectangle centered at (cx, cy),
    wrapping around the texture edges."""
    lo_x = int(math.floor(cx - half_w - 1)); hi_x = int(math.ceil(cx + half_w + 1))
    lo_y = int(math.floor(cy - half_h - 1)); hi_y = int(math.ceil(cy + half_h + 1))
    for x in range(lo_x, hi_x + 1):
        for y in range(lo_y, hi_y + 1):
            wx, wy = x % SIZE, y % SIZE
            dx = abs(x - cx)
            dy = abs(y - cy)
            if dx > half_w or dy > half_h:
                continue
            # corner region: distance from the corner arc center
            cxr = half_w - radius
            cyr = half_h - radius
            if dx > cxr and dy > cyr:
                d = math.hypot(dx - cxr, dy - cyr)
                if d > radius:
                    continue
            field[wy][wx] = 1


def main():
    seed = int(sys.argv[1]) if len(sys.argv) > 1 else 20261226
    rnd = random.Random(seed)
    field = [[0.0] * SIZE for _ in range(SIZE)]

    # Dense jittered grid so clouds spread evenly: 12x12 cells -> ~130
    # SMALL puffs (1.5-4.5 texels = 18-54 blocks), Complementary-style.
    cells = 12
    pitch = SIZE / cells
    placed = 0
    sizes = []
    for gx in range(cells):
        for gy in range(cells):
            if rnd.random() < 0.9:
                jx = rnd.uniform(-pitch * 0.3, pitch * 0.3)
                jy = rnd.uniform(-pitch * 0.3, pitch * 0.3)
                cx = gx * pitch + pitch / 2 + jx
                cy = gy * pitch + pitch / 2 + jy
                hw = rnd.uniform(0.9, 2.2)   # half width  (1.8..4.4 texels)
                hh = rnd.uniform(0.8, 1.7)   # half height
                radius = min(hw, hh) * rnd.uniform(0.55, 0.7)
                sizes.append(2 * hw)
                draw_rounded_square(field, cx, cy, hw, hh, radius)
                if rnd.random() < 0.35:  # companion lobe, partially merged
                    hw2 = rnd.uniform(0.6, 1.4)
                    hh2 = rnd.uniform(0.5, 1.0)
                    r2 = min(hw2, hh2) * 0.6
                    draw_rounded_square(field,
                                        cx + hw + hw2 - 0.5,
                                        cy + rnd.uniform(-0.8, 0.8),
                                        hw2, hh2, r2)
                placed += 1

    img = Image.new("RGBA", (SIZE, SIZE), (0, 0, 0, 0))
    px = img.load()
    covered = 0
    for y in range(SIZE):
        for x in range(SIZE):
            if field[y][x] >= 1.0:
                px[x, y] = (255, 255, 255, 255)
                covered += 1

    img.save(OUT)
    coverage = covered / (SIZE * SIZE) * 100.0
    avg_w = sum(sizes) / max(1, len(sizes))
    print(f"clouds.png written: {placed} puffs, coverage {coverage:.1f}%, "
          f"avg width {avg_w:.1f} texels (~{avg_w * 12:.0f} blocks)")
    step = 2
    for y in range(0, SIZE, step):
        print("".join("#" if px[x, y][3] else "." for x in range(0, SIZE, step)))


if __name__ == "__main__":
    main()
