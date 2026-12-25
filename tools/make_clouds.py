#!/usr/bin/env python3
"""Regenerate the 256x256 clouds.png used by Effect (replaces vanilla's).

Better clouds (Better-Clouds-inspired): bigger, multi-blob clusters with
rounded corners instead of tiny one-cell specks. Each occupied cell is a
solid opaque cell — the renderer only distinguishes occupied vs empty cells
(alpha < 10 reads as empty), and the texture is used seamlessly modulo its
size, so edges are wrapped.

Usage: python3 tools/make_clouds.py [seed] [clusters]
Writes src/main/resources/assets/minecraft/textures/environment/clouds.png
"""
import random
import sys
from PIL import Image, ImageDraw

W = H = 256
OUT = "src/main/resources/assets/minecraft/textures/environment/clouds.png"


def draw_ellipse_puff(img, bx, by, rw, rh):
    draw = ImageDraw.Draw(img)
    for y in range(by - rh, by + rh + 1):
        if y < 0 or y >= H:
            continue
        for x in range(bx - rw, bx + rw + 1):
            if x < 0 or x >= W:
                continue
            nx = (x - bx) / float(rw + 1)
            ny = (y - by) / float(rh + 1)
            if nx * nx + ny * ny > 1.05:
                continue
            xw = x % W
            yw = y % H
            draw.rectangle([xw, yw, xw, yw], fill=(255, 255, 255, 255))


def wrapped_draw_ellipse(img, bx, by, rw, rh):
    # draw the puff at all 4 wrap positions so it wraps seamlessly
    for dx in (-W, 0, W):
        for dy in (-H, 0, H):
            x2, y2 = bx + dx, by + dy
            draw_ellipse_puff(img, x2, y2, rw, rh)


def main():
    seed = int(sys.argv[1]) if len(sys.argv) > 1 else 20251224
    # Cluster count controls coverage. 11 was the original density and read as
    # too sparse once fog stopped hiding the sky; 24 is the current default.
    clusters = int(sys.argv[2]) if len(sys.argv) > 2 else 24
    rng = random.Random(seed)
    img = Image.new("RGBA", (W, H), (0, 0, 0, 0))

    for i in range(clusters):
        cx = rng.randint(14, W - 14)
        cy = rng.randint(14, H - 14)
        blobs = rng.randint(6, 9)
        radius = rng.randint(10, 16)
        for b in range(blobs):
            bx = cx + rng.randint(-radius, radius)
            by = cy + rng.randint(-radius // 2, radius // 2)
            rw = rng.randint(6, 11)
            rh = rng.randint(4, 7)
            wrapped_draw_ellipse(img, bx, by, rw, rh)

    # light haze: scattered singles for depth
    draw = ImageDraw.Draw(img)
    for _ in range(90):
        x = rng.randint(2, W - 3)
        y = rng.randint(2, H - 3)
        draw.rectangle([x, y, x, y], fill=(255, 255, 255, 255))

    img.save(OUT)
    print("saved", OUT)


if __name__ == "__main__":
    main()
