"""Chansey gathers the egg in its pouch, then launches it with both hands.

    python tools/blender/strike_chansey_eggbomb.py [folder for preview pictures]
"""
import sys
from pathlib import Path
sys.path.insert(0, str(Path(__file__).parent))
from charge_rig import strike
from pokemon import Pokemon

JAR = Path(__file__).resolve().parents[2] / "local/cobblemon.jar"
IMPACT = 1.8
# Bedrock model space: x pitches up, y rolls, z yaws left. Chansey faces +y.
TURNS = {
    "torso": ((0, 0, -40), (0, 0, 45)),
    "head": ((-16, 0, 12), (20, 0, -20)),
    "left_arm": ((-25, 0, -15), (-10, 0, -38)),
    "right_arm": ((-25, 0, 15), (-10, 0, 38)),
    "egg_body": ((0, 0, 0), (0, 0, 0)),
}
# The pouch and torso rock back, then Chansey leans into the throw.
MOVES = {
    "body": ((0, 0, 0), (0, 0, 0)),
    "egg_body": ((0, 0, 0), (0, 0.56, 0.08)),
}
STAY = ((0, 0, 0), (0, 0, 0))
# Keep both feet planted while the arms gather at the pouch and sweep forward together.
REACHES = [
    ("left_foot", ["left_foot"], STAY, True),
    ("right_foot", ["right_foot"], STAY, True),
]
VIEWS = {
    "side": ((3.8, 1.2, 1.7), (0, 0.1, 0.65)),
    "behind": ((-1.9, -3.1, 2.4), (0, 0.1, 0.65)),
}

if __name__ == "__main__":
    strike(__file__, lambda: Pokemon(JAR, "0113_chansey", "ground_idle"), IMPACT,
           TURNS, MOVES, REACHES, views=VIEWS, out=(sys.argv[1:] or [None])[0])
