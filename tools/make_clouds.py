#!/usr/bin/env python3
"""Generate the 256x256 clouds.png used by Effect (replaces vanilla's).

Look: many small, round, well-separated white puffs scattered evenly,
seamless in both axes (1 texel = one 12x12-block cloud cell).

Usage: python3 tools/make_clouds.py [seed]
Writes src/main/resources/assets/minecraft/textures/environment/clouds.png
and prints coverage/size stats.
"""
import math, random, sys
from PIL import Image

SIZE = 256
OUT = "src/main/resources/assets/minecraft/textures/environment/clouds.png"


def draw_circle(field, cx, cy, r, wrap=True):
    """Additively paint a soft round blob, wrapping around the edges."""
    lo = int(math.floor(cx - r)); hi = int(math.ceil(cx + r))
    loy = int(math.floor(cy - r)); hiy = int(math.ceil(cy + r))
    for x in range(lo, hi + 1):
        for y in range(loy, hiy + 1):
            if not wrap and not (0 <= x < SIZE and 0 <= y < SIZE):
                continue
            wx, wy = x % SIZE, y % SIZE
            d = math.hypot(x - cx, y - cy)
            if d < r:
                # soft core, quick falloff near the rim; max-combine so
                # overlapping lobes merge into one round silhouette
                t = 1.0 - d / r
                field[wy][wx] = max(field[wy][wx], t * t)


def main():
    seed = int(sys.argv[1]) if len(sys.argv) > 1 else 20261225
    rnd = random.Random(seed)
    field = [[0.0] * SIZE for _ in range(SIZE)]

    # Grid of candidate cells so clouds never clump; each populated cell gets
    # one small round puff (possibly a tight double-lobe for a cotton look).
    cells = 8                      # 8x8 grid -> 32px pitch
    pitch = SIZE // cells          # 32
    placed = 0
    radii = []
    for gx in range(cells):
        for gy in range(cells):
            if rnd.random() < 0.88:  # ~57 clouds
                jx = rnd.uniform(-5, 5)
                jy = rnd.uniform(-5, 5)
                cx = gx * pitch + pitch / 2 + jx
                cy = gy * pitch + pitch / 2 + jy
                r = rnd.uniform(4.0, 6.5)
                radii.append(2 * r)
                draw_circle(field, cx, cy, r)
                if rnd.random() < 0.45:  # small companion lobe
                    r2 = rnd.uniform(2.2, 3.4)
                    ang = rnd.uniform(0, 2 * math.pi)
                    d = rnd.uniform(2.5, 4.0)
                    draw_circle(field, cx + math.cos(ang) * d,
                                cy + math.sin(ang) * d, r2)
                placed += 1

    # Threshold the accumulated density into binary cloud cells.
    img = Image.new("RGBA", (SIZE, SIZE), (0, 0, 0, 0))
    px = img.load()
    covered = 0
    for y in range(SIZE):
        for x in range(SIZE):
            if field[y][x] >= 0.15:
                px[x, y] = (255, 255, 255, 255)
                covered += 1

    # Erode single-pixel spikes for a rounder look: drop cells with <3 filled
    # orthogonal neighbours (one pass).
    solid = [[px[x, y][3] == 255 for x in range(SIZE)] for y in range(SIZE)]
    for y in range(SIZE):
        for x in range(SIZE):
            if solid[y][x]:
                n = sum([solid[(y - 1) % SIZE][x], solid[(y + 1) % SIZE][x],
                         solid[y][(x - 1) % SIZE], solid[y][(x + 1) % SIZE]])
                if n < 2:
                    px[x, y] = (0, 0, 0, 0)
                    covered -= 1

    img.save(OUT)
    coverage = covered / (SIZE * SIZE) * 100.0
    avg_d = sum(radii) / max(1, len(radii))
    print(f"clouds.png written: {placed} puffs, coverage {coverage:.1f}%, "
          f"avg puff diameter {avg_d:.1f} texels (~{avg_d * 12:.0f} blocks)")
    # tiny ASCII preview
    step = 2
    for y in range(0, SIZE, step):
        row = "".join("#" if px[x, y][3] else "." for x in range(0, SIZE, step))
        print(row)


if __name__ == "__main__":
    main()
