"""Blastoise while the trainer holds G: braces low and wide while its cannons lock forward, tremble and build pressure.

    python tools/blender/blastoise_hold.py [folder for preview pictures]

`hold` plays during the wait. `release` undoes it over the same 0.35 s in which Hydro Pump begins, so both clips
add cleanly on top of `ground_idle`.
"""
import math
import sys
from pathlib import Path
sys.path.insert(0, str(Path(__file__).parent))
from pokemon import Pokemon

ROOT = Path(__file__).resolve().parents[2]
CLIP = ROOT / "src/main/resources/assets/companions/bedrock/animations/companions_blastoise.animation.json"
IN, FULL, OUT = 0.38, 2.20, 0.35
WAIT = 5.6  # The server releases automatically after five seconds.

# bone key: (pose, tremble, delay, kind).
POSES = {
    "torso": ((10, 0, 0), 0.7, 0.0, "turn"),
    "torso_move": ((0, -1.3, 0.9), 0.12, 0.0, "move"),
    "head": ((-10, 0, 0), 1.0, 0.02, "turn"),
    "tail_base": ((-8, 0, 0), 0.8, 0.03, "turn"),
    "tail_end": ((-10, 0, 0), 1.1, 0.06, "turn"),
}
for side, s in (("right", 1), ("left", -1)):
    POSES[f"arm_{side}"] = ((-18, 12 * s, 14 * s), 0.9, 0.03, "turn")
    POSES[f"elbow_{side}"] = ((0, -24 * s, 0), 1.0, 0.05, "turn")
    POSES[f"leg_{side}"] = ((-14, 10 * s, 0), 0.4, 0.0, "turn")
    POSES[f"knee_{side}"] = ((22, 0, 0), 0.5, 0.0, "turn")
    # Cannons slide slightly out and shudder violently as pressure climbs.
    POSES[f"shell_cannon_{side}"] = ((6, -4 * s, 0), 1.8, 0.02, "turn")
    POSES[f"cannon_{side}"] = ((0, 0, 0), 2.8, 0.01, "turn")
    POSES[f"cannon_{side}_move"] = ((0, 0, 1.1), 0.24, 0.01, "move")


def _bone(key):
    if key == "torso_move":
        return "torso"
    if key.endswith("_move"):
        return key[:-5]
    return key


def model(seconds):
    p = Pokemon(ROOT / "local/cobblemon.jar", "0009_blastoise")
    p.seconds = seconds
    return p


def hold():
    p = model(WAIT)
    for n, (key, (pose, shake, late, what)) in enumerate(POSES.items()):
        keys = {0: (0, 0, 0), 0.12: tuple(-0.10 * v for v in pose), IN: pose}
        t, i = IN + 0.1, 0
        while t < WAIT - 0.1:
            grow = min(1.0, (t - IN) / (FULL - IN))
            jolt = shake * (0.20 + 0.80 * grow) * (1 if i % 2 else -1)
            breath = 1.0 + 0.12 * grow + 0.06 * math.sin(t * 3.8)
            keys[t] = (
                pose[0] * breath + jolt,
                pose[1] * breath + jolt * 0.5 * math.sin(i * 1.9 + n),
                pose[2] * breath + jolt * 0.4 * math.cos(i * 2.3 + n),
            )
            t, i = t + 0.07, i + 1
        keys[WAIT] = pose
        p.flow(_bone(key), keys, late, what)
    return p


def release():
    p = model(OUT)
    for key, (pose, _, _, what) in POSES.items():
        p.flow(_bone(key), {0: pose, OUT: (0, 0, 0)}, 0, what)
    return p


if __name__ == "__main__":
    release().write(CLIP, "animation.companions_blastoise.release")
    p = hold()
    p.write(CLIP, "animation.companions_blastoise.hold")
    print("Wrote hold & release to", CLIP.relative_to(ROOT))
    if len(sys.argv) > 1:
        out = Path(sys.argv[1])
        out.mkdir(parents=True, exist_ok=True)
        p.stage(eye=(-5.4, 2.8, 2.2), look=(0, 0.0, 1.35), width=360, height=360)
        for f in (0, 8, 24, 48):
            p.shoot(f, str(out / f"blastoise_{f:03d}.png"))
