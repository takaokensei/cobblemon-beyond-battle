"""Pikachu while the trainer holds the key: it braces, trembles harder and harder, and waits for the word.

    python tools/blender/pikachu_hold.py [folder for preview pictures]

`hold` plays during the wait. `release` undoes it in the same 0.32 s in which the Thunderbolt clip curls up, so the
two add up to one steady pose. Both go on top of the idle pose.
"""
import math
import sys
from pathlib import Path
sys.path.insert(0, str(Path(__file__).parent))
from pokemon import Pokemon

ROOT = Path(__file__).resolve().parents[2]
CLIP = ROOT / "src/main/resources/assets/companions/bedrock/animations/companions_pikachu.animation.json"
IN, FULL, OUT = 0.35, 2.1, 0.32
WAIT = 5.6  # The server lets go after five seconds.

# bone: pose, tremble, delay, what. The same directions as the curl of the Thunderbolt clip, with the feet planted.
POSES = {
    "body": ((0, -0.7, 0.4), 0.10, 0, "move"),
    "torso": ((13, 0, 0), 1.6, 0, "turn"),
    "ftorso": ((13, 0, 0), 1.6, 0, "turn"),
    "torso2": ((8, 0, 0), 1.3, 0.01, "turn"),
    "ftorso2": ((8, 0, 0), 1.3, 0.01, "turn"),
    # The chest bends and the face stays up, looking at the target.
    "neck": ((-4, 0, 0), 1.0, 0.02, "turn"),
    "head": ((-11, 0, 0), 2.0, 0.03, "turn"),
    "tail": ((26, -30, 0), 2.6, 0.04, "turn"),
    "tail2": ((10, 0, 0), 3.0, 0.08, "turn"),
    "tail3": ((12, 0, 0), 3.8, 0.12, "turn"),
}
for side, s in (("right", 1), ("left", -1)):
    POSES[f"ear_{side}"] = ((-34, 0, -20 * s), 4.5, 0.05, "turn")
    POSES[f"ear_{side}2"] = ((-10, 0, 0), 3.0, 0.09, "turn")
    POSES[f"arm_{side}"] = ((-34, 6 * s, 30 * s), 3.2, 0.03, "turn")
    POSES[f"arm_{side}2"] = ((0, -22 * s, 0), 2.4, 0.05, "turn")
    POSES[f"leg_{side}"] = ((-6, 14 * s, 0), 0.5, 0, "turn")


def model(seconds):
    p = Pokemon(ROOT / "local/cobblemon.jar", "0025_pikachu", model="pikachu_male")
    p.seconds = seconds
    return p


def hold():
    p = model(WAIT)
    for n, (bone, (pose, shake, late, what)) in enumerate(POSES.items()):
        keys = {0: (0, 0, 0), 0.10: tuple(-0.12 * v for v in pose), IN: pose}
        t, i = IN + 0.1, 0
        while t < WAIT - 0.1:
            grow = min(1, (t - IN) / (FULL - IN))
            jolt = shake * (0.25 + 0.75 * grow) * (1 if i % 2 else -1)
            # A slow breath under the tremble keeps the long wait alive.
            deep = 1 + 0.10 * grow + 0.05 * math.sin(t * 4)
            keys[t] = (pose[0] * deep + jolt, pose[1] * deep + jolt * 0.6 * math.sin(i * 1.7 + n), pose[2] * deep + jolt * 0.5 * math.cos(i * 2.3 + n))
            t, i = t + 0.075, i + 1
        keys[WAIT] = pose
        p.flow(bone, keys, late, what)
    for side in ("right", "left"):
        p.snap(f"eye_emote_{side}", {0: (0, 0, 0), 0.12: (0, 0, 0.1)})
    return p


def release():
    p = model(OUT)
    for bone, (pose, _, _, what) in POSES.items():
        p.flow(bone, {0: pose, OUT: (0, 0, 0)}, 0, what)
    return p


if __name__ == "__main__":
    release().write(CLIP, "animation.companions_pikachu.release")
    p = hold()
    p.write(CLIP, "animation.companions_pikachu.hold")
    print("Wrote", CLIP.relative_to(ROOT))
    if len(sys.argv) > 1:
        p.stage(eye=(-2.1, 2.5, 1.2), look=(0, 0.0, 0.85), width=300, height=300)
        for f in (0, 3, 7, 14, 30, 44, 46, 48):
            p.shoot(f, str(Path(sys.argv[1]) / f"{f:03d}.png"))
