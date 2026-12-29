"""Jolteon coils like a sprinter and prickles with static while the trainer holds G.

    python tools/blender/jolteon_hold.py [folder for preview pictures]

The full crouch and chest swell arrive at 2 seconds. Release unwinds that exact pose over 0.35 seconds.
"""
import json
import math
import sys
from pathlib import Path
import bpy
sys.path.insert(0, str(Path(__file__).parent))
from pokemon import Pokemon, thin

ROOT = Path(__file__).resolve().parents[2]
CLIP = ROOT / "src/main/resources/assets/companions/bedrock/animations/companions_jolteon.animation.json"
IN, FULL, OUT = 0.35, 2.0, 0.35
WAIT = 5.6
FPS = 20
BODY_LIFT = 3.2
FOOT_CLEARANCE = 1.5
GROUND_CLEARANCE = 0.04

# bone: (full pose, maximum shiver in degrees, arrival delay, shiver frequency, channel)
# Jolteon's forward direction is -Z. Positive X on the spine lowers the muzzle and lifts the haunches.
POSES = {
    "body": ((12, 0, 0), 0.9, 0.00, 5.1, "turn"),
    "torso": ((7, 0, 0), 1.1, 0.04, 5.8, "turn"),
    "torso2": ((5, 0, 0), 1.3, 0.08, 6.4, "turn"),
    "torso3": ((9, 0, 0), 1.5, 0.11, 7.0, "turn"),
    "neck": ((-12, 0, 0), 1.6, 0.14, 7.6, "turn"),
    "head": ((-5, 0, 0), 1.8, 0.17, 8.1, "turn"),
    "hair": ((-16, 0, 0), 2.4, 0.20, 8.8, "turn"),
    "frill_main": ((-8, 0, 0), 1.8, 0.15, 7.8, "turn"),
    "frill_top": ((-14, 0, 0), 2.1, 0.18, 8.2, "turn"),
    "frill_bottom": ((7, 0, 0), 1.4, 0.19, 7.3, "turn"),
    "tail": ((17, 0, 0), 2.1, 0.14, 7.5, "turn"),
    "tail2": ((12, 0, 0), 2.4, 0.18, 8.2, "turn"),
    "tail_left": ((11, 0, -8), 2.2, 0.21, 8.6, "turn"),
    "tail_right": ((11, 0, 8), 2.2, 0.21, 8.9, "turn"),
}
for side, s in (("left", 1), ("right", -1)):
    POSES[f"ear_{side}"] = ((-78, 0, -22 * s), 3.6, 0.18, 8.5 + 0.2 * s, "turn")
    POSES[f"ear_scruff_{side}"] = ((-28, 0, -9 * s), 2.5, 0.23, 8.0 + 0.2 * s, "turn")
    POSES[f"front_leg_{side}"] = ((-10, 2 * s, -3 * s), 1.4, 0.24, 6.3 + 0.2 * s, "turn")
    POSES[f"elbow_{side}"] = ((12, 0, 0), 1.2, 0.30, 6.8 + 0.2 * s, "turn")
    POSES[f"frontpaw_{side}"] = ((0, 0, 1 * s), 0.9, 0.36, 7.4 + 0.2 * s, "turn")
    POSES[f"backleg_{side}"] = ((8, 2 * s, -3 * s), 1.1, 0.20, 5.7 + 0.2 * s, "turn")
    POSES[f"knee_{side}"] = ((-4, 0, 0), 0.9, 0.28, 6.1 + 0.2 * s, "turn")
    POSES[f"ankle_{side}"] = ((4, 0, 0), 0.7, 0.34, 6.6 + 0.2 * s, "turn")
    POSES[f"foot_{side}"] = ((0, 0, 1 * s), 0.7, 0.40, 7.1 + 0.2 * s, "turn")
SUPPORT = {"body": 1.0}
for side in ("left", "right"):
    # Keep each adjacent leg bone within its cube overlap while the body lifts.
    SUPPORT[f"front_leg_{side}"] = -0.22
    SUPPORT[f"elbow_{side}"] = -0.16
    SUPPORT[f"frontpaw_{side}"] = -0.07
    # Extend the rear shin into the planted paw after the haunch rises.
    SUPPORT[f"backleg_{side}"] = -0.50
    SUPPORT[f"knee_{side}"] = -0.39
    SUPPORT[f"ankle_{side}"] = -0.53
    SUPPORT[f"foot_{side}"] = -0.72

# Small chest expansion gives the charge a readable silhouette without scaling the feet into the floor.
CHEST_SWELL = {"torso": (0.035, 0.045, 0.045), "torso2": (0.075, 0.075, 0.10)}


def smooth(x):
    x = max(0.0, min(1.0, x))
    return x * x * (3.0 - 2.0 * x)


def model(seconds):
    p = Pokemon(ROOT / "local/cobblemon.jar", "0135_jolteon", "ground_idle")
    p.seconds = seconds
    missing = sorted(set(POSES) - set(p.bones))
    if missing:
        raise KeyError(f"Jolteon model is missing expected bones: {missing}")
    return p


def _scale_amount(t, release_clip=False):
    if release_clip:
        return 1.0 - smooth(t / OUT)
    return smooth(t / FULL)


def apply_scale(p, t, release_clip=False):
    amount = _scale_amount(t, release_clip)
    for name, delta in CHEST_SWELL.items():
        p.bones[name].scale = tuple(1.0 + v * amount for v in delta)
    p.scene.view_layers[0].update()


def hold():
    p = model(WAIT)
    ticks = round(WAIT * FPS)
    for n, (bone, (pose, shake, late, frequency, what)) in enumerate(POSES.items()):
        keys = {0.0: (0, 0, 0), 0.10 + late * 0.4: tuple(-0.10 * v for v in pose)}
        for frame in range(1, ticks):
            t = frame / FPS
            grow = smooth((t - IN - late) / (FULL - IN - late))
            breath = 1.0 + 0.055 * grow * math.sin(2 * math.pi * 1.7 * t + n * 0.31)
            amplitude = shake * (0.10 + 0.90 * grow)
            ramp = max(0.0, min(FULL - IN - late, t - IN - late))
            duration = FULL - IN - late
            if t <= FULL:
                cycles = 4.5 * t + (frequency - 4.5) * ramp * ramp / (2 * duration)
            else:
                cycles = 4.5 * FULL + (frequency - 4.5) * duration / 2 + frequency * (t - FULL)
            phase = 2 * math.pi * (cycles + n * 0.137)
            shiver = amplitude * math.sin(phase)
            keys[t] = (
                pose[0] * grow * breath + shiver,
                pose[1] * grow * breath + shiver * 0.44 * math.sin(phase * 0.73 + n),
                pose[2] * grow * breath + shiver * 0.36 * math.cos(phase * 0.81 - n),
            )
        keys[FULL] = pose
        keys[WAIT] = pose
        p.flow(bone, keys, 0, what)
    support = {0.0: (0, GROUND_CLEARANCE, 0)}
    for frame in range(1, ticks):
        t = frame / FPS
        rise = smooth((t - IN) / (FULL - IN))
        support[t] = (0, GROUND_CLEARANCE + BODY_LIFT * rise, 0)
    support[WAIT] = (0, GROUND_CLEARANCE + BODY_LIFT, 0)
    p.flow("body", support, 0, "move")
    for bone, fraction in SUPPORT.items():
        if bone == "body":
            continue
        keys = {0.0: (0, 0, 0)}
        for frame in range(1, ticks):
            rise = smooth((frame / FPS - IN) / (FULL - IN))
            clearance = FOOT_CLEARANCE if bone.startswith("foot_") else 0.12 if bone.startswith("frontpaw_") else 0.0
            keys[frame / FPS] = (0, (BODY_LIFT * fraction + clearance) * rise, 0)
        clearance = FOOT_CLEARANCE if bone.startswith("foot_") else 0.12 if bone.startswith("frontpaw_") else 0.0
        keys[WAIT] = (0, BODY_LIFT * fraction + clearance, 0)
        p.flow(bone, keys, 0, "move")
    return p


def release():
    p = model(OUT)
    for bone, (pose, _, _, _, what) in POSES.items():
        p.flow(bone, {0: pose, OUT: (0, 0, 0)}, 0, what)
    p.flow("body", {0: (0, BODY_LIFT + GROUND_CLEARANCE, 0), OUT: (0, GROUND_CLEARANCE, 0)}, 0, "move")
    for bone, fraction in SUPPORT.items():
        if bone != "body":
            clearance = FOOT_CLEARANCE if bone.startswith("foot_") else 0.12 if bone.startswith("frontpaw_") else 0.0
            p.flow(bone, {0: (0, BODY_LIFT * fraction + clearance, 0), OUT: (0, 0, 0)}, 0, "move")
    return p


def _inject_scales(clip_name, seconds, release_clip=False):
    data = json.loads(CLIP.read_text())
    bones = data["animations"][clip_name]["bones"]
    frames = round(seconds * FPS)
    for bone, delta in CHEST_SWELL.items():
        samples = {}
        for f in range(frames + 1):
            t = f / FPS
            stamp = f"{t:g}" if f % FPS else f"{f // FPS}.0"
            amount = _scale_amount(t, release_clip)
            samples[stamp] = [round(1.0 + v * amount, 3) for v in delta]
        reduced = thin(samples, 0.004)
        if not release_clip:
            reduced["2.0"] = samples["2.0"]
        bones.setdefault(bone, {})["scale"] = dict(sorted(reduced.items(), key=lambda item: float(item[0])))
    CLIP.write_text(json.dumps(data, indent=1) + "\n")


def lowest_z(p, frame, release_clip=False):
    p.pose(frame)
    apply_scale(p, frame / FPS, release_clip)
    p.scene.view_layers[0].update()
    return min((obj.matrix_world @ vertex.co).z for obj in p.scene.objects if obj.type == "MESH" for vertex in obj.data.vertices)


def shoot_scaled(p, frame, path, release_clip=False):
    p.pose(frame)
    apply_scale(p, frame / FPS, release_clip)
    p.scene.render.filepath = str(path)
    from bpy import ops
    ops.render.render(write_still=True)


def add_ground():
    bpy.ops.mesh.primitive_plane_add(size=20, location=(0, 0, 0))
    plane = bpy.context.object
    plane.name = "flat ground at y=0"
    mat = bpy.data.materials.new("ground")
    mat.diffuse_color = (0.34, 0.37, 0.40, 1)
    mat.use_nodes = True
    mat.node_tree.nodes["Principled BSDF"].inputs["Base Color"].default_value = (0.34, 0.37, 0.40, 1)
    mat.node_tree.nodes["Principled BSDF"].inputs["Roughness"].default_value = 1
    plane.data.materials.append(mat)


def check_floor(p):
    floor = lowest_z(p, 0)
    lowest = (floor, 0)
    for frame in range(round(WAIT * FPS) + 1):
        z = lowest_z(p, frame)
        if z < lowest[0]:
            lowest = (z, frame)
    if lowest[0] < 0.0:
        raise ValueError(f"Jolteon clips below its starting ground plane: base={floor:.5f}, min={lowest[0]:.5f} at {lowest[1] / FPS:.2f}s")
    print(f"Floor check: base={floor:.5f}, minimum={lowest[0]:.5f} at {lowest[1] / FPS:.2f}s")


def check_release_floor(p):
    floor = lowest_z(p, round(OUT * FPS), True)
    lowest = (floor, OUT * FPS)
    for frame in range(round(OUT * FPS) + 1):
        z = lowest_z(p, frame, True)
        if z < lowest[0]:
            lowest = (z, frame)
    if lowest[0] < 0.0:
        raise ValueError(f"Jolteon release clips below its starting ground plane: min={lowest[0]:.5f} at {lowest[1] / FPS:.2f}s")
    print(f"Release floor check: minimum={lowest[0]:.5f} at {lowest[1] / FPS:.2f}s")


if __name__ == "__main__":
    release().write(CLIP, "animation.companions_jolteon.release", OUT)
    _inject_scales("animation.companions_jolteon.release", OUT, True)
    p = hold()
    p.write(CLIP, "animation.companions_jolteon.hold", WAIT)
    _inject_scales("animation.companions_jolteon.hold", WAIT)
    check_floor(p)
    print("Wrote hold & release to", CLIP.relative_to(ROOT))
    if len(sys.argv) > 1:
        out = Path(sys.argv[1])
        out.mkdir(parents=True, exist_ok=True)
        p.stage(eye=(5.5, 0, 1.55), look=(0, -0.1, 0.85), width=600, height=450)
        add_ground()
        for t in (0, 1, 2, 4.5, 5.6):
            shoot_scaled(p, round(t * FPS), out / f"jolteon_hold_{t:g}.png")
        rel = release()
        check_release_floor(rel)
        rel.stage(eye=(5.5, 0, 1.55), look=(0, -0.1, 0.85), width=600, height=450)
        add_ground()
        shoot_scaled(rel, round(OUT * FPS / 2), out / "jolteon_release.png", True)
