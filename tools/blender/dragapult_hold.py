"""Dragapult braces its long ghost body for a Dragon Breath charge.

Run with Blender's Python:
    blender -b --python tools/blender/dragapult_hold.py -- docs/experiments/dragapult-hold
"""
import subprocess
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).parent))
import charge_rig
from pokemon import Pokemon

ROOT = Path(__file__).resolve().parents[2]
CLIP = ROOT / "src/main/resources/assets/companions/bedrock/animations/companions_dragapult.animation.json"
MODEL = ROOT / "local/cobblemon.jar"
WAIT, FULL, OUT = 5.6, 2.0, 0.35

# Whole-model turns keep Dragapult's long body, jaw and two arms in one pose.
TURNS = {
    "torso": ((11, 0, 0), 0.00, (1.2, 0.0, 0.0)),
    "torso2": ((-6, 0, 0), 0.05, (0.8, 0.0, 0.0)),
    "neck": ((24, 0, 0), 0.08, (1.6, 0.0, 0.0)),
    "head": ((-19, 0, 0), 0.12, (0.55, 0.0, 0.0)),
    "arm_left": ((0, 38, 24), 0.12, (1.6, 0.0, 0.0)),
    "arm_left2": ((-12, 16, 20), 0.18, (0.9, 0.0, 0.0)),
    "hand_left": ((12, 0, 14), 0.22, (0.5, 0.0, 0.0)),
    "arm_right": ((0, -38, -24), 0.14, (0.0, 1.3, 0.0)),
    "arm_right2": ((-12, -16, -20), 0.20, (0.0, 0.9, 0.0)),
    "hand_right": ((12, 0, -14), 0.24, (0.0, 0.5, 0.0)),
    "tail": ((160, 0, 0), 0.10, (2.5, 0.0, 0.0)),
    "tail2": ((135, 0, 0), 0.18, (0.0, 3.5, 0.0)),
    "tail3": ((110, 0, 0), 0.26, (0.0, 5.0, 0.0)),
    "tail4": ((85, 0, 0), 0.34, (0.0, 5.5, 0.0)),
    "tail5": ((60, 0, 0), 0.42, (0.0, 5.0, 0.0)),
    "tail6": ((35, 0, 0), 0.50, (0.0, 4.0, 0.0)),
}
MOVES = {
    "body": ((0, 0, -0.10), 0.00),
    "neck": ((0, -0.28, 0.04), 0.09),
}
TAIL_FLOAT = (0, 0.8, 0)  # A sub-pixel lift keeps the tail joint clear while the rig eases through its opening dip.
PLANTS = (
    ("hand_left", ("arm_left", "arm_left2", "hand_left"), (0.25, -0.12, 0.0), False),
    ("hand_right", ("arm_right", "arm_right2", "hand_right"), (-0.25, -0.12, 0.0), False),
)


def model(seconds):
    p = Pokemon(MODEL, "0887_dragapult", "ground_idle")
    p.seconds = seconds
    return charge_rig.fold(p)


def hold():
    p = charge_rig.hold(model(WAIT), TURNS, MOVES, PLANTS)
    p.key("tail", 0, move=TAIL_FLOAT)
    p.key("tail", WAIT, move=TAIL_FLOAT)
    return p


def release():
    p = charge_rig.release(model(OUT), TURNS, MOVES, PLANTS)
    p.key("tail", 0, move=TAIL_FLOAT)
    p.key("tail", OUT, move=(0, 0, 0))
    return p


def write_clips():
    release().write(CLIP, "animation.companions_dragapult.release")
    hold().write(CLIP, "animation.companions_dragapult.hold")


def floor_scan():
    for label, make, frames in (("hold", hold, round(WAIT * 20)), ("release", release, round(OUT * 20))):
        p = make()
        low, at, bone = float("inf"), 0, ""
        for frame in range(frames + 1):
            z, name = charge_rig.lowest(p, frame)
            if z < low:
                low, at, bone = z, frame, name
        print(f"FLOOR {label}: min_z={low:.5f} at {at / 20:.2f}s on {bone}; plane=0")


def add_floor(p):
    import bpy

    mesh = bpy.data.meshes.new("review ground")
    mesh.from_pydata([(-16, -16, 0), (16, -16, 0), (16, 16, 0), (-16, 16, 0)], [], [(0, 1, 2, 3)])
    floor = bpy.data.objects.new("review ground", mesh)
    p.scene.collection.objects.link(floor)
    material = bpy.data.materials.new("review ground material")
    material.diffuse_color = (0.12, 0.15, 0.20, 1)
    floor.data.materials.append(material)


def render_panel(path, make, frame, camera):
    p = make()
    p.stage(eye=camera[0], look=camera[1], width=400, height=320)
    p.scene.cycles.samples = 12
    add_floor(p)
    p.shoot(frame, str(path))


def render_sheet(out):
    out.mkdir(parents=True, exist_ok=True)
    side = ((-10, 8, 5.0), (0, 0, 1.5))
    behind_high = ((5, -13, 9), (0, 0, 1.6))
    views = (
        ("before", lambda: model(WAIT), 0, side),
        ("half", hold, 20, side),
        ("full", hold, 40, side),
        ("release", release, 3.5, side),
        ("later", hold, 80, side),
        ("full-behind-high", hold, 40, behind_high),
    )
    for label, make, frame, camera in views:
        render_panel(out / f"dragapult_{label}.png", make, frame, camera)
    labels = {
        "before": "BEFORE", "half": "HALF · 1 S", "full": "FULL · 2 S",
        "release": "RELEASE", "later": "HOLD · 4 S", "full-behind-high": "FULL · BEHIND + ABOVE",
    }
    args = ["montage"]
    for label, _, _, _ in views:
        args.extend(("-label", labels[label], str(out / f"dragapult_{label}.png")))
    args.extend(("-font", "DejaVu-Sans", "-pointsize", "16", "-geometry", "400x320+6+6", "-tile", "3x", "-quality", "85", str(out / "dragapult-hold-review.jpg")))
    subprocess.run(args, check=True)
    print("SHEET", out / "dragapult-hold-review.jpg", (out / "dragapult-hold-review.jpg").stat().st_size)


if __name__ == "__main__":
    write_clips()
    floor_scan()
    if len(sys.argv) > 1:
        render_sheet(Path(sys.argv[-1]))
