"""Zapdos braces and snaps its wings open to charge a move.

Run with the Blender Python used by the companion animation tools:
    python tools/blender/zapdos_hold.py [folder for preview pictures]
"""
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).parent))
from charge_rig import run
from pokemon import Pokemon

ROOT = Path(__file__).resolve().parents[2]


def model():
    return Pokemon(ROOT / "local/cobblemon.jar", "0145_zapdos", "ground_idle")


# Charge turns use world-space degrees (x pitches, y rolls, z yaws). The closed
# wings are the visible Zapdos wing layer in ground_idle; fan both sides out in
# a quick two-part snap, with the secondary feathers following a fraction later.
TURNS = {
    "body": ((-5, 0, 0), 0.12, (0.7, 0.3, 0)),
    "torso": ((-8, 0, 0), 0.05, (1.2, 0.3, 0)),
    "neck": ((-7, 0, 0), 0.13, (1.6, 0.4, 0)),
    "head": ((-9, 0, 0), 0.18, (2.0, 0.4, 0)),
    "head_angle": ((-8, 0, 0), 0.24, (2.2, 0.4, 0)),
    "wing_closed_left": ((-12, 0, 48), 0.02, (0.9, 0.4, 1.0)),
    "wing_closed_left2": ((34, 0, -68), 0.10, (1.0, 0.3, 1.1)),
    "wing_closed_right": ((-12, 0, -48), 0.02, (0.9, 0.4, 1.0)),
    "wing_closed_right2": ((34, 0, 68), 0.10, (1.0, 0.3, 1.1)),
    "tail": ((-14, 0, 0), 0.16, (1.2, 0.4, 0)),
    "tail_outer": ((-12, 0, 0), 0.24, (1.4, 0.4, 0)),
    "leg_left": ((-9, 0, -5), 0.08, (0.6, 0.3, 0.4)),
    "leg_left2": ((17, 0, 0), 0.16, (0.8, 0.4, 0)),
    "knee_left": ((-18, 0, 0), 0.23, (0.7, 0.3, 0)),
    "foot_left": ((4, 0, 0), 0.31, (0.5, 0.2, 0)),
    "leg_right": ((-9, 0, 5), 0.08, (0.6, 0.3, -0.4)),
    "leg_right2": ((17, 0, 0), 0.16, (0.8, 0.4, 0)),
    "knee_right": ((-18, 0, 0), 0.23, (0.7, 0.3, 0)),
    "foot_right": ((4, 0, 0), 0.31, (0.5, 0.2, 0)),
}

# Feet remain at their idle world positions while the body settles over them.
PLANTS = (
    ("foot_left", ("leg_left", "leg_left2", "knee_left"), (0, 0, 0), True),
    ("foot_right", ("leg_right", "leg_right2", "knee_right"), (0, 0, 0), True),
)


def main():
    out = sys.argv[-1] if len(sys.argv) > 1 and not sys.argv[-1].endswith(".py") else None
    run(__file__, model, TURNS, {"body": ((0, 0, 0.50), 0.0)}, PLANTS, {
        "front": ((-5.6, 3.0, 2.2), (0, 0.8, 1.4)),
        "back_high": ((-4.5, -5.0, 4.4), (0, 0.7, 1.4)),
    }, out)


if __name__ == "__main__":
    main()
