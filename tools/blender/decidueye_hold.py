"""Decidueye draws an invisible bow as the trainer charges Shadow Ball.

    python tools/blender/decidueye_hold.py [folder for preview pictures]
"""
import math
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).parent))
from pokemon import Pokemon

ROOT = Path(__file__).resolve().parents[2]
CLIP = ROOT / "src/main/resources/assets/companions/bedrock/animations/companions_decidueye.animation.json"
WAIT = 5.6
RELEASE = 0.35

# Rotation offsets from ground_idle. Each feather reaches the pose after the chest and wing roots.
POSES = {
    "body": ((0, 0, 0), 0.08, 0.025),
    "torso": ((0, 0, 0), 0.10, 0.035),
    "chest": ((0, 0, 0), 0.10, 0.035),
    "head": ((-8, -3, 0), 0.18, 0.055),
    "beak": ((0, 0, 0), 0.08, 0.060),
    "jaw": ((-9, 0, 0), 0.10, 0.060),
    "thigh_left": ((0, -8, -7), 0.12, 0.12),
    "thigh_right": ((0, 8, 7), 0.12, 0.12),
    "leg_left": ((-4, 0, -4), 0.10, 0.15),
    "leg_right": ((-4, 0, 4), 0.10, 0.15),
    "foot_left": ((-2, 0, -3), 0.08, 0.16),
    "foot_right": ((-2, 0, 3), 0.08, 0.16),
    "wing_open_left1": ((0, 0, -20), 0.20, 0.12),
    "wing_open_left2": ((0, 0, -18), 0.18, 0.16),
    "wing_open_left3": ((0, 0, -12), 0.16, 0.20),
    "wing_open_right1": ((0, 0, 38), 0.20, 0.12),
    "wing_open_right2": ((0, 0, 48), 0.18, 0.16),
    "wing_open_right3": ((0, 0, 32), 0.16, 0.20),
    "wing_open_right_hand": ((0, -5, 26), 0.12, 0.24),
    "wing_open_right_thumb": ((0, 0, -24), 0.12, 0.24),
    "wing_open_right_middle": ((0, -7, -8), 0.10, 0.26),
    "wing_open_right_pinkie": ((0, -5, 8), 0.10, 0.26),
    "tail1": ((-4, 0, -3), 0.10, 0.18),
    "tail2": ((7, 0, 5), 0.12, 0.22),
    "tail_feathers": ((0, 0, 7), 0.14, 0.25),
}


def model(seconds):
    p = Pokemon(ROOT / "local/cobblemon.jar", "0724_decidueye", "ground_idle")
    p.seconds = seconds
    return p


def scaled(pose, amount):
    return tuple(v * amount for v in pose)


def hold():
    p = model(WAIT)
    for index, (bone, (full, tremble, late)) in enumerate(POSES.items()):
        keys = {
            0.0: (0, 0, 0),
            0.10 + late * 0.25: scaled(full, -0.12),
            0.35 + late: scaled(full, 0.18),
            1.0 + late: scaled(full, 0.48),
            1.55 + late: scaled(full, 0.82),
            2.0 + late: full,
        }
        # A held archer keeps breathing. Slightly different rhythms stop the whole silhouette from locking.
        t = 2.20 + late
        step = 0
        while t < 5.25:
            phase = t * (2.9 + index * 0.07) + index * 0.83
            envelope = 0.45 + 0.55 * math.sin((t - 2.0) * math.pi / 3.6) ** 2
            flutter = tremble * envelope
            keys[round(t, 3)] = (
                full[0] + flutter * math.sin(phase),
                full[1] + flutter * 0.72 * math.sin(phase * 0.79 + 0.7),
                full[2] + flutter * 0.9 * math.cos(phase * 0.91),
            )
            t += 0.19 + (index % 3) * 0.012
            step += 1
        keys[5.45 + late * 0.2] = full
        keys[WAIT] = full
        p.flow(bone, keys, late=0)
    # Keep the spread toes planted through the brace; the idle model's toe tips start about one pixel low.
    for side in ("left", "right"):
        p.flow(f"foot_{side}", {0: (0, 2.5, 0), WAIT: (0, 2.5, 0)}, what="move")
    # Small trailing motion in the hood and back feathers, returning to the exact full pose at the last key.
    for side, sign in (("left", -1), ("right", 1)):
        for number, delay in (("1", 0.09), ("2", 0.15), ("3", 0.21)):
            name = f"shoulder_cloak_back_{side}{number}"
            if name in p.bones:
                p.flow(name, {
                    0: (0, 0, 0), 0.32 + delay: (0, 0, sign * 4),
                    1.0 + delay: (0, 0, sign * 12), 2.0 + delay: (0, 0, sign * 22),
                    2.8: (0, 0, sign * 23), 3.2: (0, 0, sign * 20),
                    4.0: (0, 0, sign * 24), 4.8: (0, 0, sign * 21),
                    5.45: (0, 0, sign * 22), WAIT: (0, 0, sign * 22),
                })
    return p


def release():
    p = model(RELEASE)
    p.seconds = RELEASE
    for bone, (full, _, _) in POSES.items():
        # The first release key is byte-for-byte the full hold pose; the draw collapses into the cast.
        p.flow(bone, {0: full, 0.07: scaled(full, 1.12), RELEASE: (0, 0, 0)}, late=0)
    for side in ("left", "right"):
        p.flow(f"foot_{side}", {0: (0, 2.5, 0), RELEASE: (0, 2.5, 0)}, what="move")
    for side, sign in (("left", -1), ("right", 1)):
        for number in ("1", "2", "3"):
            name = f"shoulder_cloak_back_{side}{number}"
            if name in p.bones:
                p.flow(name, {0: (0, 0, sign * 22), 0.09: (0, 0, sign * 17), RELEASE: (0, 0, 0)})
    return p


if __name__ == "__main__":
    hold().write(CLIP, "animation.companions_decidueye.hold", WAIT)
    release().write(CLIP, "animation.companions_decidueye.release", RELEASE)
    print("Wrote Decidueye hold & release to", CLIP.relative_to(ROOT))
    if len(sys.argv) > 1:
        out = Path(sys.argv[1])
        out.mkdir(parents=True, exist_ok=True)
        views = {
            "side": ((-9.0, 5.0, 4.1), (0, 0.0, 1.4)),
            "behind_above": ((8.0, -8.0, 7.5), (0, 0.0, 1.4)),
        }
        frames = (("before", 0), ("half", 20), ("full", 40), ("release", 47))
        for view, (eye, look) in views.items():
            preview = hold()
            preview.stage(eye=eye, look=look, width=360, height=360)
            preview.scene.cycles.samples = 24
            preview.scene.cycles.use_denoising = True
            for label, frame in frames[:-1]:
                preview.shoot(frame, str(out / f"decidueye_{view}_{label}.png"))
            snap = release()
            snap.stage(eye=eye, look=look, width=360, height=360)
            snap.scene.cycles.samples = 24
            snap.scene.cycles.use_denoising = True
            snap.shoot(4, str(out / f"decidueye_{view}_release.png"))
