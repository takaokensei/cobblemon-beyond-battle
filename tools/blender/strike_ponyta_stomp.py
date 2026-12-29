"""Ponyta rears, then drops both front hooves for Stomp.

    python tools/blender/strike_ponyta_stomp.py [folder for preview pictures]
"""
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).parent))
from charge_rig import strike
from pokemon import Pokemon

JAR = Path(__file__).resolve().parents[2] / "local/cobblemon.jar"
IMPACT = 1.20
# Bone turns in model space: x pitches up, y rolls, z yaws left. Ponyta faces +y.
TURNS = {
    "torso": ((42, 0, -8), (-20, 0, 8)),
    "neck": ((14, 0, 0), (-18, 0, 0)),
    "head": ((12, 0, -8), (-16, 0, 8)),
    "tail": ((0, 0, 16), (0, 0, -18)),
}
# Body draws back, then drives down and forward as the front hooves land.
MOVES = {"body": ((0, -0.20, 0.22), (0, 0.32, 0.00))}
STAY = ((0, 0, 0), (0, 0, 0))
REACHES = [
    ("locator_foot_primary1", ["leg_front_right", "leg_front_right_fire", "leg_front_right2", "leg_front_right3"],
     ((0, -0.16, 0.90), (0, 0.15, 0.0)), True),
    ("locator_foot_primary2", ["leg_front_left", "leg_front_left_fire", "leg_front_left2", "leg_front_left3"],
     ((0, -0.16, 0.90), (0, 0.15, 0.0)), True),
    ("locator_foot_secondary1", ["leg_back_right", "leg_back_right_fire", "leg_back_right2", "leg_back_right3"], STAY, True),
    ("locator_foot_secondary2", ["leg_back_left", "leg_back_left_fire", "leg_back_left2", "leg_back_left3"], STAY, True),
]
VIEWS = {
    "side": ((4.2, 1.4, 1.8), (0, 0.05, 0.8)),
    "behind": ((-3.2, -4.4, 2.7), (0, 0.0, 0.8)),
}

if __name__ == "__main__":
    strike(__file__, lambda: Pokemon(JAR, "0077_ponyta", "ground_idle"), IMPACT,
           TURNS, MOVES, REACHES, views=VIEWS, out=(sys.argv[1:] or [None])[0])
