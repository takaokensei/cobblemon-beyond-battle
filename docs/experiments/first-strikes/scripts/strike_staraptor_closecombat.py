"""Staraptor uses Close Combat: it beats its wings hard, launches off the ground, and strikes claws-first.

    ~/bpy/bin/python tools/blender/strike_staraptor_closecombat.py [folder for preview pictures]
"""
import json
import math
import shutil
import subprocess
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).parent))
import bpy
from mathutils import Vector
from charge_rig import Strike, fold, smooth
from pokemon import FPS, Pokemon

ROOT = Path(__file__).resolve().parents[2]
JAR = ROOT / "local/cobblemon.jar"
CLIP = ROOT / "src/main/resources/assets/companions/bedrock/animations/companions_staraptor.animation.json"
IMPACT = 1.43
SECONDS = math.ceil(round(IMPACT + 0.9, 2) * FPS) / FPS

# bone: (turn while it gathers, turn at the hit). x pitches up, y rolls, z yaws to the left. The model faces +y.
# Left wing (-x): +y rolls UP, +z yaws BACK. Right wing (+x): -y rolls UP, -z yaws BACK.
TURNS = {
    "torso": ((-22, 0, -8), (32, 0, 8)),
    "chest": ((-10, 0, -4), (10, 0, 6)),
    "neck": ((24, 0, 8), (-30, 0, -8)),
    "head": ((14, 0, 4), (-18, 0, -6)),
    "jaw": ((-12, 0, 0), (-36, 0, 0)),
    "hair": ((-12, 0, 0), (28, 0, 0)),
    "hair2": ((-10, 0, 0), (22, 0, 0)),
    "tail": ((28, 0, 0), (-30, 0, 0)),
    "tail_feathers": ((20, 0, 0), (-22, 0, 0)),
    "tail_feathers2": ((14, 0, 0), (-16, 0, 0)),
    # Gather: open wings sweep HIGH UP and BACK for a huge windup.
    # Hit: power downstroke sweeps wings WIDE OUT and BACK (clearing the floor) to propel the claw strike.
    "wing_open_left": ((12, 54, 24), (-22, 10, 36)),
    "wing_open_left2": ((6, 18, 10), (-6, 4, 14)),
    "wing_open_left3": ((4, 14, 8), (-4, 2, 10)),
    "wing_open_left4": ((2, 10, 6), (0, 0, 6)),
    "wing_open_right": ((12, -54, -24), (-22, -10, -36)),
    "wing_open_right2": ((6, -18, -10), (-6, -4, -14)),
    "wing_open_right3": ((4, -14, -8), (-4, -2, -10)),
    "wing_open_right4": ((2, -10, -6), (0, 0, -6)),
    # Flare closed wings slightly during the brief open/close swap.
    "wing_closed_left": ((-10, 18, 12), (-14, -14, 18)),
    "wing_closed_right": ((-10, -18, -12), (-14, 14, -18)),
    # Swing the legs forward on impact so both sets of yellow claws lead the strike.
    "legs": ((0, 0, 0), (54, 0, 0)),
    "foot_right": ((-14, 0, 0), (36, 0, 0)),
    "foot_left": ((-14, 0, 0), (28, 0, 0)),
    "toe_middle_left": ((0, 0, 0), (28, 0, 0)),
    "toe_middle_right": ((0, 0, 0), (30, 0, 0)),
    "toe_inner_left": ((0, 0, 0), (24, 0, -16)),
    "toe_inner_right": ((0, 0, 0), (26, 0, 16)),
    "toe_outer_left": ((0, 0, 0), (24, 0, 16)),
    "toe_outer_right": ((0, 0, 0), (26, 0, -16)),
    "toe_back_left": ((0, 0, 0), (-26, 0, 0)),
    "toe_back_right": ((0, 0, 0), (-28, 0, 0)),
}

# Gather: coil back without sinking into the floor. Hit: launch forward and high off the ground.
MOVES = {
    "body": ((0, -0.34, 0.04), (0, 0.65, 1.05)),
}

# Feet stay planted cleanly above z=0 in gather, then thrust staggered forward claws-first on the hit.
REACHES = [
    ("foot_right", ["thigh_right", "leg_right", "leg_right2"], ((0.0, 0.0, 0.12), (-0.14, 2.02, 1.40)), False),
    ("foot_left", ["thigh_left", "leg_left", "leg_left2"], ((0.0, 0.0, 0.12), (0.16, 1.62, 1.08)), False),
]

VIEWS = {
    "side": ((9.8, 2.5, 3.3), (0.0, 0.25, 1.65)),
    "behind": ((-6.5, -9.5, 6.2), (0.0, 0.2, 1.6)),
}


def wing_open_weight(t):
    """0 at both idle ends, 1 during the wingbeat gather and talon strike."""
    return smooth((t - 0.05) / 0.20) * smooth((SECONDS - 0.05 - t) / 0.25)


def apply_wings(p, frame):
    opened = wing_open_weight(frame / FPS)
    closed = 1.0 - opened
    p.bones["wings_open"].scale = (opened, opened, opened)
    p.bones["wings_closed"].scale = (closed, closed, closed)
    bpy.context.view_layer.update()


def inject_wing_scales():
    data = json.loads(CLIP.read_text(encoding="utf8"))
    bones = data["animations"]["animation.companions_staraptor.closecombat"]["bones"]
    frames = round(SECONDS * FPS)
    for bone in ("wings_open", "wings_closed"):
        samples = {}
        for f in range(frames + 1):
            t = f / FPS
            opened = wing_open_weight(t)
            scale = opened if bone == "wings_open" else 1.0 - opened
            stamp = f"{t:g}" if f % FPS else f"{f // FPS}.0"
            samples[stamp] = [round(scale, 4)] * 3
        bones.setdefault(bone, {})["scale"] = samples
    CLIP.write_text(json.dumps(data, indent=1) + "\n", encoding="utf8")


def make_sheet(names, cols, dst):
    if shutil.which("montage"):
        res = subprocess.run(
            ["montage", *names, "-geometry", "300x300+4+4", "-tile", f"{cols}x", "-quality", "85", str(dst)],
            check=False,
        )
        if res.returncode == 0 and dst.exists():
            return
    subprocess.run(
        [
            "python3",
            "-c",
            (
                "import sys; from PIL import Image; "
                "cols = int(sys.argv[1]); dst = sys.argv[2]; paths = sys.argv[3:]; "
                "imgs = [Image.open(p).convert('RGB') for p in paths]; "
                "w, h = imgs[0].size; pad = 4; rows = (len(imgs) + cols - 1) // cols; "
                "sheet = Image.new('RGB', (cols * (w + pad) + pad, rows * (h + pad) + pad), (30, 30, 34)); "
                "[sheet.paste(im, (pad + (i % cols) * (w + pad), pad + (i // cols) * (h + pad))) for i, im in enumerate(imgs)]; "
                "sheet.save(dst, quality=85)"
            ),
            str(cols),
            str(dst),
            *names,
        ],
        check=True,
    )


def main():
    out = Path(sys.argv[1]) if len(sys.argv) > 1 else None
    p = fold(Pokemon(JAR, "0398_staraptor", "ground_idle", model="staraptor_male"))
    Strike(p, TURNS, MOVES, REACHES).write_strike(IMPACT, SECONDS).write(
        CLIP, "animation.companions_staraptor.closecombat"
    )
    inject_wing_scales()

    marks = [0, 0.3 * IMPACT, IMPACT - 0.2, IMPACT, IMPACT + 0.2, SECONDS]
    frames = [round(t * FPS) for t in marks]

    def lowest_with_wings(f):
        p.pose(f)
        apply_wings(p, f)
        return min(
            ((o.matrix_world @ v.co).z, o.parent.name)
            for o in p.scene.objects
            if o.type == "MESH" and all(abs(s) > 1e-4 for s in o.matrix_world.to_scale())
            for v in o.data.vertices
        )

    def corners_with_wings(f):
        p.pose(f)
        apply_wings(p, f)
        return [o.matrix_world @ v.co for o in p.scene.objects if o.type == "MESH" for v in o.data.vertices]

    print("strike floor", [f"{z:.3f} {bone}" for z, bone in (lowest_with_wings(f) for f in frames)])
    idle, gathered, blow = (corners_with_wings(frames[i]) for i in (0, 2, 3))
    size = max(max(v[i] for v in idle) - min(v[i] for v in idle) for i in range(3))
    for name, pose, least in (("gather", gathered, 0.12), ("hit", blow, 0.16)):
        part = sum((a - b).length for a, b in zip(idle, pose)) / len(idle) / size
        print(
            f"strike {name} moves the body {100 * part:.0f}% of its size",
            "" if part >= least else f"TOO WEAK, it needs {100 * least:.0f}%",
        )

    if not out:
        return
    out.mkdir(parents=True, exist_ok=True)
    p.stage(width=300, height=300)
    p.scene.cycles.samples = 8
    names = []
    for view, (eye, look) in VIEWS.items():
        p.scene.camera.location = eye
        p.scene.camera.rotation_euler = (Vector(look) - Vector(eye)).to_track_quat("-Z", "Y").to_euler()
        for i, frame in enumerate(frames):
            path = str(out / f"staraptor_closecombat_{view}_{i}.png")
            p.pose(frame)
            apply_wings(p, frame)
            p.scene.render.filepath = path
            bpy.ops.render.render(write_still=True)
            names.append(path)
    make_sheet(names, len(frames), out / "strike_staraptor_closecombat.jpg")


if __name__ == "__main__":
    main()
