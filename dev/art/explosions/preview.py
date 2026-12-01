#!/usr/bin/env python3
"""Review kit for the explosion candidates. Usage: preview.py <name>

Reads dev/art/explosions/<name>/<name>.aseprite and <name>/meta.json
  {"anchor": [x, y], "px_per_block": 10}   anchor = the sprite pixel that sits on the TNT's centre-bottom (ground)
Exports the frames with Aseprite itself, then writes into <name>/review/:
  strip.png           all frames at 1x, side by side
  sheet.png           every frame at 4x on sky | cave, labelled with its start tick and hold
  scene_sheet.png     every frame placed in a real game frame at in-game size (TNT block = 70 px)
  scene.webp          that scene animated at 60 fps (3 video frames per tick)
  big.webp            the 4x sky version animated at 60 fps
  check.txt           objective checks (colours, alpha, orphans, beat lengths)
preview.py <name> top does the same for <name>/top.aseprite (the view from above) into <name>/review_top/;
preview.py <name> wave for <name>/wave.aseprite (the ground shockwave) into <name>/review_wave/.
"""
import json
import subprocess
import sys
from pathlib import Path

from PIL import Image, ImageDraw

HERE = Path(__file__).resolve().parent
ASE = "/home/emppu/.local/share/Steam/steamapps/common/Aseprite/aseprite"
SKY, CAVE = (120, 167, 255), (22, 22, 28)
BLOCK_PX = 70
PAD = 600
TNT_BOTTOM = (487, 369 + PAD)
TOP_CENTRE, TOP_BLOCK_PX, WAVE_BLOCK_PX = (480, 266), 36, 24


def export(name, source=None, folder="review"):
    d = HERE / name
    rev = d / folder
    rev.mkdir(exist_ok=True)
    strip, data = rev / "strip.png", rev / "strip.json"
    subprocess.run([ASE, "-b", str(d / f"{source or name}.aseprite"), "--sheet", str(strip), "--sheet-type", "horizontal",
                    "--data", str(data), "--format", "json-array"], check=True, capture_output=True)
    js = json.loads(data.read_text())
    sheet = Image.open(strip).convert("RGBA")
    frames, ticks = [], []
    for f in js["frames"]:
        r = f["frame"]
        frames.append(sheet.crop((r["x"], r["y"], r["x"] + r["w"], r["y"] + r["h"])))
        ticks.append(f["duration"] / 50)
    return d, rev, frames, ticks


def checks(frames, ticks):
    out, allc = [], set()
    semi = orphans = 0
    for i, f in enumerate(frames):
        px = f.load()
        w, h = f.size
        cols = set()
        fo = 0
        for y in range(h):
            for x in range(w):
                c = px[x, y]
                if c[3] not in (0, 255):
                    semi += 1
                if c[3] == 255:
                    cols.add(c[:3])
                    if not any(0 <= x + dx < w and 0 <= y + dy < h and px[x + dx, y + dy][3] == 255
                               for dx in (-1, 0, 1) for dy in (-1, 0, 1) if dx or dy):
                        fo += 1
        orphans += fo
        allc |= cols
        out.append(f"frame {i:2d}  hold {ticks[i]:g} tick  colours {len(cols):2d}  orphan px {fo}")
    total = sum(ticks)
    short = [i for i, t in enumerate(ticks) if t < 0.5]
    head = [f"frames {len(frames)}, {total:g} ticks = {total / 20:.2f} s, size {frames[0].size[0]}x{frames[0].size[1]}",
            f"unique colours {len(allc)} (limit 14)  semi-transparent px {semi} (must be 0)  isolated px {orphans}",
            f"frames held < 0.5 tick: {short or 'none'}",
            "palette: " + " ".join("#%02X%02X%02X" % c for c in sorted(allc, key=lambda c: sum(c)))]
    return "\n".join(head + out) + "\n"


def tile(f, bg, k=4):
    t = Image.new("RGBA", (f.size[0] * k, f.size[1] * k), bg + (255,))
    t.alpha_composite(f.resize(t.size, Image.NEAREST))
    return t


def label(img, text):
    ImageDraw.Draw(img).text((4, 2), text, fill=(255, 255, 255, 255), stroke_width=2, stroke_fill=(0, 0, 0, 255))
    return img


def scene_frames(frames, meta):
    src = Image.open(HERE / "backdrop_day.png").convert("RGBA")
    bd = Image.new("RGBA", (src.size[0], src.size[1] + PAD), src.getpixel((5, 0)))
    bd.paste(src, (0, PAD))
    k = BLOCK_PX / meta["px_per_block"]
    ax, ay = meta["anchor"]
    w, h = frames[0].size
    sw, sh = round(w * k), round(h * k)
    ox, oy = round(TNT_BOTTOM[0] - ax * k), round(TNT_BOTTOM[1] - ay * k)
    out = []
    for f in frames:
        b = bd.copy()
        b.alpha_composite(f.resize((sw, sh), Image.NEAREST), (ox, oy))
        out.append(b)
    return out


def webp(imgs, ticks, path, scale=1.0):
    seq, dur = [], []
    for im, t in zip(imgs, ticks):
        if scale != 1.0:
            im = im.resize((round(im.size[0] * scale), round(im.size[1] * scale)), Image.LANCZOS)
        seq.append(im.convert("RGB"))
        dur.append(max(1, round(t * 50)))
    seq.append(seq[-1])
    dur.append(500)
    seq[0].save(path, save_all=True, append_images=seq[1:], duration=dur, loop=0, lossless=False, quality=92, method=4)

def grid(tiles, cols, path):
    w, h = tiles[0].size
    rows = (len(tiles) + cols - 1) // cols
    g = Image.new("RGBA", (cols * (w + 4) + 4, rows * (h + 4) + 4), (40, 40, 40, 255))
    for i, t in enumerate(tiles):
        g.alpha_composite(t, (4 + (i % cols) * (w + 4), 4 + (i // cols) * (h + 4)))
    g.convert("RGB").save(path)


def top_main(name, kind="top"):
    """preview.py <name> top|wave: <name>/top.aseprite (or wave.aseprite) on game frames seen from straight above,
    written to <name>/review_top/ (review_wave/)."""
    d, rev, frames, ticks = export(name, kind, f"review_{kind}")
    block = TOP_BLOCK_PX if kind == "top" else WAVE_BLOCK_PX
    meta = json.loads((d / "meta.json").read_text())
    (rev / "check.txt").write_text(checks(frames, ticks))
    side = json.loads((d / "review" / "strip.json").read_text())["frames"]
    if kind == "top" and [f["duration"] / 50 for f in side] != ticks:
        print(f"MISMATCH: side has {len(side)} frames, top has {len(ticks)}: they must match frame for frame")
    starts = [sum(ticks[:i]) for i in range(len(ticks))]
    grid([label(tile(f, (88, 112, 54)), f"t{s:g}") for f, s in zip(frames, starts)], 6, rev / "sheet.png")
    k = block / meta["px_per_block"]
    ax, ay = meta[f"{kind}_anchor"]
    w, h = frames[0].size
    grass = Image.open(HERE / "backdrop_top_grass.png").convert("RGBA")
    crater = Image.open(HERE / "backdrop_top_crater.png").convert("RGBA")
    ox, oy = round(TOP_CENTRE[0] - ax * k), round(TOP_CENTRE[1] - ay * k)
    sc = []
    for f, s in zip(frames, starts):
        b = (grass if s < 1 else crater).copy()
        b.alpha_composite(f.resize((round(w * k), round(h * k)), Image.NEAREST), (ox, oy))
        sc.append(b)
    box = (max(0, ox - 30), max(0, oy - 20), min(960, ox + round(w * k) + 30), min(540, oy + round(h * k) + 20))
    grid([label(s.crop(box), f"t{st:g}") for s, st in zip(sc, starts)], 6, rev / "scene_sheet.png")
    webp(sc, ticks, rev / "scene.webp")
    webp([tile(f, (88, 112, 54)) for f in frames], ticks, rev / "big.webp")
    print((rev / "check.txt").read_text())
    print("wrote", rev)


def main():
    name = sys.argv[1]
    if sys.argv[2:] in (["top"], ["wave"]):
        return top_main(name, sys.argv[2])
    d, rev, frames, ticks = export(name)
    meta = json.loads((d / "meta.json").read_text())
    (rev / "check.txt").write_text(checks(frames, ticks))
    starts = [sum(ticks[:i]) for i in range(len(ticks))]
    pairs = []
    for f, s, t in zip(frames, starts, ticks):
        a, b = tile(f, SKY), tile(f, CAVE)
        p = Image.new("RGBA", (a.size[0] * 2, a.size[1]))
        p.paste(a, (0, 0))
        p.paste(b, (a.size[0], 0))
        pairs.append(label(p, f"t{s:g} +{t:g}"))
    grid(pairs, 4, rev / "sheet.png")
    sc = scene_frames(frames, meta)
    k = BLOCK_PX / meta["px_per_block"]
    ax, ay = meta["anchor"]
    w, h = frames[0].size
    left = max(0, round(TNT_BOTTOM[0] - ax * k) - 40)
    top = max(0, round(TNT_BOTTOM[1] - ay * k) - 20)
    right = min(960, round(TNT_BOTTOM[0] + (w - ax) * k) + 40)
    box = (left, top, right, min(540 + PAD, max(TNT_BOTTOM[1] + 90, round(TNT_BOTTOM[1] + (h - ay) * k) + 20)))
    crops = [label(s.crop(box), f"t{st:g}") for s, st in zip(sc, starts)]
    grid(crops, 5, rev / "scene_sheet.png")
    webp(sc, ticks, rev / "scene.webp")
    webp([tile(f, SKY) for f in frames], ticks, rev / "big.webp")
    print((rev / "check.txt").read_text())
    print("wrote", rev)


if __name__ == "__main__":
    main()
