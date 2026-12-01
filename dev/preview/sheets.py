#!/usr/bin/env python3
"""Contact sheets of the settings previews from a demo "ui" run: sheets.py <run out dir> <sheet.png> case[,case...]
[--cols N] [--step MS] [--scale K]. One block of rows per case, frames labelled with their time in the loop."""
import argparse
import re
from pathlib import Path

from PIL import Image, ImageDraw

BOX = (1420, 141, 1816, 439)


def main():
    ap = argparse.ArgumentParser(description=__doc__)
    ap.add_argument("run", type=Path)
    ap.add_argument("out", type=Path)
    ap.add_argument("cases")
    ap.add_argument("--cols", type=int, default=6)
    ap.add_argument("--step", type=int, default=300)
    ap.add_argument("--scale", type=float, default=0.75)
    a = ap.parse_args()
    w, h = round((BOX[2] - BOX[0]) * a.scale), round((BOX[3] - BOX[1]) * a.scale)
    blocks = []
    for case in a.cases.split(","):
        frames = []
        for f in sorted((a.run / "ui").glob(case + "-*.png")):
            m = re.fullmatch(re.escape(case) + r"-(\d{5})\.png", f.name)
            if m and int(m[1]) % a.step == 0:
                frames.append((int(m[1]), f))
        rows = (len(frames) + a.cols - 1) // a.cols
        block = Image.new("RGB", (a.cols * (w + 4), 14 + rows * (h + 4)), (60, 20, 60))
        d = ImageDraw.Draw(block)
        d.text((4, 2), case, fill="white")
        for i, (t, f) in enumerate(frames):
            x, y = (i % a.cols) * (w + 4), 14 + (i // a.cols) * (h + 4)
            block.paste(Image.open(f).convert("RGB").crop(BOX).resize((w, h), Image.NEAREST if a.scale == 1 else Image.LANCZOS), (x, y))
            d.text((x + 4, y + 3), str(t), fill=(120, 200, 255))
        blocks.append(block)
    sheet = Image.new("RGB", (max(b.width for b in blocks), sum(b.height for b in blocks)), (60, 20, 60))
    y = 0
    for b in blocks:
        sheet.paste(b, (0, y))
        y += b.height
    a.out.parent.mkdir(parents=True, exist_ok=True)
    sheet.save(a.out)
    print(a.out, sheet.size)


main()
