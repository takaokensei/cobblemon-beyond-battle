"""Rhyhorn draws its horn up, gathers its weight, then drives its whole body forward.

    python tools/blender/strike_rhyhorn_hornattack.py [folder for preview pictures]
"""
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).parent))
from charge_rig import strike
from pokemon import Pokemon

JAR = Path(__file__).resolve().parents[2] / "local/cobblemon.jar"
IMPACT = 1.49
# Rhyhorn has no separate neck bone: torso carries the chest, then head_angle drives the horn.
# The whole body shifts its weight back and down, then forward and up into the ram.
TURNS = {
    "body": ((-5, 0, 0), (5, 0, 0)),
    "torso": ((14, 0, 0), (-6, 0, 0)),
    "head_angle": ((32, 0, 0), (-15, 0, 0)),
}
MOVES = {"body": ((0, -0.20, -0.02), (0, 0.55, 0.12))}
STAY = ((0, 0, 0), (0, 0, 0))
# Keep all four feet planted while the shoulder and horn drive through the hit.
REACHES = [
    ("left_front_foot", ["left_front_leg", "left_front_foot"], STAY, True),
    ("right_front_foot", ["right_front_leg", "right_front_foot"], STAY, True),
    ("left_back_foot", ["left_back_leg", "left_back_foot"], STAY, True),
    ("right_back_foot", ["right_back_leg", "right_back_foot"], STAY, True),
]
VIEWS = {
    "side": ((4.6, 1.8, 1.9), (0, 0.2, 0.75)),
    "behind": ((-2.8, -4.0, 2.6), (0, 0.1, 0.75)),
}

if __name__ == "__main__":
    strike(__file__, lambda: Pokemon(JAR, "0111_rhyhorn", "ground_idle", model="rhyhorn_male"),
           IMPACT, TURNS, MOVES, REACHES, views=VIEWS, out=(sys.argv[1:] or [None])[0])
