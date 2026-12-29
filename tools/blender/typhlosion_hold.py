"""Typhlosion braces to charge a move while the trainer holds G.

    python tools/blender/typhlosion_hold.py [folder for preview pictures]

The clips add to ground_idle. The 5.6 second hold reaches its full pose at 2 seconds,
then keeps breathing and trembling until release. Release returns to neutral in 0.35 s.
"""
import json
import math
import sys
from pathlib import Path
sys.path.insert(0, str(Path(__file__).parent))
from pokemon import Pokemon, thin

ROOT = Path(__file__).resolve().parents[2]
CLIP = ROOT / "src/main/resources/assets/companions/bedrock/animations/companions_typhlosion.animation.json"
IN, FULL, OUT, WAIT = 0.40, 2.0, 0.35, 5.6

# (pose in degrees, tremble, arrival delay, channel). Bone names come from the pinned Cobblemon model.
# Torso segments coil in sequence; the arms and hands follow the chest instead of arriving together.
POSES = {
    "body": ((-3, 0, 0), 0.12, 0.0, "turn"),
    "torso": ((-5, 0, 0), 0.36, 0.0, "turn"),
    "torso2": ((-8, 0, 0), 0.52, 0.035, "turn"),
    "torso3": ((17, 0, 0), 0.72, 0.07, "turn"),
    "neck": ((-8, 0, 0), 0.75, 0.10, "turn"),
    "head": ((-9, 0, 0), 0.90, 0.13, "turn"),
    "head2": ((-4, 0, 0), 0.50, 0.15, "turn"),
    "jaw": ((-2, 0, 0), 0.38, 0.16, "turn"),
    "arm_right": ((-18, -8, -10), 0.55, 0.10, "turn"),
    "arm_left": ((-18, 8, 10), 0.57, 0.115, "turn"),
    "arm_right2": ((-31, -5, -10), 0.86, 0.18, "turn"),
    "arm_left2": ((-31, 5, 10), 0.90, 0.20, "turn"),
    "ear_right": ((-5, 0, -3), 0.32, 0.16, "turn"),
    "ear_left": ((-5, 0, 3), 0.32, 0.17, "turn"),
}
CHEST = {"torso": (0.07, 0.10, 0.11), "torso2": (0.17, 0.17, 0.19)}


def model(seconds):
    p = Pokemon(ROOT / "local/cobblemon.jar", "0157_typhlosion", "ground_idle")
    p.seconds = seconds
    return p


def amplitude(t):
    if t < IN:
        u = t / IN
        return 0.18 + 0.22 * u * u * (3 - 2 * u)
    return min(1.0, 0.40 + 0.60 * (t - IN) / (FULL - IN))


def hold():
    p = model(WAIT)
    for n, (bone, (pose, shake, late, channel)) in enumerate(POSES.items()):
        keys = {0: (0, 0, 0), 0.12: tuple(-v * 0.10 for v in pose), IN: tuple(v * amplitude(IN) for v in pose)}
        t, i = IN + 0.10, 0
        while t < WAIT - 0.10:
            grow = amplitude(t)
            # Short shocks become more frequent after the full charge, while the breath remains visible.
            interval = 0.13 - 0.055 * min(1, max(0, (t - IN) / (FULL - IN)))
            jolt = shake * (0.15 + 0.85 * grow) * (1 if i % 2 else -1)
            breath = 1 + 0.10 * grow + 0.075 * math.sin(t * 3.5 + n * 0.14)
            keys[round(t, 4)] = (
                pose[0] * grow * breath + jolt,
                pose[1] * grow * breath + jolt * 0.50 * math.sin(i * 1.7 + n),
                pose[2] * grow * breath + jolt * 0.42 * math.cos(i * 2.1 + n),
            )
            t, i = t + interval, i + 1
        keys[WAIT] = pose
        p.flow(bone, keys, late, channel)
    # The forearms translate toward the muzzle as they fold, so they read in silhouette from the side.
    for bone, reach, late in (("arm_right", -4.0, 0.10), ("arm_left", -4.0, 0.115),
                              ("arm_right2", -5.0, 0.18), ("arm_left2", -5.0, 0.20)):
        keys = {0: (0, 0, 0), 0.12: (0, 0, -0.4), IN: (0, 0, reach * amplitude(IN))}
        t = IN + 0.1
        while t < WAIT - 0.1:
            keys[round(t, 4)] = (0, 0, reach * amplitude(t) * (1 + 0.035 * math.sin(t * 3.5)))
            t += 0.12
        keys[WAIT] = (0, 0, reach)
        p.flow(bone, keys, late, "move")
    # The animated toes dip slightly below 0; lift by 0.7 model pixels to clear the floor at every frame.
    p.flow("body", {0: (0, 0.7, 0), WAIT: (0, 0.7, 0)}, 0, "move")
    return p


def release():
    p = model(OUT)
    for bone, (pose, _, _, channel) in POSES.items():
        p.flow(bone, {0: pose, OUT: (0, 0, 0)}, 0, channel)
    for bone, reach in (("arm_right", -4.0), ("arm_left", -4.0), ("arm_right2", -5.0), ("arm_left2", -5.0)):
        p.flow(bone, {0: (0, 0, reach), OUT: (0, 0, 0)}, 0, "move")
    p.flow("body", {0: (0, 0.7, 0), OUT: (0, 0.1, 0)}, 0, "move")
    return p


def inject_scales(clip_name, seconds, releasing=False):
    data = json.loads(CLIP.read_text())
    bones = data["animations"][clip_name]["bones"]
    frames = round(seconds * 20)
    for bone, (sx, sy, sz) in CHEST.items():
        samples = {}
        for f in range(frames + 1):
            t = f / 20
            stamp = f"{t:g}" if f % 20 else f"{f // 20}.0"
            if releasing:
                q = max(0, 1 - t / seconds)
                k = q * q * (3 - 2 * q)
            elif t >= seconds - 1e-6:
                k = 1.0
            else:
                k = amplitude(t) * (1 + 0.045 * math.sin(t * 3.5 + (0 if bone == "torso" else 0.5)))
                k = min(1.08, k)
            samples[stamp] = [round(1 + sx * k, 3), round(1 + sy * k, 3), round(1 + sz * k, 3)]
        bones.setdefault(bone, {})["scale"] = thin(samples, 0.004)
    CLIP.write_text(json.dumps(data, indent=1) + "\n")


if __name__ == "__main__":
    release().write(CLIP, "animation.companions_typhlosion.release")
    inject_scales("animation.companions_typhlosion.release", OUT, True)
    p = hold()
    p.write(CLIP, "animation.companions_typhlosion.hold")
    inject_scales("animation.companions_typhlosion.hold", WAIT)
    print("Wrote hold and release to", CLIP.relative_to(ROOT))
    if len(sys.argv) > 1:
        out = Path(sys.argv[1])
        out.mkdir(parents=True, exist_ok=True)
        p.stage(eye=(-5.2, 2.8, 1.9), look=(0, 0.4, 1.35), width=420, height=420)
        for label, frame in (("before", 0), ("half", 20), ("full", 40)):
            p.shoot(frame, str(out / f"typhlosion_{label}.png"))
        rel = release()
        rel.stage(eye=(-5.2, 2.8, 1.9), look=(0, 0.4, 1.35), width=420, height=420)
        rel.shoot(3, str(out / "typhlosion_release.png"))
