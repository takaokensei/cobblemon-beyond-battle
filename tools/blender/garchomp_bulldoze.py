"""blender -b --factory-startup -P tools/blender/garchomp_bulldoze.py -- /tmp/bulldoze"""
import math
from pathlib import Path
import sys

sys.path.insert(0, str(Path(__file__).resolve().parent))
from pokemon import Pokemon

ROOT = Path(__file__).resolve().parents[2]
CLIP = ROOT / "src/main/resources/assets/companions/bedrock/animations/companions_garchomp.animation.json"
OUT = Path(sys.argv[sys.argv.index("--") + 1]) if "--" in sys.argv else None
ZERO = (0, 0, 0)


def model(ticks):
    p = Pokemon(ROOT / "local/cobblemon.jar", "0445_garchomp", model="garchomp_male")
    p.seconds = ticks / 20
    return p


def export(p, name, frames):
    p.write(CLIP, "animation.companions_garchomp." + name, p.seconds)
    if OUT:
        OUT.mkdir(exist_ok=True, parents=True)
        p.stage(eye=(-5.5, 7.5, 2.2), look=(0, 0, 1.55), width=360, height=288)
        for tick in frames:
            p.shoot(tick, str(OUT / f"{name}_{tick:03}.png"))


def bulldoze():
    # Cobblemon lifts root_part until tick 6. Pivot above the planted leg so
    # the downward swing meets the actor quake, before the target shakes at 8.
    p = model(27)

    def track(bone, poses, sign=1, channel="turn"):
        keys = {0: ZERO, p.seconds: ZERO}
        for tick, (x, y, z) in poses.items():
            keys[tick / 20] = (x, y * sign, z * sign)
        p.flow(bone, keys, what=channel)

    track("torso2", {1: (8, -4, 2), 3.4: (-34, 3, -4), 4: (-30, 1, -2),
                     6: (43, 0, 0), 7: (42, 0, 0), 9: (29, 0, 0), 11: (37, 0, 0),
                     15: (20, 7, -5), 18: (8, -8, 5), 21: (-5, 4, -2), 24: (3, -2, 1)})
    track("neck", {2: (-4, 0, 0), 4: (20, 0, 0), 6: (-29, 0, 0), 8: (-34, 0, 0),
                   12: (-26, 0, 0), 16: (-14, -6, 2), 19: (-5, 9, -4), 22: (5, -4, 2)})
    track("jaw", {2: (-8, 0, 0), 5: (22, 0, 0), 8: (-9, 0, 0), 13: (9, 0, 0), 19: (-6, 0, 0)})
    track("leg_right0", {1: (3, 0, 0), 4: (32, -8, 0), 6: (-4, 0, 0), 10: (-2, 0, 0), 18: ZERO})
    track("leg_right0", {3: (0, 3, -1), 4: (0, 5, -2), 6: (0, 1.85, -4),
                         13: (0, 1.85, -4), 17: (0, 2, -2), 20: ZERO}, channel="move")
    track("foot_right", {4: (-27, 0, 0), 6: (4, 0, 0), 14: (2, 0, 0), 18: (-5, 0, 0)})
    for side, s in (("left", 1), ("right", -1)):
        arm = "arm_" + side
        track(arm + "2", {1: (5, -4, 6), 3.7: (-38, 0, -115), 4.5: (-41, 25, -102),
                          6: (-43, 80, -45), 7: (-43, 79, -45), 9: (-30, 56, -33),
                          11: (-36, 63, -37), 15: (-23, 40, -24 + s * 12),
                          18: (-13, 19, -38 - s * 16), 21: (7, -6, 9), 24: (-4, 3, -6)}, s)
        track(arm + "3", {2: (6, 5, -10), 4: (0, 0, 40), 6: (10, -15, 70),
                          7: (10, -15, 70), 10: (5, -8, 42), 12: (9, -10, 53),
                          16: (3, -10, 18), 19: (-6, 8, 34), 22: (3, 2, -9)}, s)
        track("hand_" + side, {2: (0, 0, 12), 4.5: (0, 0, -23), 6: (0, 0, -50),
                               8: (0, 0, -46), 12: (0, 0, -31), 17: (0, 0, 13),
                               20: (0, 0, -18), 23: (0, 0, 9)}, s)
    for i, name in enumerate(("tail", "tail2", "tail3", "tail4")):
        track(name, {3 + i: (4, 7, 0), 7 + i: (10, -6, 0), 12 + i: (-1, 3, 0),
                     16 + i: (3, -7, 0), 20 + i: (-2, 5, 0)})
    export(p, "bulldoze", (0, 1, 3, 4, 5, 6, 7, 9, 11, 15, 18, 21, 26))


def charge():
    # ChargeUp removes hold on release or cancel. Unwind before the swing peaks.
    poses = {"torso2": (14, -6, 2), "neck": (-11, 5, 0), "jaw": (-9, 0, 0),
             "tail2": (4, 16, 0), "tail3": (-5, 10, 0)}
    for side, s in (("left", 1), ("right", -1)):
        poses["arm_" + side + "2"] = (-15, -16 * s, -24 * s)
        poses["arm_" + side + "3"] = (4, 12 * s, 13 * s)
    p = model(112)
    for i, (bone, pose) in enumerate(poses.items()):
        keys = {0: ZERO, 0.3: pose, p.seconds: pose}
        for t in range(9, 111, 3):
            power = min(1, t / 40)
            breath = 1 + 0.09 * math.sin(t * 0.22 - i * 0.3)
            keys[t / 20] = tuple(v * breath + power * 1.8 * math.sin(t + i + axis)
                                 for axis, v in enumerate(pose))
        p.flow(bone, keys)
    export(p, "hold", (0, 6, 23, 40, 75))
    p = model(3)
    for bone, pose in poses.items():
        p.flow(bone, {0: pose, p.seconds: ZERO})
    export(p, "release", (0, 1, 2, 3))


bulldoze()
charge()
