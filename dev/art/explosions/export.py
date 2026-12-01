#!/usr/bin/env python3
"""Exports the explosion styles from their .aseprite files into the mod: usage export.py [name ...] (default: all).

For each style writes src/main/resources/assets/havingablast/textures/fx/style_<name>.png (frames in a grid, at most
1024 px wide) and style_<name>.json, read by client/Styles.java:
  w, h       frame size in px      cols   frames per grid row      ticks  each frame's hold in ticks (0.5 = two frames a tick)
  anchor     the pixel on the ground at the blast centre (meta.json)   ppb   px per block at TNT size (meta.json)
  glow       ticks drawn full bright before fading into the light of the place (fire glows, dust and smoke don't)
  top        the highest row any frame draws (under a low ceiling the effect shrinks until that row fits)
and, from <name>/top.aseprite if there is one (the same frames seen from straight above, drawn when the camera looks
down on the blast): style_<name>_top.png and "above": w, h, cols, anchor (meta.json "top_anchor", the blast centre) and
lift (per frame, px above the ground, measured from the side frame).
From <name>/wave.aseprite if there is one (a shockwave seen from above, laid flat on the ground, its own frames and
timing): style_<name>_wave.png and "wave": w, h, cols, ticks, anchor (meta.json "wave_anchor", the blast centre) and
reach (per frame, px from the centre to the farthest drawn pixel: the wave stops short of the camera).
<name>/puff.aseprite (one dust puff's life, a frame per stage, several sizes side by side in square cells) gives the
puffs that roll along the wave's front: style_<name>_puff.png and "puff": w, h (one cell), variants, cols, stages.
"""
import json
import subprocess
import sys
import tempfile
from pathlib import Path

from PIL import Image

HERE = Path(__file__).resolve().parent
OUT = HERE.parents[2] / "src/main/resources/assets/havingablast/textures/fx"
ASE = "/home/emppu/.local/share/Steam/steamapps/common/Aseprite/aseprite"
GLOW = {"halo": 6}
# played this many times slower than drawn (halo: user 2026-11-30, "feels faster than the classic"); client/Styles'
# puff timings (PUFFS_GONE, FLAT_FROM_*, born and life) follow it by hand
SLOW = {"halo": 1.25}


def sheet_frames(img, w, h, cols, n):
    return [img.crop(((i % cols) * w, (i // cols) * h, (i % cols) * w + w, (i // cols) * h + h)) for i in range(n)]


def grid(src):
    """The frames of an .aseprite as (grid image with binary alpha, w, h, cols, frame images, hold ticks)."""
    with tempfile.TemporaryDirectory() as tmp:
        strip, data = Path(tmp) / "s.png", Path(tmp) / "s.json"
        subprocess.run([ASE, "-b", str(src), "--sheet", str(strip), "--sheet-type", "horizontal", "--data", str(data),
                        "--format", "json-array"], check=True, capture_output=True)
        js = json.loads(data.read_text())
        sheet = Image.open(strip).convert("RGBA")
    frames = js["frames"]
    w, h = frames[0]["frame"]["w"], frames[0]["frame"]["h"]
    cols = max(1, min(len(frames), 1024 // w))
    rows = (len(frames) + cols - 1) // cols
    out = Image.new("RGBA", (cols * w, rows * h))
    for i, f in enumerate(frames):
        r = f["frame"]
        out.paste(sheet.crop((r["x"], r["y"], r["x"] + w, r["y"] + h)), ((i % cols) * w, (i // cols) * h))
    px = out.load()
    for y in range(out.size[1]):
        for x in range(out.size[0]):
            if px[x, y][3] < 128:
                px[x, y] = (0, 0, 0, 0)
            elif px[x, y][3] < 255:
                px[x, y] = px[x, y][:3] + (255,)
    return out, w, h, cols, sheet_frames(out, w, h, cols, len(frames)), [f["duration"] / 50 for f in frames]


def lifts(frames, ay):
    """How high (side-art px above the ground) the middle of each side frame sits: the height of the top view."""
    raw, last = [], 0.0
    for f in frames:
        box = f.getbbox()
        if box:
            last = max(4.0, ay - (box[1] + box[3]) / 2)
        raw.append(last)
    return [round(sum(raw[max(0, i - 2):i + 3]) / len(raw[max(0, i - 2):i + 3]), 2) for i in range(len(raw))]


def export(name):
    meta = json.loads((HERE / name / "meta.json").read_text())
    out, w, h, cols, frames, ticks = grid(HERE / name / f"{name}.aseprite")
    top = min((f.getbbox() or (0, h, 0, h))[1] for f in frames)
    OUT.mkdir(parents=True, exist_ok=True)
    out.save(OUT / f"style_{name}.png")
    slow = SLOW.get(name, 1)
    info = {"w": w, "h": h, "cols": cols, "ticks": [t * slow for t in ticks], "anchor": meta["anchor"],
            "ppb": meta["px_per_block"], "glow": GLOW.get(name, 0) * slow, "top": top}
    src = HERE / name / "top.aseprite"
    if src.exists():
        tout, tw, th, tcols, tframes, tticks = grid(src)
        if tticks != ticks:
            raise SystemExit(f"{name}: top.aseprite has {len(tticks)} frames {sum(tticks)} ticks, side has {len(ticks)}")
        tout.save(OUT / f"style_{name}_top.png")
        info["above"] = {"w": tw, "h": th, "cols": tcols, "anchor": meta["top_anchor"],
                         "lift": lifts(frames, meta["anchor"][1])}
    src = HERE / name / "wave.aseprite"
    if src.exists():
        wout, ww, wh, wcols, wframes, wticks = grid(src)
        cx, cy = meta["wave_anchor"]
        reach = []
        for f in wframes:
            px = f.load()
            reach.append(round(max((((x + 0.5 - cx) ** 2 + (y + 0.5 - cy) ** 2) ** 0.5
                                    for y in range(wh) for x in range(ww) if px[x, y][3]), default=0), 1))
        wout.save(OUT / f"style_{name}_wave.png")
        info["wave"] = {"w": ww, "h": wh, "cols": wcols, "ticks": [t * slow for t in wticks], "anchor": [cx, cy], "reach": reach}
    src = HERE / name / "puff.aseprite"
    if src.exists():
        pout, pw, ph, pcols, pframes, _ = grid(src)
        pout.save(OUT / f"style_{name}_puff.png")
        info["puff"] = {"w": ph, "h": ph, "variants": pw // ph, "cols": pcols, "stages": len(pframes)}
    (OUT / f"style_{name}.json").write_text(json.dumps(info) + "\n")
    print(f"{name}: {len(frames)} frames, {sum(info['ticks'])} ticks, {out.size[0]}x{out.size[1]}" + "".join(f", {k}" for k in ("above", "wave", "puff") if k in info))


def main():
    names = sys.argv[1:] or [d.name for d in sorted(HERE.iterdir()) if (d / f"{d.name}.aseprite").exists()]
    for n in names:
        export(n)


if __name__ == "__main__":
    main()
