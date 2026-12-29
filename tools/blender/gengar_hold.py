"""Gengar while the trainer holds G: hunches over the growing ball between its hands with a wide grin and trembling claws.

    python tools/blender/gengar_hold.py [folder for preview pictures]

Matches the GATHER framing of `gengar_shadowball.py` so `release` blends cleanly into the throw wind-up.
"""
import math
import sys
from pathlib import Path
sys.path.insert(0, str(Path(__file__).parent))
from pokemon import Pokemon

ROOT = Path(__file__).resolve().parents[2]
CLIP = ROOT / "src/main/resources/assets/companions/bedrock/animations/companions_gengar.animation.json"
IN, FULL, OUT = 0.34, 2.15, 0.34
WAIT = 5.6  # The server releases automatically after five seconds.

POSES = {
    "body_move": ((0, -0.8, -0.5), 0.12, 0.0, "move"),
    "torso": ((12, 0, 0), 1.1, 0.0, "turn"),
    "tail": ((12, 0, 0), 1.8, 0.05, "turn"),
    "tail2": ((10, 0, 0), 2.5, 0.09, "turn"),
}
for side, s in (("right", 1), ("left", -1)):
    # Cup hands together in front (same sign as gengar_shadowball.py), widening slightly as the orb swells.
    POSES[f"arm_{side}"] = ((0, -68 * s, 24 * s), 2.4, 0.02, "turn")
    POSES[f"arm_{side}_move"] = ((0, -3.4, -7.6), 0.18, 0.02, "move")
    POSES[f"arm_{side}2"] = ((0, -28 * s, 0), 2.6, 0.05, "turn")
    for finger, k in (("index", 1.0), ("middle", 1.1), ("ring", 1.0)):
        POSES[f"finger_{side}_{finger}"] = ((0, -26 * s * k, 0), 3.0, 0.07, "turn")
    POSES[f"ear_{side}"] = ((-12, 0, -6 * s), 2.2, 0.05, "turn")
    POSES[f"leg_{side}"] = ((0, 7 * s, 0), 0.5, 0.01, "turn")


def _bone(key):
    return key[:-5] if key.endswith("_move") else key


def model(seconds):
    p = Pokemon(ROOT / "local/cobblemon.jar", "0094_gengar")
    p.seconds = seconds
    return p


def hold():
    p = model(WAIT)
    for n, (key, (pose, shake, late, what)) in enumerate(POSES.items()):
        keys = {0: (0, 0, 0), 0.10: tuple(-0.10 * v for v in pose), IN: pose}
        t, i = IN + 0.1, 0
        while t < WAIT - 0.1:
            grow = min(1.0, (t - IN) / (FULL - IN))
            jolt = shake * (0.20 + 0.80 * grow) * (1 if i % 2 else -1)
            breath = 1.0 + 0.12 * grow + 0.05 * math.sin(t * 3.6)
            if key.endswith("_move") and key.startswith("arm_"):
                # Hands spread gently wider as the dark orb grows between them.
                s = 1.0 if "right" in key else -1.0
                keys[t] = (pose[0] + 1.1 * s * grow + jolt * 0.4, pose[1] + jolt * 0.3, pose[2] + 0.5 * grow)
            else:
                keys[t] = (
                    pose[0] * breath + jolt,
                    pose[1] * breath + jolt * 0.5 * math.sin(i * 1.7 + n),
                    pose[2] * breath + jolt * 0.45 * math.cos(i * 2.3 + n),
                )
            t, i = t + 0.075, i + 1
        keys[WAIT] = pose
        p.flow(_bone(key), keys, late, what)
    # Wide evil grin & narrowed playful squint throughout the hold.
    for side in ("right", "left"):
        p.snap(f"half_eyelid_{side}", {0: (0, 0, 0), 0.14: (0, 0, -0.2)})
    p.snap("mouth_closed", {0: (0, 0, 0), 0.14: (0, 0, 0.2)})
    p.snap("mouth_open", {0: (0, 0, 0), 0.14: (0, 0, -0.2)})
    return p


def release():
    p = model(OUT)
    for key, (pose, _, _, what) in POSES.items():
        p.flow(_bone(key), {0: pose, OUT: (0, 0, 0)}, 0, what)
    for side in ("right", "left"):
        p.snap(f"half_eyelid_{side}", {0: (0, 0, -0.2), OUT: (0, 0, 0)})
    p.snap("mouth_closed", {0: (0, 0, 0.2), OUT: (0, 0, 0)})
    p.snap("mouth_open", {0: (0, 0, -0.2), OUT: (0, 0, 0)})
    return p


if __name__ == "__main__":
    release().write(CLIP, "animation.companions_gengar.release")
    p = hold()
    p.write(CLIP, "animation.companions_gengar.hold")
    print("Wrote hold & release to", CLIP.relative_to(ROOT))
    if len(sys.argv) > 1:
        out = Path(sys.argv[1])
        out.mkdir(parents=True, exist_ok=True)
        p.stage(eye=(-3.8, 3.3, 1.5), look=(0, 0.1, 0.9), width=360, height=360)
        for f in (0, 8, 24, 48):
            p.shoot(f, str(out / f"gengar_{f:03d}.png"))
