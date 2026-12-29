"""Golem rises on both legs and drives both hands into the ground.

    python tools/blender/strike_golem_earthquake.py [preview folder]
"""
import sys
from pathlib import Path

from charge_rig import strike
from pokemon import Pokemon

JAR = Path(__file__).resolve().parents[2] / "local/cobblemon.jar"
IMPACT = 1.0
TURNS = {
    "body_roll": ((8, 0, 0), (-30, 0, 0)),
    "torso": ((18, 0, 0), (-6, 0, 0)),
    "head": ((-9, 0, 0), (31, 0, 0)),
    "jaw": ((-22, 0, 0), (0, 0, 0)),
}
MOVES = {"body": ((0, -0.10, 0.20), (0, 0.21, -0.075))}
STAY = (0, 0, 0)
REACHES = []
for side, sign in (("left", -1), ("right", 1)):
    REACHES.append((f"{side}_foot", (f"{side}_upper_leg", f"{side}_lower_leg"), (STAY, STAY), True))
    REACHES.append((f"{side}_hand", (f"{side}_upper_arm", f"{side}_lower_arm"),
                    ((-0.02 * sign, -0.40, 1.45), (-0.15 * sign, 0.82, -0.417)), True))

VIEWS = {
    "front": ((1.9, 5.1, 1.55), (0, 0.1, 1.15)),
    "behind": ((-5.1, -2.9, 3.8), (0, 0.1, 1.1)),
}

if __name__ == "__main__":
    strike(__file__, lambda: Pokemon(JAR, "0076_golem"), IMPACT,
           TURNS, MOVES, REACHES, views=VIEWS, out=(sys.argv[1:] or [None])[0])
