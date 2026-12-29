"""Lucario while the trainer holds G: a deep lunge, turned side-on, with both paws drawn back around an aura at the hip.

    python tools/blender/lucario_hold.py [folder for preview pictures]
"""
import sys
from pathlib import Path
sys.path.insert(0, str(Path(__file__).parent))
from charge_rig import run
from pokemon import Pokemon

JAR = Path(__file__).resolve().parents[2] / "local/cobblemon.jar"
TURNS = {
    "torso": ((-10, 0, -20), 0.0, (0.6, 0, 0)),
    "torso2": ((-6, 0, -16), 0.08, (0.8, 0, 0)),
    "torso3": ((-4, 0, -16), 0.14, (0.8, 0, 0.8)),
    "neck": ((4, 0, 18), 0.10, (0, 0, 0)),
    "head": ((12, 0, 32), 0.18, (0.9, 0, 0)),
    "aura_sensor_left": ((0, 62, 0), 0.40, (0, 9, 0)),
    "aura_sensor_right": ((0, -62, 0), 0.44, (0, 9, 0)),
    "aura_sensor_back_left": ((-50, 24, 0), 0.48, (8, 0, 0)),
    "aura_sensor_back_right": ((-50, -24, 0), 0.52, (8, 0, 0)),
    "ear_left": ((14, 0, 0), 0.30, (2, 0, 0)),
    "ear_right": ((14, 0, 0), 0.34, (2, 0, 0)),
    "tail": ((-26, 0, 12), 0.24, (0, 0, 5)),
    "tail2": ((-16, 0, 8), 0.34, (0, 0, 7)),
    "tail3": ((-10, 0, 6), 0.44, (0, 0, 9)),
}
MOVES = {"body": ((0, -0.05, -0.36), 0.0)}
PLANTS = (
    ("foot_left", ("leg_left", "leg_left3", "leg_left4"), (-0.10, 0.50, 0), True),
    ("foot_right", ("leg_right", "leg_right3", "leg_right4"), (0.16, -0.48, 0.05), True),
    ("hand_right", ("arm_right", "arm_right2", "wrist_right"), (-0.10, -0.52, -0.22), False),
    ("hand_left", ("arm_left", "arm_left2"), (1.10, -0.10, -0.30), False),
)
VIEWS = {"side": ((4.6, 2.9, 1.9), (0, 0, 1.2)), "behind": ((3.6, -4.4, 3.6), (0, 0, 1.2))}

if __name__ == "__main__":
    run(__file__, lambda: Pokemon(JAR, "0448_lucario", "ground_idle"), TURNS, MOVES, PLANTS, VIEWS, *sys.argv[1:])
