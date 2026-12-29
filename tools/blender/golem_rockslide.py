"""Run blender -b --factory-startup -P tools/blender/golem_rockslide.py -- /tmp/golem"""
import os
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from pokemon import Pokemon

ROOT = Path(__file__).resolve().parents[2]
CLIP = ROOT / "src/main/resources/assets/companions/bedrock/animations/companions_golem.animation.json"
p = Pokemon(Path(os.getenv("COBBLEMON_JAR", ROOT / "local/cobblemon.jar")), "0076_golem")
# The 1.8.4 server reports impact=21 end=58. Pose over ground_idle at 20 Hz.
p.seconds = 58 / 20


def track(bone, poses, mirror=1, delay=0, channel="turn"):
    keys = {0: (0, 0, 0), p.seconds: (0, 0, 0)}
    for tick, (x, y, z) in poses.items():
        keys[tick / 20] = (x, mirror * y, mirror * z)
    p.flow(bone, keys, late=delay / 20, what=channel)


# RockSlide.kt starts the first fall ten ticks before contact (21 - 10).
# Keep both feet planted. The shoulders lead the elbows on the lift.
track("torso", {3: (0, -1.9, -0.3), 7: (0, 0.7, 0.3), 9: (0, 0.3, 0),
                11: (0, -2.31, -0.8), 14: (0, -1, -0.4), 17: (0, -1.8, -0.5),
                21: (0, -0.6, 0), 25: (0, -1.6, -0.4), 36: (0, -1, 0),
                44: (0, 0.3, 0)}, channel="move")
track("torso", {3: (10, -5, 3), 7: (-14, 0, 0), 9: (-6, 0, 0), 11: (13, 0, 0),
                14: (6, 0, 0), 17: (11, 0, 0), 21: (3, 0, 0), 25: (9, 0, 0),
                32: (7, -5, 3), 37: (4, 5, -3), 42: (-3, -3, 2), 47: (2, 1, -1)})
track("head", {3: (-6, 4, -2), 8: (9, 0, 0), 12: (-12, 0, 0), 16: (-6, 0, 0),
               22: (-9, 0, 0), 26: (-5, 0, 0), 34: (-3, 6, -3), 39: (0, -5, 3),
               44: (4, 2, -2), 49: (-2, 0, 0)})
track("jaw", {3: (-3, 0, 0), 8: (18, 0, 0), 11: (25, 0, 0), 16: (4, 0, 0),
              22: (10, 0, 0), 31: (-3, 0, 0), 44: (3, 0, 0)})

for side, sign in (("left", 1), ("right", -1)):
    track(side + "_upper_arm", {
        3: (-13, -13, 10), 7: (-22, 9, -87), 9: (-12, 24, -72), 11: (10, 44, 26),
        14: (5, 36, 13), 17: (8, 39, 22), 21: (1, 30, 6), 26: (7, 36, 19),
        32: (3, 20, 7 + sign * 10), 37: (1, 14, 4 - sign * 9),
        42: (-6, -9, -12 + sign * 5), 47: (2, 5, 6), 52: (-1, -2, -2)}, sign)
    track(side + "_lower_arm", {
        3: (0, -18, 9), 7: (0, -32, -14), 9: (0, -19, -8), 10.5: (0, -13, 5),
        14: (2, -6, -4), 17: (0, -10, 0), 21: (0, -4, -7), 26: (0, -11, 3),
        33: (0, 5, -9), 38: (0, -9, 6), 43: (0, 7, -5), 48: (0, -3, 3)}, sign, 0.5)
    track(side + "_hand", {3: (0, -6, 10), 7: (5, -9, -17), 10: (0, -8, 12),
                           14: (-5, 2, -9), 18: (0, 0, 6), 22: (-3, 0, -5),
                           28: (0, 0, 5), 34: (2, 0, -13), 39: (-2, 0, 12),
                           44: (0, 0, -8), 49: (0, 0, 4)}, sign, 1)
    track(side + "_middle_finger", {3: (0, 0, 15), 8: (0, 0, -28), 11: (0, 0, 21),
                                    25: (0, 0, 9), 36: (0, 0, -10), 45: (0, 0, 5)}, sign)

p.write(CLIP, "animation.companions_golem.rockslide", p.seconds)
if "--" in sys.argv:
    out = Path(sys.argv[sys.argv.index("--") + 1])
    out.mkdir(parents=True, exist_ok=True)
    for name, eye in (("side", (-5.5, 2.5, 1.4)), ("front", (-1.6, 6.2, 1.4))):
        p.stage(eye=eye, look=(0, 0, 1.14), width=384, height=288)
        for tick in (0, 3, 7, 9, 10, 11, 14, 21, 26, 32, 37, 58):
            p.shoot(tick, str(out / f"{name}_{tick:02}.png"))
