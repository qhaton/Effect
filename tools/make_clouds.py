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

    # Dense jittered grid so clouds spread evenly: 9x9 cells -> ~78 puffs,
    # each a rounded square (occasionally a merged double for variety).
    cells = 9
    pitch = SIZE / cells
    placed = 0
    sizes = []
    for gx in range(cells):
        for gy in range(cells):
            if rnd.random() < 0.96:
                jx = rnd.uniform(-pitch * 0.28, pitch * 0.28)
                jy = rnd.uniform(-pitch * 0.28, pitch * 0.28)
                cx = gx * pitch + pitch / 2 + jx
                cy = gy * pitch + pitch / 2 + jy
                hw = rnd.uniform(4.0, 8.5)   # half width  (8..17 texels wide)
                hh = rnd.uniform(3.0, 6.0)   # half height (6..12 texels tall)
                radius = min(hw, hh) * rnd.uniform(0.45, 0.6)
                sizes.append(2 * hw)
                draw_rounded_square(field, cx, cy, hw, hh, radius)
                if rnd.random() < 0.3:  # companion lobe, partially merged
                    hw2 = rnd.uniform(2.5, 5.0)
                    hh2 = rnd.uniform(2.0, 4.0)
                    r2 = min(hw2, hh2) * 0.55
                    draw_rounded_square(field,
                                        cx + hw + hw2 - 1.2,
                                        cy + rnd.uniform(-1.5, 1.5),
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
