"""Dragonite stands ready for Dragon Breath while the trainer holds G.

    python tools/blender/dragonite_hold.py [folder for review pictures]
"""
import json
import math
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).parent))
from charge_rig import FULL, OUT, WAIT, fold, hold, lowest, release
from pokemon import FPS, Pokemon, curves, thin
from mathutils import Vector

ROOT = Path(__file__).resolve().parents[2]
JAR = ROOT / "local/cobblemon.jar"
CLIP = ROOT / "src/main/resources/assets/companions/bedrock/animations/companions_dragonite.animation.json"

TURNS = {
    "torso": ((4, 0, 0), 0.00, (0.5, 0, 0.5)),
    "chest": ((10, 0, 0), 0.04, (0.8, 0, 0.5)),
    "chest2": ((8, 0, 0), 0.09, (0.8, 0, 0.5)),
    "neck": ((8, 0, 0), 0.13, (1, 0, 0)),
    "head": ((9, 0, 0), 0.20, (0.8, 0, 0)),
    "arm_left": ((0, 28, 16), 0.10, (0, 3, 2)),
    "arm_left2": ((0, 17, 5), 0.17, (0, 2, 1)),
    "arm_right": ((0, -28, -16), 0.13, (0, -3, -2)),
    "arm_right2": ((0, -17, -5), 0.20, (0, -2, -1)),
    "wing_left": ((0, 15, 8), 0.19, (0, 7, 2)),
    "wing_right": ((0, -15, -8), 0.23, (0, -7, -2)),
    "antenna_left": ((8, 5, 4), 0.30, (1, 0, 2)),
    "antenna_left2": ((4, 4, 5), 0.38, (1, 0, 3)),
    "antenna_right": ((8, -5, -4), 0.32, (1, 0, -2)),
    "antenna_right2": ((4, -4, -5), 0.40, (1, 0, -3)),
    "tail1": ((-6, 0, 0), 0.08, (1, 0, 1)),
    "tail2": ((-5, 0, 0), 0.17, (1, 0, 2)),
    "tail3": ((-4, 0, 0), 0.26, (1, 0, 2)),
    "tail4": ((-3, 0, 0), 0.35, (1, 0, 3)),
    "tail5": ((-2, 0, 0), 0.44, (1, 0, 4)),
}
MOVES = {"body": ((0, 0, 0.10), 0.0)}
PLANTS = (
    ("foot_left", ("leg_left", "leg_left2", "leg_left3"), (0, 0, 0), True),
    ("foot_right", ("leg_right", "leg_right2", "leg_right3"), (0, 0, 0), True),
)
VIEWS = {
    "side": ((11, 8, 6.5), (0, 0, 1.65)),
    "rear": ((4, -11, 6), (0, 0, 1.65)),
    "above": ((0, -0.5, 15), (0, 0, 1.65)),
}
SCALE_PEAKS = {
    "torso": (1.035, 1.0, 1.035),
    "chest": (1.075, 1.025, 1.075),
    "chest2": (1.045, 1.0, 1.045),
}


def model():
    p = Pokemon(JAR, "0149_dragonite", "ground_idle")
    p.bones["mouth_open"].scale = (0, 0, 0)
    p.bones["mouth_closed"].scale = (0, 0, 0)
    return p


def smooth(u):
    u = max(0.0, min(1.0, u))
    return u * u * (3 - 2 * u)


def key_scales(p, mode):
    """Animate the mouth and swelling chest in Blender so their scale exports on the 20-tick pose curve."""
    frames = round((WAIT if mode == "hold" else OUT) * FPS)
    for frame in range(frames + 1):
        t = frame / FPS
        if mode == "hold":
            power = smooth(t / 1.6)
            breath = 0.006 * math.sin(t * 3.2) if FULL <= t < WAIT - 0.1 else 0.0
            mouth = 1.01 * power
        else:
            power = 1.0 - smooth(t / OUT)
            breath = 0.0
            mouth = 1.01 * power
        tracks = {"mouth_open": (mouth,) * 3, "mouth_closed": (0.0, 0.0, 0.0)}
        for name, peak in SCALE_PEAKS.items():
            tracks[name] = tuple(1.0 + (value - 1.0) * power + breath for value in peak)
        for name, scale in tracks.items():
            bone = p.bones[name]
            bone.scale = scale
            bone.keyframe_insert(data_path="scale", frame=frame)
            for curve in curves(bone):
                if curve.data_path == "scale":
                    for point in curve.keyframe_points:
                        if abs(point.co.x - frame) < 1e-3:
                            point.interpolation = "LINEAR"


def export_scales(p, clip_name, seconds):
    """Serialize evaluated Blender scale curves at the game's 20 ticks per second."""
    data = json.loads(CLIP.read_text())
    bones = data["animations"][clip_name]["bones"]
    for name in ("mouth_open", "mouth_closed", *SCALE_PEAKS):
        samples = {}
        for frame in range(round(seconds * FPS) + 1):
            p.scene.frame_set(frame)
            stamp = f"{frame / FPS:g}" if frame % FPS else f"{frame // FPS}.0"
            samples[stamp] = [round(value, 3) for value in p.bones[name].scale]
        bones.setdefault(name, {})["scale"] = thin(samples, 0.001)
    CLIP.write_text(json.dumps(data, indent=1) + "\n")


def floor():
    import bpy
    bpy.ops.mesh.primitive_plane_add(size=80, location=(0, 0, 0))
    ground = bpy.context.object
    ground.name = "ground at z=0"
    material = bpy.data.materials.new("ground reference")
    material.diffuse_color = (0.32, 0.35, 0.38, 1)
    ground.data.materials.append(material)


def prepare(mode):
    p = fold(model())
    if mode == "hold":
        hold(p, TURNS, MOVES, PLANTS)
        seconds = WAIT
        name = "animation.companions_dragonite.hold"
    else:
        release(p, TURNS, MOVES, PLANTS)
        seconds = OUT
        name = "animation.companions_dragonite.release"
    key_scales(p, mode)
    p.write(CLIP, name)
    export_scales(p, name, seconds)
    frames = (0, 20, 40, 100) if mode == "hold" else (0, 3, 7)
    print(mode, "floor", [f"{lowest(p, frame)[0]:.3f} {lowest(p, frame)[1]}" for frame in frames])
    return p


def render(p, folder, view, frame, file):
    eye, look = VIEWS[view]
    camera = p.scene.camera
    camera.location = eye
    camera.rotation_euler = (Vector(look) - Vector(eye)).to_track_quat("-Z", "Y").to_euler()
    p.shoot(frame, str(folder / file))


if __name__ == "__main__":
    out = Path(sys.argv[1]) if len(sys.argv) > 1 else None
    p = prepare("hold")
    rel = None
    if out:
        out.mkdir(parents=True, exist_ok=True)
        p.stage(width=500, height=420)
        p.scene.camera.data.lens = 48
        p.scene.cycles.samples = 12
        floor()
        for frame, label in ((0, "before"), (20, "half"), (40, "full"), (86, "later")):
            render(p, out, "side", frame, f"dragonite_side_{label}.png")
        render(p, out, "rear", 40, "dragonite_rear_full.png")
        render(p, out, "above", 40, "dragonite_above_full.png")
    rel = prepare("release")
    print("Wrote Dragonite hold and release to", CLIP.relative_to(ROOT))
    if out:
        rel.stage(width=500, height=420)
        rel.scene.camera.data.lens = 48
        rel.scene.cycles.samples = 12
        floor()
        render(rel, out, "side", 7, "dragonite_release.png")
