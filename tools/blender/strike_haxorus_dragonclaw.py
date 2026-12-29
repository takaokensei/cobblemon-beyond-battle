"""Haxorus draws back its weight, then brings one arm down for Dragon Claw.

    ~/bpy/bin/python tools/blender/strike_haxorus_dragonclaw.py docs/experiments/strike-haxorus
"""
import sys
from pathlib import Path
sys.path.insert(0, str(Path(__file__).parent))
from charge_rig import strike
from pokemon import Pokemon

JAR = Path(__file__).resolve().parents[2] / "local/cobblemon.jar"
IMPACT = 1.2
# Bone: (turn while gathering, turn at impact), in the model's axes.
TURNS = {
    "torso": ((14, 0, -7), (-24, 0, 14)),
    "torso3": ((8, 0, -4), (-14, 0, 8)),
    "chest": ((-8, 0, 0), (16, 0, 0)),
    "neck": ((-9, 0, -5), (18, 0, 6)),
    "neck2": ((-8, 0, -4), (15, 0, 4)),
    "neck3": ((-6, 0, -3), (11, 0, 3)),
    "head": ((-10, 0, -8), (20, 0, 12)),
    "tail": ((8, 0, -6), (-12, 0, 9)),
    "tail2": ((5, 0, -4), (-8, 0, 6)),
    "tail3": ((4, 0, -3), (-6, 0, 4)),
    "tail4": ((3, 0, -2), (-4, 0, 3)),
}
# The hips draw back, rise, and then drive forward and down through the hit.
MOVES = {"body": ((0, -0.24, 0.14), (0, 0.40, -0.10))}
STAY = ((0, 0, 0), (0, 0, 0))
# Feet remain planted. The right claw reaches up and back, then down and forward.
REACHES = [
    ("foot_left", ["leg_left", "leg_left2"], STAY, True),
    ("foot_right", ["leg_right", "leg_right2"], STAY, True),
    ("hand_right", ["arm_right", "arm_right_elbow", "arm_right2"],
     ((-0.20, -0.35, 0.65), (-0.15, 0.95, -0.42)), False),
]
VIEWS = {
    "side": ((7.2, 1.25, 2.45), (0, 0.4, 1.2)),
    "behind": ((-3.6, -8.8, 5.8), (0, 0.4, 1.35)),
}

if __name__ == "__main__":
    strike(__file__, lambda: Pokemon(JAR, "0612_haxorus", "ground_idle_placeholder"), IMPACT,
           TURNS, MOVES, REACHES, views=VIEWS, out=(sys.argv[1:] or [None])[0])
