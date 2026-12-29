"""Venusaur while the trainer holds G: it digs its feet in, raises its head and opens the whole flower toward the sun.

    python tools/blender/venusaur_hold.py [folder for preview pictures]
"""
import math
import sys
from pathlib import Path
sys.path.insert(0, str(Path(__file__).parent))
from charge_rig import run
from pokemon import Pokemon

JAR = Path(__file__).resolve().parents[2] / "local/cobblemon.jar"
TURNS = {
    "torso": ((9, 0, 0), 0.0, (0.5, 0, 0)),
    "head": ((16, 0, 0), 0.16, (0.8, 0, 0)),
    "jaw_rotation": ((-24, 0, 0), 0.30, (2.0, 0, 0)),
    "tree3": ((-6, 0, 0), 0.20, (0, 1.2, 0)),
}
# Where each petal and leaf points, seen from above: 0 is the front, 90 is the right side.
PETALS = {"left_front": -30, "left_mid": -90, "left_back": -150, "right_front": 30, "right_mid": 90, "right_back": 150}
LEAVES = {"front": (0, 5), "back": (180, 4), "right": (90, 4), "left": (-90, 4)}


def lift(angle, degrees):
    """A turn that raises something which points to `angle`."""
    a = math.radians(angle)
    return degrees * math.cos(a), -degrees * math.sin(a), 0


for n, (name, angle) in enumerate(PETALS.items()):
    for i, up in ((1, 30), (2, 14), (3, 14), (4, 12)):
        bone = f"petal_{name}" + ("" if i == 1 else str(i))
        TURNS[bone] = (lift(angle, up), 0.18 + 0.05 * n + 0.07 * i, lift(angle, 1.2 + 0.5 * i))
for n, (name, (angle, count)) in enumerate(LEAVES.items()):
    for i in range(1, count + 1):
        bone = f"leaf_{name}" + ("" if i == 1 else str(i))
        TURNS[bone] = (lift(angle, 4 if i == 1 else 9), 0.30 + 0.05 * n + 0.06 * i, lift(angle, 1.6))
MOVES = {"body": ((0, -0.05, 0.04), 0.0)}
PLANTS = (
    ("foot_front_left", ("leg_front_left", "leg_front_left2"), (-0.10, 0.04, 0.05), True),
    ("foot_front_right", ("leg_front_right", "leg_front_right2"), (0.10, 0.04, 0.05), True),
    ("foot_back_left", ("leg_left", "knee_left"), (-0.08, -0.06, 0), True),
    ("foot_back_right", ("leg_right", "knee_right"), (0.08, -0.06, 0), True),
)
VIEWS = {"side": ((6.4, 3.4, 2.8), (0, 0, 1.4)), "behind": ((-3.4, -6.4, 4.8), (0, 0, 1.3))}

if __name__ == "__main__":
    run(__file__, lambda: Pokemon(JAR, "0003_venusaur", "ground_idle", model="venusaur_male"),
        TURNS, MOVES, PLANTS, VIEWS, *sys.argv[1:])
