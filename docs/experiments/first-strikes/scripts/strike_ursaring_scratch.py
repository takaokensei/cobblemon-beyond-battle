"""Ursaring rises, draws back one paw, and brings it down in a heavy Scratch.

    ~/bpy/bin/python tools/blender/strike_ursaring_scratch.py docs/experiments/strike-ursaring
"""
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).parent))
from charge_rig import strike
from pokemon import Pokemon

JAR = Path(__file__).resolve().parents[2] / "local/cobblemon.jar"
IMPACT = 1.2
TURNS = {
    "waist": ((5, 0, -8), (-4, 0, 10)),
    "torso": ((13, 0, -10), (-8, 0, 12)),
    "head": ((8, 0, 8), (-12, 0, -8)),
    "tail": ((0, 0, -18), (0, 0, 24)),
}
MOVES = {"body": ((0, -0.16, 0), (0, 0.5, 0.23))}
STAY = ((0, 0, 0), (0, 0, 0))
REACHES = [
    ("foot_left", ["leg_left", "knee_left", "foot_left"], STAY, True),
    ("foot_right", ["leg_right", "knee_right", "foot_right"], STAY, True),
    ("hand_right", ["shoulder_right", "arm_right", "arm_right2", "hand_right"],
     ((-0.05, -0.35, 0.65), (0.0, 0.85, -0.4)), False),
]
VIEWS = {
    "side": ((5.4, 1.8, 2.4), (0.0, 0.1, 1.15)),
    "behind": ((-2.8, -5.0, 3.5), (0.0, 0.1, 1.1)),
}


if __name__ == "__main__":
    args = sys.argv[sys.argv.index("--") + 1:] if "--" in sys.argv else sys.argv[1:]
    strike(__file__, lambda: Pokemon(JAR, "0217_ursaring", "ground_idle"), IMPACT,
           TURNS, MOVES, REACHES, views=VIEWS, out=(args or [None])[0])
