"""Quagsire winds its body back, then spits a heavy Mud Bomb forward.

    python tools/blender/strike_quagsire_mudbomb.py [folder for preview pictures]
"""
import sys
from pathlib import Path
sys.path.insert(0, str(Path(__file__).parent))
from charge_rig import strike
from pokemon import Pokemon

JAR = Path(__file__).resolve().parents[2] / "local/cobblemon.jar"
IMPACT = 2.15
# Quagsire has no separate hip or neck bones: body is the hips, torso is the
# chest, and head supplies the neck motion. All three load the backward windup
# and then drive forward together when the effect lands.
TURNS = {
    "body": ((6, 0, 0), (-8, 0, 0)),
    "torso": ((18, 0, 0), (-22, 0, 0)),
    "head": ((-13, 0, 0), (17, 0, 0)),
    "arm_left": ((0, 10, -5), (0, -9, 5)),
    "arm_right": ((0, -10, 5), (0, 9, -5)),
}
# The body shifts back as it braces, then its weight travels forward into the spit.
MOVES = {
    "body": ((0, -0.18, 0.10), (0, 0.25, 0.0)),
    "head": ((0, -0.04, 0), (0, 0.11, 0)),
}
STAY = ((0, 0, 0), (0, 0, 0))
REACHES = [
    ("leg_left", ["leg_left"], STAY, True),
    ("leg_right", ["leg_right"], STAY, True),
]
VIEWS = {
    "side": ((3.0, 4.0, 1.7), (0, 0, 0.62)),
    "behind": ((-2.8, -4.1, 2.2), (0, 0, 0.62)),
}

if __name__ == "__main__":
    strike(__file__, lambda: Pokemon(JAR, "0195_quagsire", "ground_idle", model="quagsire_male"),
           IMPACT, TURNS, MOVES, REACHES, views=VIEWS, out=(sys.argv[1:] or [None])[0])
