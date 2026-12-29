"""Mewtwo while the trainer holds G: levitates smoothly upward, arms curled around gathered telekinetic pressure, tail rippling.

    python tools/blender/mewtwo_hold.py [folder for preview pictures]

`hold` plays during the wait. `release` unwinds cleanly in 0.35 s as Mewtwo's Psychic clip begins its gather.
"""
import math
import sys
from pathlib import Path
sys.path.insert(0, str(Path(__file__).parent))
from pokemon import Pokemon

ROOT = Path(__file__).resolve().parents[2]
CLIP = ROOT / "src/main/resources/assets/companions/bedrock/animations/companions_mewtwo.animation.json"
IN, FULL, OUT = 0.40, 2.20, 0.35
WAIT = 5.6  # The server releases automatically after five seconds.

POSES = {
    "body_move": ((0, 3.0, 0.4), 0.10, 0.0, "move"),
    "body": ((-3, 0, 0), 0.4, 0.0, "turn"),
    "torso": ((-4, 0, 0), 0.4, 0.01, "turn"),
    "torso2": ((-3, 0, 0), 0.5, 0.02, "turn"),
    "torso3": ((-2, 0, 0), 0.5, 0.03, "turn"),
    "neck": ((5, 0, 0), 0.5, 0.04, "turn"),
    "head": ((4, 0, 0), 0.7, 0.05, "turn"),
}
for side, s in (("right", 1), ("left", -1)):
    POSES[f"ear_{side}"] = ((10, 0, -4 * s), 0.8, 0.05, "turn")
    POSES[f"arm_{side}"] = ((-22, -26 * s, 38 * s), 1.0, 0.02, "turn")
    POSES[f"arm_{side}2"] = ((0, -44 * s, 0), 1.2, 0.04, "turn")
    POSES[f"hand_{side}"] = ((16, 0, 18 * s), 1.4, 0.06, "turn")
    for fg in ("thumb", "front", "back"):
        POSES[f"finger_{fg}_{side}"] = ((0, 10 * s, 8 * s), 1.2, 0.07, "turn")
    # Graceful relaxed legs hanging gently beneath the hovering pelvis.
    POSES[f"leg_{side}"] = ((10, 4 * s, 0), 0.35, 0.03, "turn")
    POSES[f"leg_{side}2"] = ((14, 0, 0), 0.35, 0.05, "turn")
    POSES[f"foot_{side}"] = ((18, 0, 0), 0.35, 0.07, "turn")
for i in range(9):
    bname = "tail" if i == 0 else f"tail{i + 1}"
    POSES[bname] = ((-8 if i % 2 == 0 else 10, 6 if i < 4 else -6, 0), 0.8 + 0.35 * i, 0.03 + 0.03 * i, "turn")


def _bone(key):
    return key[:-5] if key.endswith("_move") else key


def model(seconds):
    p = Pokemon(ROOT / "local/cobblemon.jar", "0150_mewtwo", "ground_idle")
    p.seconds = seconds
    return p


def hold():
    p = model(WAIT)
    for n, (key, (pose, shake, late, what)) in enumerate(POSES.items()):
        if _bone(key) not in p.bones:
            continue
        keys = {0: (0, 0, 0), 0.14: tuple(-0.08 * v for v in pose), IN: pose}
        t, i = IN + 0.1, 0
        while t < WAIT - 0.1:
            grow = min(1.0, (t - IN) / (FULL - IN))
            jolt = shake * (0.15 + 0.65 * grow) * (1 if i % 2 else -1)
            if key == "body_move":
                # Smoothly rises higher as charge builds, bobbing softly in mid-air.
                lift = 1.0 + 0.95 * grow + 0.18 * math.sin(t * 2.6)
                keys[t] = (0.0, pose[1] * lift, pose[2] * (0.8 + 0.2 * math.cos(t * 2.1)))
            elif key.startswith("tail"):
                wave = math.sin(t * 3.0 - n * 0.55)
                keys[t] = (pose[0] * (0.6 + 0.4 * grow) + 4.0 * wave, pose[1] * 0.5 + 3.5 * math.cos(t * 2.2 - n * 0.5), pose[2])
            else:
                hover = 1.0 + 0.14 * grow + 0.06 * math.sin(t * 3.1)
                keys[t] = (
                    pose[0] * hover + jolt * 0.5,
                    pose[1] * hover + jolt * 0.4 * math.sin(i * 1.6 + n),
                    pose[2] * hover + jolt * 0.35 * math.cos(i * 2.1 + n),
                )
            t, i = t + 0.08, i + 1
        keys[WAIT] = pose
        p.flow(_bone(key), keys, late, what)
    return p


def release():
    p = model(OUT)
    for key, (pose, _, _, what) in POSES.items():
        if _bone(key) not in p.bones:
            continue
        p.flow(_bone(key), {0: pose, OUT: (0, 0, 0)}, 0, what)
    return p


if __name__ == "__main__":
    release().write(CLIP, "animation.companions_mewtwo.release")
    p = hold()
    p.write(CLIP, "animation.companions_mewtwo.hold")
    print("Wrote hold & release to", CLIP.relative_to(ROOT))
    if len(sys.argv) > 1:
        out = Path(sys.argv[1])
        out.mkdir(parents=True, exist_ok=True)
        p.stage(eye=(-6.4, 3.8, 2.5), look=(0, 0.2, 1.85), width=360, height=360)
        for f in (0, 8, 24, 48):
            p.shoot(f, str(out / f"mewtwo_{f:03d}.png"))
