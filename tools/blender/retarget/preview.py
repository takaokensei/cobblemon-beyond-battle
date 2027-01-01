"""Look at a shared motion on many bodies. Needs g++ and ffmpeg.

python preview.py companions_bite.animation.json build/look mightyena gyarados snorlax

Writes look.png, one row per species and seven moments per row, and look.mp4, all of them together at normal speed and
then three times slower. Add --at 0,14,19,21,24,30,42 to choose the ticks and --front to look from the front.
"""
import argparse
import ctypes
import json
import math
import subprocess
import tempfile
from pathlib import Path

import numpy as np
from bite import ART, FPS, HERE, Vector, learners, load

SIZE = 260
SKY = np.array((200, 212, 232))


def shader(folder):
    out = Path(folder)/"shade.so"
    subprocess.run(["g++", "-O2", "-shared", "-fPIC", "-o", out, HERE/"shade.cpp"], check=True)
    shade = ctypes.CDLL(str(out)).shade
    shade.argtypes = [ctypes.c_int, ctypes.c_void_p, ctypes.c_int, ctypes.c_void_p, ctypes.c_int, ctypes.c_int, ctypes.c_void_p]
    return shade


def draw(shade, rig, clip, view):
    """Every tick of the clip, as the exported keys play it."""
    p = rig.p
    image = p.material.node_tree.nodes["Image Texture"].image
    texture = np.array(image.pixels[:], dtype=np.float32)
    cubes = []
    for o in p.scene.objects:
        if o.type != "MESH" or any(not any(p.bones[n].scale) for n in rig.path(o.parent.name)):
            continue
        cubes.append((o.parent.name, np.array([tuple(Vector(o.data.vertices[l.vertex_index].co)/16) for l in o.data.loops]),
                      np.array([tuple(u.uv) for u in o.data.uv_layers.active.data], dtype=np.float32)))
    camera = np.array(Vector(view).to_track_quat("Z", "Y").to_matrix().transposed())
    frames = []
    for t in range(round(clip["animation_length"]*FPS)+1):
        state = rig.playback(clip["bones"], t/FPS)
        frames.append(np.concatenate([np.column_stack(((c @ np.array(state[n][0]).T + np.array(state[n][1])) @ camera.T, uv))
                                      for n, c, uv in cubes]))
    points = np.concatenate(frames)[:, :2]
    low, high = points.min(0), points.max(0)
    scale, middle = SIZE*.93/max(high-low), (low+high)/2
    out = []
    for v in frames:
        v[:, :2] = (v[:, :2]-middle)*[scale, -scale]+SIZE/2
        v[:, 2] *= scale
        v = np.ascontiguousarray(v, dtype=np.float32)
        picture = np.zeros((SIZE, SIZE, 4), dtype=np.uint8)
        shade(SIZE, picture.ctypes.data, len(v)//4, v.ctypes.data, *image.size, texture.ctypes.data)
        alpha = picture[..., 3:]/255
        out.append((picture[..., :3]*alpha+SKY*(1-alpha)).astype(np.uint8))
    return out


def encode(frames, out, *options):
    h, w, _ = frames[0].shape
    subprocess.run(["ffmpeg", "-v", "error", "-y", "-f", "rawvideo", "-pix_fmt", "rgb24", "-s", f"{w}x{h}", "-r", str(FPS),
                    "-i", "-", *options, str(out)], input=b"".join(f.tobytes() for f in frames), check=True)


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("clips", help="Name of the animation file of the mod")
    parser.add_argument("out", type=Path, help="Path without extension")
    parser.add_argument("species", nargs="+")
    parser.add_argument("--at", default="")
    parser.add_argument("--front", action="store_true")
    args = parser.parse_args()
    clips = json.loads((ART/args.clips).read_text())["animations"]
    prefix = "animation."+args.clips.split(".")[0]+"."
    rows = {row[0]: row for row in learners(None, None)}
    with tempfile.TemporaryDirectory() as folder:
        shade = shader(folder)
        films = []
        for name in args.species:
            _, models_folder, models, family, _ = rows[name.split("_")[0]]
            films.append(draw(shade, load(models_folder, models[0], family), clips[prefix+name], (.45, 1, .25) if args.front else (1, .42, .2)))
    last = max(map(len, films))-1
    at = [int(x) for x in args.at.split(",")] if args.at else [round(last*i/6) for i in range(7)]
    args.out.parent.mkdir(parents=True, exist_ok=True)
    sheet = np.concatenate([np.concatenate([f[min(t, len(f)-1)] for t in at], 1) for f in films])
    encode([sheet], args.out.with_suffix(".png"), "-frames:v", "1")
    wide = math.ceil(math.sqrt(len(films)))
    blank = np.broadcast_to(SKY.astype(np.uint8), (SIZE, SIZE, 3))
    grid = []
    for t in range(last+1):
        cells = [f[min(t, len(f)-1)] for f in films]
        cells += [blank]*(-len(cells) % wide)
        grid.append(np.concatenate([np.concatenate(cells[i:i+wide], 1) for i in range(0, len(cells), wide)]))
    encode(grid*2+[g for g in grid for _ in range(3)], args.out.with_suffix(".mp4"), "-c:v", "libx264", "-crf", "22", "-pix_fmt", "yuv420p")
    print("rows:", *args.species, "| ticks:", *at)


if __name__ == "__main__":
    main()
