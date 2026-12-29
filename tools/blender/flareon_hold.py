"""Flareon takes a deep breath and swells into a hot, trembling charge.

    python tools/blender/flareon_hold.py [folder for preview pictures]

The 5.6-second hold reaches full breath at two seconds. Its 0.35-second release
deflates the chest and mane while the move begins.
"""
import json
import math
import sys
from pathlib import Path
sys.path.insert(0, str(Path(__file__).parent))
from pokemon import Pokemon, thin

ROOT = Path(__file__).resolve().parents[2]
CLIP = ROOT / "src/main/resources/assets/companions/bedrock/animations/companions_flareon.animation.json"
IN, FULL, OUT = 0.40, 2.0, 0.35
WAIT = 5.6
GROUND_CLEARANCE = 0.1  # Model pixels: keeps the ground_idle paw bottoms at y=0 through numeric interpolation.

# Bone turns are additive to Flareon's four-footed ground_idle pose.
# Larger delays carry the breath from the chest to the head, tail and paws.
POSES = {
    "torso": ((-12, 0, 0), 1.0, 0.00, "turn"),
    "torso2": ((-24, 0, 0), 1.5, 0.02, "turn"),
    "torso3": ((-12, 0, 0), 1.3, 0.04, "turn"),
    "neck": ((8, 0, 0), 1.4, 0.07, "turn"),
    "head": ((18, 0, 1), 1.9, 0.10, "turn"),
    "head_angle": ((16, 0, 0), 1.4, 0.12, "turn"),
    "mane_main": ((-6, 0, 0), 1.6, 0.08, "turn"),
    "mane_back": ((-8, 0, 0), 1.8, 0.11, "turn"),
    "manefur": ((-12, 0, -4), 2.0, 0.14, "turn"),
    "manefur2": ((-9, 0, 3), 1.8, 0.17, "turn"),
    "manefur3": ((-8, 0, -3), 1.7, 0.20, "turn"),
    "headfur": ((-4, 0, 0), 1.2, 0.14, "turn"),
    "headfur2": ((-8, 0, -3), 1.4, 0.18, "turn"),
    "headfur3": ((-10, 0, -4), 1.6, 0.22, "turn"),
    "ear_left": ((-8, -12, 0), 1.1, 0.10, "turn"),
    "ear_right": ((-8, 12, 0), 1.1, 0.10, "turn"),
    "tail": ((18, 0, 0), 1.3, 0.08, "turn"),
    "tail2": ((34, 0, 0), 1.7, 0.11, "turn"),
    "tail3": ((30, 0, 0), 2.0, 0.14, "turn"),
    "tail4": ((27, 0, 0), 2.2, 0.17, "turn"),
    "tail5": ((20, 0, 0), 2.3, 0.20, "turn"),
    "tail6": ((12, 0, 0), 2.2, 0.23, "turn"),
    "front_leg_left": ((-14, 0, -4), 1.0, 0.12, "turn"),
    "front_leg_right": ((-7, 0, 5), 1.0, 0.16, "turn"),
    "elbow_left": ((13, 0, 0), 1.2, 0.15, "turn"),
    "elbow_right": ((8, 0, 0), 1.2, 0.19, "turn"),
    "frontpaw_left": ((4, 0, -2), 0.7, 0.18, "turn"),
    "frontpaw_right": ((3, 0, 2), 0.7, 0.22, "turn"),
}

# Scale only the chest and mane roots so the puff keeps the hard, pixel-shaped fur.
CHEST_SWELL = {
    "torso2": (0.20, 0.17, 0.20),
    "torso3": (0.12, 0.10, 0.12),
    "mane_main": (0.14, 0.10, 0.16),
}


def model(seconds):
    p = Pokemon(ROOT / "local/cobblemon.jar", "0136_flareon", "ground_idle")
    p.seconds = seconds
    return p


def power(t, delay=0.0):
    start = IN + delay
    return max(0.0, min(1.0, (t - start) / (FULL - start)))


def hold():
    p = model(WAIT)
    for n, (bone, (pose, shake, delay, what)) in enumerate(POSES.items()):
        keys = {0.0: (0, 0, 0), 0.12: tuple(-0.12 * v for v in pose)}
        t, i = IN + 0.08, 0
        while t < WAIT:
            grow = power(t, delay)
            phase = t * 4.4 + n * 0.83
            breath = 0.94 + 0.06 * math.sin(phase)
            tremor = shake * (0.14 + 0.86 * grow) * math.sin(t * 15.0 + n * 1.6)
            keys[round(t, 3)] = tuple(
                pose[axis] * grow * breath + tremor * (1.0 if axis == 0 else 0.38 * math.sin(phase + axis))
                for axis in range(3)
            )
            t += 0.08
            i += 1
        keys[round(FULL - delay, 3)] = pose
        keys[WAIT] = pose
        p.flow(bone, keys, delay, what)
    # The paws knead without clipping through the ground while their upper limbs flex.
    for bone in ("frontpaw_left", "frontpaw_right"):
        delay = POSES[bone][2]
        keys = {0.0: (0, 0, 0), IN: (0, 0, 0)}
        t = IN + 0.08
        while t < WAIT:
            keys[round(t, 3)] = (0, 1.5 * power(t, delay), 0)
            t += 0.08
        keys[WAIT] = (0, 1.5, 0)
        p.flow(bone, keys, delay, "move")
    p.flow("body", {0.0: (0, GROUND_CLEARANCE, 0), WAIT: (0, GROUND_CLEARANCE, 0)}, what="move")
    return p


def release():
    p = model(OUT)
    for bone, (pose, _, _, what) in POSES.items():
        p.flow(bone, {0.0: pose, OUT: (0, 0, 0)}, 0, what)
    for bone in ("frontpaw_left", "frontpaw_right"):
        p.flow(bone, {0.0: (0, 1.5, 0), OUT: (0, 0, 0)}, what="move")
    p.flow("body", {0.0: (0, GROUND_CLEARANCE, 0), OUT: (0, GROUND_CLEARANCE, 0)}, what="move")
    return p


def scale_factor(t, release_clip=False):
    if release_clip:
        u = max(0.0, 1.0 - t / OUT)
        return u * u * (3.0 - 2.0 * u)
    if t >= WAIT:
        return 1.0
    if t <= IN:
        u = t / IN
        return 0.45 * u * u * (3.0 - 2.0 * u)
    grow = power(t)
    pulse = 0.06 * math.sin((t - IN) * 3.6) + 0.02 * grow * math.sin(t * 19.0)
    return max(0.0, min(1.0, 0.45 + 0.55 * grow + pulse))


def inject_scales(clip_name, seconds, release_clip=False):
    data = json.loads(CLIP.read_text())
    bones = data["animations"][clip_name]["bones"]
    for bone, (sx, sy, sz) in CHEST_SWELL.items():
        samples = {}
        frames = round(seconds * 20)
        for frame in range(frames + 1):
            t = frame / 20.0
            stamp = f"{t:g}" if frame % 20 else f"{frame // 20}.0"
            k = scale_factor(t, release_clip)
            samples[stamp] = [round(1.0 + sx * k, 3), round(1.0 + sy * k, 3), round(1.0 + sz * k, 3)]
        bones.setdefault(bone, {})["scale"] = thin(samples, 0.008)
    CLIP.write_text(json.dumps(data, indent=1) + "\n")


def render(p, frame, path, scale_time, release_clip=False):
    for bone, (sx, sy, sz) in CHEST_SWELL.items():
        k = scale_factor(scale_time, release_clip)
        p.bones[bone].scale = (1.0 + sx * k, 1.0 + sy * k, 1.0 + sz * k)
    p.shoot(frame, str(path))


if __name__ == "__main__":
    rel = release()
    rel.write(CLIP, "animation.companions_flareon.release")
    inject_scales("animation.companions_flareon.release", OUT, release_clip=True)

    p = hold()
    p.write(CLIP, "animation.companions_flareon.hold")
    inject_scales("animation.companions_flareon.hold", WAIT)
    print("Wrote hold & release to", CLIP.relative_to(ROOT))
    if len(sys.argv) > 1:
        out = Path(sys.argv[1])
        out.mkdir(parents=True, exist_ok=True)
        p.stage(eye=(-6.0, 3.0, 1.5), look=(0, 0.2, 1.05), width=420, height=420)
        render(p, 0, out / "flareon_before.png", 0.0)
        render(p, 20, out / "flareon_half.png", 1.0)
        render(p, 40, out / "flareon_full.png", 2.0)
        render(p, 80, out / "flareon_hold.png", 4.0)
        p.stage(eye=(4.0, -4.0, 2.6), look=(0, 0.0, 0.7), width=420, height=420)
        render(p, 40, out / "flareon_full_back.png", 2.0)
        q = release()
        q.stage(eye=(-6.0, 3.0, 1.5), look=(0, 0.2, 1.05), width=420, height=420)
        render(q, 7, out / "flareon_release.png", OUT, release_clip=True)
