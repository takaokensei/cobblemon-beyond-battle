"""Golem strains to lift an invisible boulder while the trainer holds G.

    python tools/blender/golem_hold.py [folder for preview pictures]

The 5.6 s hold stays alive after full strength at 2 s. Release unwinds the exact
final hold pose over 0.35 s as Rock Slide begins.
"""
import math
import sys
from pathlib import Path
sys.path.insert(0, str(Path(__file__).parent))
from pokemon import Pokemon

ROOT = Path(__file__).resolve().parents[2]
CLIP = ROOT / "src/main/resources/assets/companions/bedrock/animations/companions_golem.animation.json"
IN, FULL, OUT = 0.38, 2.0, 0.35
WAIT = 5.6
BASE_LIFT = (0, 0.2, 0)  # A tiny toe clearance, below one model pixel.

# pose, tremble, arrival delay, channel. Torso starts the lift, then arms,
# forearms and hands curl around the invisible weight in a staggered wave.
POSES = {
    # A near-invisible whole-body lift offsets toe flex so no cube crosses the floor plane.
    "body_move": ((0, 0.8, 0), 0.08, 0.0, "move"),
    "torso_move": ((0, -1.0, 0.15), 0.12, 0.0, "move"),
    "torso": ((13, 0, 0), 1.0, 0.0, "turn"),
    "head": ((-7, 0, 0), 1.1, 0.04, "turn"),
    "golem": ((0, 0, 0), 0.3, 0.01, "turn"),
}
for side, sign in (("left", 1), ("right", -1)):
    POSES[f"{side}_upper_arm"] = ((-22, 9 * sign, -87 * sign), 1.5, 0.08, "turn")
    POSES[f"{side}_lower_arm"] = ((0, -32 * sign, -14 * sign), 1.8, 0.13, "turn")
    POSES[f"{side}_hand"] = ((5, -9 * sign, -17 * sign), 2.1, 0.18, "turn")
    POSES[f"{side}_thumb"] = ((0, 0, 16 * sign), 2.5, 0.22, "turn")
    POSES[f"{side}_middle_finger"] = ((0, 0, -12 * sign), 2.5, 0.24, "turn")


def _bone(key):
    return key[:-5] if key.endswith("_move") else key


def model(seconds):
    p = Pokemon(ROOT / "local/cobblemon.jar", "0076_golem", "ground_idle")
    p.seconds = seconds
    return p


def hold():
    p = model(WAIT)
    for n, (key, (pose, shake, late, what)) in enumerate(POSES.items()):
        base = BASE_LIFT if key == "body_move" else (0, 0, 0)
        keys = {
            0: base,
            0.12: tuple(base[i] - 0.10 * (pose[i] - base[i]) for i in range(3)),
            IN: tuple(base[i] + 0.12 * (pose[i] - base[i]) for i in range(3)),
        }
        t, i = IN + 0.1, 0
        while t < WAIT - 0.1:
            # The silhouette is already distinct at 1 s; full lift lands at 2 s.
            # Account for each limb's arrival delay so every part reaches full
            # strength together at exactly 2 s while still starting in sequence.
            grow = min(1.0, max(0.0, (t + late - IN) / (FULL - IN)))
            grow = grow * grow * (3 - 2 * grow)
            jolt = shake * (0.16 + 0.84 * grow) * (1 if i % 2 else -1)
            breath = 1.0 + 0.11 * grow + 0.045 * math.sin(t * 3.5 + n * 0.3)
            keys[t] = (
                base[0] + (pose[0] - base[0]) * grow * breath + jolt,
                base[1] + (pose[1] - base[1]) * grow * breath + jolt * 0.45 * math.sin(i * 1.7 + n),
                base[2] + (pose[2] - base[2]) * grow * breath + jolt * 0.4 * math.cos(i * 2.1 + n),
            )
            t, i = t + 0.075, i + 1
        keys[max(IN, FULL - late)] = pose
        keys[WAIT] = pose
        p.flow(_bone(key), keys, late, what)
    return p


def release():
    p = model(OUT)
    for key, (pose, _, _, what) in POSES.items():
        end = BASE_LIFT if key == "body_move" else (0, 0, 0)
        p.flow(_bone(key), {0: pose, OUT: end}, 0, what)
    return p


if __name__ == "__main__":
    release().write(CLIP, "animation.companions_golem.release")
    p = hold()
    p.write(CLIP, "animation.companions_golem.hold")
    print("Wrote hold & release to", CLIP.relative_to(ROOT))
    if len(sys.argv) > 1:
        out = Path(sys.argv[1])
        out.mkdir(parents=True, exist_ok=True)
        p.stage(eye=(-3.5, 5.2, 1.8), look=(0, 0.0, 1.25), width=480, height=360)
        for f in (0, 20, 40, 112):
            p.shoot(f, str(out / f"golem_{f:03d}.png"))
        r = release()
        r.stage(eye=(-3.5, 5.2, 1.8), look=(0, 0.0, 1.25), width=480, height=360)
        r.shoot(0, str(out / "golem_release_000.png"))
        r.shoot(7, str(out / "golem_release_007.png"))
