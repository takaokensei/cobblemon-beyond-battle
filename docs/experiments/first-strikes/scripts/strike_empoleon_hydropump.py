"""Empoleon gathers its wings, lifts its beak, then opens up into Hydro Pump.

    python tools/blender/strike_empoleon_hydropump.py [folder for preview pictures]
"""
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).parent))
from charge_rig import strike
from pokemon import Pokemon

JAR = Path(__file__).resolve().parents[2] / "local/cobblemon.jar"
IMPACT = 1.55
# Chest and head lean into the release; the beak lifts as the wings open.
TURNS = {
    "torso": ((-22, 0, -6), (24, 0, 8)),
    "waist": ((14, 0, 0), (-16, 0, 0)),
    "chest": ((-28, 0, -8), (32, 0, 10)),
    "head": ((-18, 0, -3), (26, 0, 4)),
    "jaw": ((0, 0, 0), (-14, 0, 0)),
    "arm_left": ((0, -34, 18), (0, 46, -8)),
    "arm_left2": ((0, -20, 12), (0, 30, -12)),
    "arm_right": ((0, 34, -18), (0, -46, 8)),
    "arm_right2": ((0, 20, -12), (0, -30, 12)),
}
# The hips gather back and low, then push the chest and beak toward the target.
MOVES = {"body": ((0, -0.36, 0.06), (0, 0.42, 0.10))}
STAY = ((0, 0, 0), (0, 0, 0))
REACHES = [
    ("foot_left", ["legs", "leg_left", "leg_left2"], STAY, True),
    ("foot_right", ["legs", "leg_right", "leg_right2"], STAY, True),
]
VIEWS = {
    "side": ((7.8, 2.8, 2.7), (0, 0.1, 0.85)),
    "behind": ((-4.0, -7.0, 4.4), (0, 0.1, 0.8)),
}

if __name__ == "__main__":
    strike(__file__, lambda: Pokemon(JAR, "0395_empoleon", "ground_idle_old"), IMPACT,
           TURNS, MOVES, REACHES, views=VIEWS, out=(sys.argv[1:] or [None])[0])
