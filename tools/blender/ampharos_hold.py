"""Ampharos gathers charge like a lighthouse winding up its beacon.

    python tools/blender/ampharos_hold.py [folder for preview pictures]

`hold` reaches full strength at two seconds and stays alive until release. The
short `release` clip unwinds the exact final pose while the move begins.
"""
import json
import math
import sys
from pathlib import Path
import bpy
sys.path.insert(0, str(Path(__file__).parent))
from pokemon import Pokemon, thin

ROOT = Path(__file__).resolve().parents[2]
CLIP = ROOT / "src/main/resources/assets/companions/bedrock/animations/companions_ampharos.animation.json"
IN, FULL, OUT = 0.38, 2.0, 0.35
WAIT = 5.6

# Rotation values were tuned against Ampharos's Cobblemon pivots and model.
# Chest leads; the neck, arms and segmented tail arrive in their own beats.
POSES = {
    "torso": ((-5, 0, 0), 0.45, 0.00, "turn"),
    "chest": ((-10, 0, 0), 0.65, 0.00, "turn"),
    "chest2": ((-7, 0, 0), 0.75, 0.03, "turn"),
    "neck": ((7, 0, 0), 0.65, 0.04, "turn"),
    "neck2": ((8, 0, 0), 0.8, 0.07, "turn"),
    "head": ((-4, 0, 0), 0.9, 0.09, "turn"),
    "tail": ((0, 15, 0), 0.7, 0.05, "turn"),
    "tail2": ((0, -20, 0), 1.0, 0.10, "turn"),
    "tail3": ((0, 18, 0), 1.3, 0.14, "turn"),
    "tail4": ((0, -13, 0), 1.6, 0.18, "turn"),
    "tail_end_unlit": ((0, 0, 0), 2.4, 0.20, "turn"),
    "tail_end_lit": ((0, 0, 0), 2.5, 0.21, "turn"),
    "tail_end_glow": ((0, 0, 0), 2.6, 0.22, "turn"),
}
for side, sign in (("left", -1), ("right", 1)):
    inward = -0.65 * sign
    POSES[f"arm_{side}"] = ((inward, 0, 0), 0.12, 0.06, "move")
    POSES[f"arm_{side}2"] = ((inward, 0, 0), 0.16, 0.10, "move")
    POSES[f"hand_{side}"] = ((inward, 0, 0), 0.18, 0.13, "move")

CHEST_SWELL = {"torso": (0.07, 0.05, 0.08), "chest": (0.20, 0.15, 0.21), "chest2": (0.10, 0.07, 0.11)}


def model(seconds):
    p = Pokemon(ROOT / "local/cobblemon.jar", "0181_ampharos", "ground_idle")
    p.seconds = seconds
    return p


def hold():
    p = model(WAIT)
    for n, (bone, (pose, shake, late, what)) in enumerate(POSES.items()):
        keys = {0: (0, 0, 0), 0.12: tuple(-0.12 * v for v in pose), IN: pose}
        t, i = IN + 0.1, 0
        while t < WAIT - 0.1:
            grow = min(1.0, max(0.0, (t - IN) / max(0.1, FULL - IN - late)))
            progress = grow * grow * (3.0 - 2.0 * grow)
            jolt = shake * (0.08 + 0.92 * progress) * (1 if i % 2 else -1)
            breath = 1.0 + 0.10 * grow + 0.045 * math.sin(t * 3.1 + n * 0.4)
            keys[t] = (pose[0] * progress * breath + jolt,
                       pose[1] * progress * breath + jolt * 0.58 * math.sin(i * 1.6 + n),
                       pose[2] * progress * breath + jolt * 0.46 * math.cos(i * 2.1 + n))
            t, i = t + 0.085, i + 1
        keys[FULL - late] = pose
        keys[WAIT] = pose
        p.flow(bone, keys, late, what)
    return p


def release():
    p = model(OUT)
    for bone, (pose, _, _, what) in POSES.items():
        p.flow(bone, {0: pose, OUT: (0, 0, 0)}, 0, what)
    return p


def inject_scales(clip_name, seconds, releasing=False):
    data = json.loads(CLIP.read_text())
    bones = data["animations"][clip_name]["bones"]
    for bone, (sx, sy, sz) in CHEST_SWELL.items():
        samples = {}
        for f in range(round(seconds * 20) + 1):
            t = f / 20
            stamp = f"{t:g}" if f % 20 else f"{f // 20}.0"
            if releasing:
                u = min(1.0, t / seconds)
                k = 1.0 - u * u * (3.0 - 2.0 * u)
            elif t <= IN:
                u = t / IN
                k = 0.30 * u * u * (3.0 - 2.0 * u)
            else:
                u = min(1.0, (t - IN) / (FULL - IN))
                k = 0.30 + 0.70 * u + 0.018 * math.sin((t - IN) * 4.2)
                k = min(1.0, k)
            samples[stamp] = [round(1 + v * k, 3) for v in (sx, sy, sz)]
        bones.setdefault(bone, {})["scale"] = thin(samples, 0.004)
    CLIP.write_text(json.dumps(data, indent=1) + "\n")


def preview_scale(p, t, releasing=False):
    if releasing:
        u = min(1.0, t / OUT)
        k = 1.0 - u * u * (3.0 - 2.0 * u)
    elif t <= IN:
        u = t / IN
        k = 0.30 * u * u * (3.0 - 2.0 * u)
    else:
        u = min(1.0, (t - IN) / (FULL - IN))
        k = min(1.0, 0.30 + 0.70 * u + 0.018 * math.sin((t - IN) * 4.2))
    for bone, dims in CHEST_SWELL.items():
        p.bones[bone].scale = tuple(1 + value * k for value in dims)


def shoot(p, frame, path, releasing=False):
    p.pose(frame)
    preview_scale(p, frame / 20.0, releasing)
    bpy.context.view_layer.update()
    p.scene.render.filepath = str(path)
    bpy.ops.render.render(write_still=True)


if __name__ == "__main__":
    rel = release()
    rel.write(CLIP, "animation.companions_ampharos.release")
    inject_scales("animation.companions_ampharos.release", OUT, True)
    p = hold()
    p.write(CLIP, "animation.companions_ampharos.hold")
    inject_scales("animation.companions_ampharos.hold", WAIT)
    print("Wrote hold & release to", CLIP.relative_to(ROOT))
    if len(sys.argv) > 1:
        out = Path(sys.argv[1])
        out.mkdir(parents=True, exist_ok=True)
        p.stage(eye=(-5.2, 3.5, 1.65), look=(0, 0.0, 1.55), width=420, height=420)
        for f in (0, 20, 40, 104, 112):
            shoot(p, f, out / f"ampharos_hold_{f:03d}.png")
        q = release()
        q.stage(eye=(-5.2, 3.5, 1.65), look=(0, 0.0, 1.55), width=420, height=420)
        for f in (0, 3, 7):
            shoot(q, f, out / f"ampharos_release_{f:03d}.png", True)
