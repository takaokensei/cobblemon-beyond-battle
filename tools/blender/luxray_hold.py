"""Luxray gathers a Thunderbolt charge, bristling its mane and arching its star-tipped tail.

    python tools/blender/luxray_hold.py [folder for preview pictures]
"""
import json
import math
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).parent))
from pokemon import Pokemon, thin

ROOT = Path(__file__).resolve().parents[2]
CLIP = ROOT / "src/main/resources/assets/companions/bedrock/animations/companions_luxray.animation.json"
IN, FULL, OUT = 0.40, 2.0, 0.35
WAIT = 5.6

# bone: (full pose, tremble, arrival delay, channel)
POSES = {
    "torso": ((-12, 0, 0), 1.0, 0.02, "turn"),
    "torso2": ((-18, 0, 0), 1.4, 0.04, "turn"),
    "torso3": ((-14, 0, 0), 1.3, 0.06, "turn"),
    "neck": ((20, 0, 0), 1.2, 0.08, "turn"),
    "head": ((18, 0, 0), 1.5, 0.10, "turn"),
    "head_angle": ((-8, 0, 0), 1.0, 0.12, "turn"),
    # The mane opens after the shoulders, then its small tips catch up last.
    "head_fluff_center": ((-16, 0, 0), 1.6, 0.12, "turn"),
    "head_fluff_center2": ((-12, 0, 0), 2.0, 0.15, "turn"),
    "head_fluff_center3": ((-8, 0, 0), 2.4, 0.18, "turn"),
    "torso_fluff_left": ((0, -18, 0), 2.0, 0.10, "turn"),
    "torso_fluff_right": ((0, 18, 0), 2.0, 0.10, "turn"),
    "leg_front_left": ((-7, 0, 0), 0.45, 0.10, "turn"),
    "leg_front_left2": ((7, 0, 0), 0.55, 0.13, "turn"),
    "foot_front_left": ((0, 0, 0), 0.25, 0.16, "turn"),
}
for side, s in (("left", 1), ("right", -1)):
    POSES[f"head_fluff_top_{side}"] = ((-18, 18 * s, 13 * s), 2.3, 0.13, "turn")
    POSES[f"head_fluff_top_{side}2"] = ((-14, 12 * s, 8 * s), 2.8, 0.16, "turn")
    POSES[f"head_fluff_top_{side}3"] = ((-10, 8 * s, 5 * s), 3.3, 0.19, "turn")
    POSES[f"head_fluff_bottom_{side}"] = ((-10, 10 * s, 7 * s), 1.8, 0.12, "turn")
    POSES[f"head_fluff_bottom_{side}2"] = ((-7, 6 * s, 4 * s), 2.3, 0.15, "turn")
    POSES[f"head_fluff_bottom_{side}3"] = ((-5, 4 * s, 3 * s), 2.7, 0.18, "turn")

# The long, narrow tail rises in a smooth arch; the star turns last.
for i, pose in enumerate(((34, 0, 0), (29, 0, 0), (22, 0, 0), (12, 0, 0), (1, 0, 0), (-7, 0, 0), (-12, 0, 0))):
    bone = "tail" if i == 0 else f"tail{i + 1}"
    POSES[bone] = (pose, 3.0 + 0.45 * i, 0.08 + 0.025 * i, "turn")


def model(seconds):
    p = Pokemon(ROOT / "local/cobblemon.jar", "0405_luxray", "ground_idle", model="luxray_male")
    p.seconds = seconds
    return p


def hold():
    p = model(WAIT)
    for n, (bone, (pose, shake, late, what)) in enumerate(POSES.items()):
        keys = {0: (0, 0, 0), 0.12 + late * 0.35: tuple(-0.10 * v for v in pose)}
        for base_time, amount in ((IN, 0.16), (1.0, 0.50)):
            keys[base_time + late] = tuple(v * amount for v in pose)
        keys[FULL] = pose
        t, i = FULL + late + 0.08, 0
        while t < WAIT - 0.1:
            breath = 1.0 + 0.035 * math.sin(t * 2.6 + n * 0.37)
            jolt = shake * math.sin(t * 7.4 + n * 0.83)
            keys[t] = (
                pose[0] * breath + jolt,
                pose[1] * breath + jolt * 0.55 * math.sin(i * 1.7 + n),
                pose[2] * breath + jolt * 0.45 * math.cos(i * 2.2 + n),
            )
            t, i = t + 0.075, i + 1
        keys[WAIT] = pose
        p.flow(bone, keys, what=what)
    # Lift one forepaw forward without raising its sole into the floor.
    for t, z in ((0, 0), (0.16, -0.3), (0.55, -1.6), (1.0, -3.8), (FULL, -7.0), (2.12, -7.0), (WAIT, -7.0)):
        p.key("leg_front_left", t, move=(0, 0, z))
        p.key("leg_front_left2", t, move=(0, 0, z * 0.25))
    # The source idle has a few sole vertices fractionally below y=0. Lift the whole rig by
    # less than one model pixel so the animated paws stay clear of a flat floor.
    p.key("body", 0, move=(0, 0.4, 0))
    p.key("body", WAIT, move=(0, 0.4, 0))
    return p


def release():
    p = model(OUT)
    for bone, (pose, _, _, what) in POSES.items():
        p.flow(bone, {0: pose, OUT: (0, 0, 0)}, what=what)
    p.key("leg_front_left", 0, move=(0, 0, -7.0))
    p.key("leg_front_left", OUT, move=(0, 0, 0))
    p.key("leg_front_left2", 0, move=(0, 0, -1.75))
    p.key("leg_front_left2", OUT, move=(0, 0, 0))
    p.key("body", 0, move=(0, 0.4, 0))
    # Keep the sub-pixel sole clearance correction at the end; the pinned idle mesh
    # itself has vertices 0.026 model pixels below y=0.
    p.key("body", OUT, move=(0, 0.4, 0))
    return p


CHEST_SCALE = {"torso2": (0.10, 0.08, 0.11), "torso3": (0.07, 0.06, 0.08)}


def _scale_curve(seconds, release_clip=False):
    samples = {}
    frames = round(seconds * 20)
    for f in range(frames + 1):
        t = f / 20
        stamp = f"{t:g}" if f % 20 else f"{f // 20}.0"
        if release_clip:
            power = max(0.0, 1.0 - t / seconds)
            power = power * power * (3 - 2 * power)
        elif t < IN:
            power = 0.15 * t / IN
        elif t < FULL:
            power = 0.15 + 0.85 * (t - IN) / (FULL - IN)
        else:
            power = 1.0
        samples[stamp] = power
    return samples


def inject_scales(clip, seconds, release_clip=False):
    data = json.loads(CLIP.read_text())
    bones = data["animations"][clip]["bones"]
    powers = _scale_curve(seconds, release_clip)
    for bone, amplitudes in CHEST_SCALE.items():
        factors = {}
        for stamp, power in powers.items():
            factors[stamp] = [round(1 + amount * power, 3) for amount in amplitudes]
        bones.setdefault(bone, {})["scale"] = thin(factors, 0.006)
    CLIP.write_text(json.dumps(data, indent=1) + "\n")


if __name__ == "__main__":
    hold().write(CLIP, "animation.companions_luxray.hold")
    inject_scales("animation.companions_luxray.hold", WAIT)
    release().write(CLIP, "animation.companions_luxray.release")
    inject_scales("animation.companions_luxray.release", OUT, release_clip=True)
    print("Wrote hold and release to", CLIP.relative_to(ROOT))
    if len(sys.argv) > 1:
        out = Path(sys.argv[1])
        out.mkdir(parents=True, exist_ok=True)
        p = hold()
        p.stage(eye=(-6, 4, 1.6), look=(0, 0.1, 0.95), width=480, height=360)
        for frame in (0, 20, 40, 80, 100, 112):
            stamp = f"{frame / 20:g}" if frame % 20 else f"{frame // 20}.0"
            power = _scale_curve(WAIT)[stamp]
            for bone, amplitudes in CHEST_SCALE.items():
                p.bones[bone].scale = tuple(1 + v * power for v in amplitudes)
            p.shoot(frame, str(out / f"luxray_{frame:03d}.png"))
