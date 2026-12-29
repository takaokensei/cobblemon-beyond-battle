"""Vaporeon gathers water into its chest and fins while the trainer holds G.

    python tools/blender/vaporeon_hold.py [folder for preview pictures]

The front legs extend as the body lifts, then the tail coils and sways behind the flared fins.
"""
import json
import math
import sys
from pathlib import Path
sys.path.insert(0, str(Path(__file__).parent))
from pokemon import Pokemon, thin

ROOT = Path(__file__).resolve().parents[2]
CLIP = ROOT / "src/main/resources/assets/companions/bedrock/animations/companions_vaporeon.animation.json"
IN, FULL, OUT = 0.38, 2.0, 0.35
WAIT = 5.6
FPS = 20
BODY_LIFT = 2.4
GROUND_CLEARANCE = 0.2

# bone: (additive pose in degrees, shiver, late arrival, frequency, channel)
POSES = {
    "torso": ((-4, 0, 0), 0.8, 0.00, 4.8, "turn"),
    "torso2": ((-6, 0, 0), 1.0, 0.02, 5.2, "turn"),
    "torso3": ((-8, 0, 0), 1.2, 0.05, 5.7, "turn"),
    "neck": ((-8, 0, 0), 1.4, 0.08, 6.1, "turn"),
    "head_angle": ((-5, 0, 0), 1.5, 0.10, 6.6, "turn"),
    "frill_main": ((-8, 0, 0), 1.3, 0.07, 5.8, "turn"),
    "frill_top": ((-14, 0, 0), 1.5, 0.10, 6.1, "turn"),
    "frill_bottom": ((10, 0, 0), 1.2, 0.13, 6.4, "turn"),
    "fin": ((-24, 0, 0), 2.0, 0.13, 7.0, "turn"),
    "tail": ((16, -8, 0), 1.3, 0.08, 5.5, "turn"),
    "tail2": ((16, -12, 0), 1.5, 0.11, 5.9, "turn"),
    "tail3": ((13, -10, 0), 1.8, 0.14, 6.3, "turn"),
    "tail4": ((10, 2, 0), 2.0, 0.17, 6.7, "turn"),
    "tail5": ((6, 14, 0), 2.2, 0.20, 7.1, "turn"),
    "tail6": ((1, 20, 0), 2.4, 0.23, 7.5, "turn"),
}
for side, s in (("left", 1), ("right", -1)):
    # The paired frill bones fan out in opposite directions; the distal lobes lag.
    POSES[f"frill_{side}"] = ((-4, 0, 25 * s), 1.6, 0.10, 6.4 + 0.2 * s, "turn")
    POSES[f"frill1_{side}"] = ((-6, 5 * s, 22 * s), 1.8, 0.15, 6.8 + 0.2 * s, "turn")
    POSES[f"frill2_{side}"] = ((-3, -5 * s, -18 * s), 2.0, 0.19, 7.2 + 0.2 * s, "turn")
    POSES[f"tailfin_{side}"] = ((-5, 25 * s, -12 * s), 2.0, 0.22, 7.4 + 0.2 * s, "turn")
    POSES[f"frontleg_{side}"] = ((-7, 2 * s, -2 * s), 1.0, 0.17, 5.7 + 0.2 * s, "turn")
    POSES[f"elbow_{side}"] = ((30, 0, 0), 1.4, 0.22, 6.2 + 0.2 * s, "turn")
    POSES[f"frontpaw_{side}"] = ((-10, 0, 2 * s), 1.0, 0.28, 6.6 + 0.2 * s, "turn")
    POSES[f"back_leg_{side}"] = ((-5, 2 * s, -2 * s), 0.8, 0.16, 5.4 + 0.2 * s, "turn")
    POSES[f"knee_{side}"] = ((-4, 0, 0), 0.7, 0.24, 5.9 + 0.2 * s, "turn")
    POSES[f"ankle_{side}"] = ((3, 0, 0), 0.6, 0.31, 6.3 + 0.2 * s, "turn")
    POSES[f"foot_{side}"] = ((-3, 0, 1 * s), 0.5, 0.37, 6.7 + 0.2 * s, "turn")

# Small, readable chest expansion, held through the final hold key.
CHEST_SWELL = {"torso": (0.05, 0.08, 0.06), "torso2": (0.11, 0.15, 0.10)}
SUPPORT = {"body": 1.0}
for side in ("left", "right"):
    SUPPORT[f"frontleg_{side}"] = 0.0
    SUPPORT[f"elbow_{side}"] = 0.0
    SUPPORT[f"frontpaw_{side}"] = 0.0
    SUPPORT[f"back_leg_{side}"] = 0.0
    SUPPORT[f"knee_{side}"] = 0.0
    SUPPORT[f"ankle_{side}"] = 0.0
    SUPPORT[f"foot_{side}"] = 0.0


def smooth(x):
    x = max(0.0, min(1.0, x))
    return x * x * (3.0 - 2.0 * x)


def model(seconds):
    p = Pokemon(ROOT / "local/cobblemon.jar", "0134_vaporeon", "ground_idle")
    p.seconds = seconds
    missing = sorted((set(POSES) | set(SUPPORT)) - set(p.bones))
    if missing:
        raise KeyError(f"Vaporeon model is missing expected bones: {missing}")
    return p


def scale_amount(t, release_clip=False):
    return 1.0 - smooth(t / OUT) if release_clip else smooth(t / FULL)


def apply_scale(p, t, release_clip=False):
    amount = scale_amount(t, release_clip)
    for bone, delta in CHEST_SWELL.items():
        p.bones[bone].scale = tuple(1.0 + v * amount for v in delta)
    p.scene.view_layers[0].update()


def hold():
    p = model(WAIT)
    ticks = round(WAIT * FPS)
    for n, (bone, (pose, shake, late, frequency, what)) in enumerate(POSES.items()):
        keys = {0.0: (0, 0, 0), 0.12 + late * 0.4: tuple(-0.10 * v for v in pose)}
        for frame in range(1, ticks):
            t = frame / FPS
            grow = smooth((t - IN - late) / (FULL - IN - late))
            breath = 1.0 + 0.06 * grow * math.sin(2 * math.pi * 1.55 * t + n * 0.29)
            amplitude = shake * (0.12 + 0.88 * grow)
            ramp = max(0.0, min(FULL - IN - late, t - IN - late))
            duration = FULL - IN - late
            cycles = 4.3 * t + (frequency - 4.3) * ramp * ramp / (2 * duration)
            if t > FULL:
                cycles = 4.3 * FULL + (frequency - 4.3) * duration / 2 + frequency * (t - FULL)
            phase = 2 * math.pi * (cycles + n * 0.131)
            shiver = amplitude * math.sin(phase)
            keys[t] = (
                pose[0] * grow * breath + shiver,
                pose[1] * grow * breath + shiver * 0.45 * math.sin(phase * 0.73 + n),
                pose[2] * grow * breath + shiver * 0.38 * math.cos(phase * 0.81 - n),
            )
        keys[FULL] = pose
        keys[WAIT] = pose
        p.flow(bone, keys, 0, what)
    support = {0.0: (0, GROUND_CLEARANCE, 0)}
    for frame in range(1, ticks):
        t = frame / FPS
        support[t] = (0, GROUND_CLEARANCE + (BODY_LIFT - GROUND_CLEARANCE) * smooth((t - IN) / (FULL - IN)), 0)
    support[WAIT] = (0, BODY_LIFT, 0)
    p.flow("body", support, 0, "move")
    for bone, fraction in SUPPORT.items():
        if bone == "body":
            continue
        keys = {0.0: (0, 0, 0)}
        for frame in range(1, ticks):
            rise = smooth((frame / FPS - IN) / (FULL - IN))
            keys[frame / FPS] = (0, BODY_LIFT * fraction * rise, 0)
        keys[WAIT] = (0, BODY_LIFT * fraction, 0)
        p.flow(bone, keys, 0, "move")
    return p


def release():
    p = model(OUT)
    for bone, (pose, _, _, _, what) in POSES.items():
        p.flow(bone, {0: pose, OUT: (0, 0, 0)}, 0, what)
    p.flow("body", {0: (0, BODY_LIFT, 0), OUT: (0, GROUND_CLEARANCE, 0)}, 0, "move")
    for bone, fraction in SUPPORT.items():
        if bone != "body":
            p.flow(bone, {0: (0, BODY_LIFT * fraction, 0), OUT: (0, 0, 0)}, 0, "move")
    return p


def inject_scales(clip_name, seconds, release_clip=False):
    data = json.loads(CLIP.read_text())
    bones = data["animations"][clip_name]["bones"]
    for bone, delta in CHEST_SWELL.items():
        samples = {}
        for frame in range(round(seconds * FPS) + 1):
            t = frame / FPS
            stamp = f"{t:g}" if frame % FPS else f"{frame // FPS}.0"
            amount = scale_amount(t, release_clip)
            samples[stamp] = [round(1.0 + value * amount, 3) for value in delta]
        reduced = thin(samples, 0.004)
        if not release_clip:
            reduced["2.0"] = samples["2.0"]
        bones.setdefault(bone, {})["scale"] = dict(sorted(reduced.items(), key=lambda item: float(item[0])))
    CLIP.write_text(json.dumps(data, indent=1) + "\n")


def floor_min(p, frame, release_clip=False):
    p.pose(frame)
    apply_scale(p, frame / FPS, release_clip)
    p.scene.view_layers[0].update()
    return min((obj.matrix_world @ vertex.co).z for obj in p.scene.objects if obj.type == "MESH" for vertex in obj.data.vertices)


def check_floor(p, release_clip=False):
    frames = round((OUT if release_clip else WAIT) * FPS)
    lowest = min((floor_min(p, frame, release_clip), frame) for frame in range(frames + 1))
    if lowest[0] < 0:
        raise ValueError(f"Vaporeon sinks below y=0: min={lowest[0]:.5f} at {lowest[1] / FPS:.2f}s")
    print(f"Floor check: minimum={lowest[0]:.5f} at {lowest[1] / FPS:.2f}s")


def shoot_scaled(p, frame, path, release_clip=False):
    p.pose(frame)
    apply_scale(p, frame / FPS, release_clip)
    p.scene.render.filepath = str(path)
    import bpy
    bpy.ops.render.render(write_still=True)


def add_ground():
    import bpy
    bpy.ops.mesh.primitive_plane_add(size=20, location=(0, 0, 0))
    plane = bpy.context.object
    plane.name = "flat ground at y=0"
    mat = bpy.data.materials.new("ground")
    mat.diffuse_color = (0.34, 0.37, 0.40, 1)
    mat.use_nodes = True
    mat.node_tree.nodes["Principled BSDF"].inputs["Base Color"].default_value = (0.34, 0.37, 0.40, 1)
    mat.node_tree.nodes["Principled BSDF"].inputs["Roughness"].default_value = 1
    plane.data.materials.append(mat)


if __name__ == "__main__":
    release().write(CLIP, "animation.companions_vaporeon.release", OUT)
    inject_scales("animation.companions_vaporeon.release", OUT, True)
    p = hold()
    p.write(CLIP, "animation.companions_vaporeon.hold", WAIT)
    inject_scales("animation.companions_vaporeon.hold", WAIT)
    check_floor(p)
    print("Wrote hold & release to", CLIP.relative_to(ROOT))
    if len(sys.argv) > 1:
        out = Path(sys.argv[1])
        out.mkdir(parents=True, exist_ok=True)
        p.stage(eye=(5.5, 0, 1.55), look=(0, -0.1, 0.85), width=600, height=450)
        add_ground()
        for t in (0, 1, 2, 4.5, 5.6):
            shoot_scaled(p, round(t * FPS), out / f"vaporeon_hold_{t:g}.png")
        rel = release()
        check_floor(rel, True)
        rel.stage(eye=(5.5, 0, 1.55), look=(0, -0.1, 0.85), width=600, height=450)
        add_ground()
        shoot_scaled(rel, round(OUT * FPS / 2), out / "vaporeon_release.png", True)
        rear = hold()
        check_floor(rear)
        rear.stage(eye=(5.5, -5.5, 5.0), look=(0, -0.05, 0.8), width=600, height=450)
        add_ground()
        shoot_scaled(rear, round(FULL * FPS), out / "vaporeon_hold_2_rear.png")
