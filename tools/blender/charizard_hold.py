"""Charizard while the trainer holds G: deep inhale, chest swells, wings brace back, jaws crack open and tremble.

    python tools/blender/charizard_hold.py [folder for preview pictures]

`hold` plays during the wait. `release` undoes it over the same 0.35 s in which Charizard's Flamethrower clip
draws back into its lunge, so both clips add cleanly on top of `ground_idle`.
"""
import json
import math
import sys
from pathlib import Path
sys.path.insert(0, str(Path(__file__).parent))
from pokemon import Pokemon, thin

ROOT = Path(__file__).resolve().parents[2]
CLIP = ROOT / "src/main/resources/assets/companions/bedrock/animations/companions_charizard.animation.json"
IN, FULL, OUT = 0.40, 2.20, 0.35
WAIT = 5.6  # The server releases automatically after five seconds.

# bone: (pose, tremble, delay, kind). Verified directly in Blender renders:
# positive jaw X opens, positive wing Y*s flares wide back behind the torso, positive shoulder/arm Y*s braces clear.
POSES = {
    "torso": ((-9, 3, 0), 0.7, 0.0, "turn"),
    "torso_move": ((0, -0.4, 1.8), 0.09, 0.0, "move"),
    "torso2": ((-8, 4, 0), 0.9, 0.02, "turn"),
    "neck": ((-18, 3, 0), 0.9, 0.02, "turn"),
    "neck2": ((-8, 2, 0), 1.0, 0.03, "turn"),
    "neck3": ((12, 0, 0), 1.1, 0.04, "turn"),
    "neck4": ((15, 0, 0), 1.3, 0.05, "turn"),
    "head": ((12, 0, 2), 1.6, 0.05, "turn"),
    "jaw": ((22, 0, 0), 2.8, 0.03, "turn"),
    "tongue": ((6, 0, 0), 1.6, 0.04, "turn"),
}
for side, s in (("right", 1), ("left", -1)):
    POSES[f"shoulder_{side}"] = ((0, 16 * s, 10 * s), 0.9, 0.03, "turn")
    POSES[f"arm_{side}"] = ((0, 18 * s, 12 * s), 1.2, 0.05, "turn")
    POSES[f"forearm_{side}"] = ((0, -18 * s, 6 * s), 1.4, 0.08, "turn")
    POSES[f"wing_{side}_base"] = ((0, 28 * s, -10 * s), 1.6, 0.03, "turn")
    POSES[f"wing_{side}_bend"] = ((0, 14 * s, -8 * s), 2.0, 0.06, "turn")
    POSES[f"wing_{side}_mid"] = ((0, 10 * s, -6 * s), 2.4, 0.09, "turn")
for i, (up, out) in enumerate(((8, 4), (10, 6), (12, 8), (12, 10), (13, 11))):
    name = "tail" if i == 0 else f"tail{i + 1}"
    POSES[name] = ((up, out, 0), 0.6 + 0.4 * i, 0.03 + 0.03 * i, "turn")

# Chest swell peaks and releases cleanly. Applied directly as Bedrock scale channels.
CHEST_SWELL = {
    "torso2": (0.18, 0.16, 0.22),
    "torso": (0.08, 0.06, 0.10),
}


def model(seconds):
    p = Pokemon(ROOT / "local/cobblemon.jar", "0006_charizard")
    p.seconds = seconds
    return p


def _bone_name(key):
    return "torso" if key == "torso_move" else key


def hold():
    p = model(WAIT)
    for n, (key, (pose, shake, late, what)) in enumerate(POSES.items()):
        keys = {0: (0, 0, 0), 0.12: tuple(-0.10 * v for v in pose), IN: pose}
        t, i = IN + 0.1, 0
        while t < WAIT - 0.1:
            grow = min(1.0, (t - IN) / (FULL - IN))
            jolt = shake * (0.20 + 0.80 * grow) * (1 if i % 2 else -1)
            breath = 1.0 + 0.14 * grow + 0.08 * math.sin(t * 3.4)
            keys[t] = (
                pose[0] * breath + jolt,
                pose[1] * breath + jolt * 0.55 * math.sin(i * 1.7 + n),
                pose[2] * breath + jolt * 0.45 * math.cos(i * 2.3 + n),
            )
            t, i = t + 0.075, i + 1
        keys[WAIT] = pose
        p.flow(_bone_name(key), keys, late, what)
    return p


def release():
    p = model(OUT)
    for key, (pose, _, _, what) in POSES.items():
        p.flow(_bone_name(key), {0: pose, OUT: (0, 0, 0)}, 0, what)
    return p


def _inject_scales(clip_name, seconds, release_clip=False):
    data = json.loads(CLIP.read_text())
    bones = data["animations"][clip_name]["bones"]
    frames = round(seconds * 20)
    for bone, (sx, sy, sz) in CHEST_SWELL.items():
        samples = {}
        for f in range(frames + 1):
            t = f / 20.0
            stamp = f"{t:g}" if f % 20 else f"{f // 20}.0"
            if release_clip:
                k = max(0.0, 1.0 - t / seconds)
                k = k * k * (3.0 - 2.0 * k)
            else:
                if t <= IN:
                    u = t / IN
                    k = u * u * (3.0 - 2.0 * u) * 0.45
                else:
                    grow = min(1.0, (t - IN) / (FULL - IN))
                    pulse = 0.08 * math.sin((t - IN) * 3.6) + 0.025 * grow * math.sin(t * 22.0)
                    k = max(0.0, 0.45 + 0.55 * grow + pulse)
            samples[stamp] = [round(1.0 + sx * k, 3), round(1.0 + sy * k, 3), round(1.0 + sz * k, 3)]
        bones.setdefault(bone, {})["scale"] = thin(samples, 0.008)
    CLIP.write_text(json.dumps(data, indent=1) + "\n")


if __name__ == "__main__":
    rel = release()
    rel.write(CLIP, "animation.companions_charizard.release")
    _inject_scales("animation.companions_charizard.release", OUT, release_clip=True)

    p = hold()
    p.write(CLIP, "animation.companions_charizard.hold")
    _inject_scales("animation.companions_charizard.hold", WAIT, release_clip=False)
    print("Wrote hold & release to", CLIP.relative_to(ROOT))
    if len(sys.argv) > 1:
        out = Path(sys.argv[1])
        out.mkdir(parents=True, exist_ok=True)
        p.stage(eye=(-8.5, 3.8, 2.5), look=(0, 0.2, 1.65), width=360, height=360)
        for f in (0, 4, 8, 18, 32, 46, 60):
            p.shoot(f, str(out / f"charizard_{f:03d}.png"))
