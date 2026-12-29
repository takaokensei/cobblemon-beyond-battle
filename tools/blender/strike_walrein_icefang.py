"""Walrein gathers its weight, lifts its tusks, then snaps its heavy head down for Ice Fang."""
import sys
from pathlib import Path
sys.path.insert(0, str(Path(__file__).parent))
from charge_rig import strike
from pokemon import Pokemon

JAR = Path(__file__).resolve().parents[2] / "local/cobblemon.jar"
IMPACT = 1.05
# World-space turns: x pitches up, y rolls, z yaws left. Walrein faces +y.
TURNS = {
    "torso": ((-3, 0, 0), (4, 0, 0)),
    "chest": ((-2, 0, 0), (3, 0, 0)),
    "neck": ((27, 0, 0), (-42, 0, 0)),
    "neck2": ((22, 0, 0), (-34, 0, 0)),
    "head": ((13, 0, 0), (-27, 0, 0)),
    "head_bottom": ((9, 0, 0), (-13, 0, 0)),
    "jaw": ((24, 0, 0), (-10, 0, 0)),
    "tail": ((8, 0, 0), (-10, 0, 0)),
    "tail_fins": ((10, 0, 0), (-12, 0, 0)),
    "flipper_left": ((0, 0, -7), (0, 0, 10)),
    "flipper_right": ((0, 0, 7), (0, 0, -10)),
}
# Pull the torso back, then drive it forward behind the descending tusks.
MOVES = {"body": ((0, -0.14, 0.05), (0, 0.23, 0.07))}
STAY = ((0, 0, 0), (0, 0, 0))
REACHES = [
    ("foot_left", ["leg_left"], STAY, True),
    ("foot_right", ["leg_right"], STAY, True),
    ("flipper_end_left", ["flipper_left"], STAY, True),
    ("flipper_end_right", ["flipper_right"], STAY, True),
]
VIEWS = {
    "side": ((6.8, 2.4, 2.6), (0, 0.2, 0.9)),
    "behind": ((-5.2, -6.0, 3.4), (0, 0.1, 0.85)),
}

if __name__ == "__main__":
    strike(__file__, lambda: Pokemon(JAR, "0365_walrein", "ground_idle"), IMPACT,
           TURNS, MOVES, REACHES, views=VIEWS, out=(sys.argv[1:] or [None])[0])
