"""Electrode rolls back, then snaps its whole body forward for Thundershock.

    ~/bpy/bin/python tools/blender/strike_electrode_thundershock.py /tmp/strike-electrode-v1
"""
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).parent))
from charge_rig import strike
from pokemon import Pokemon

JAR = Path(__file__).resolve().parents[2] / "local/cobblemon.jar"
IMPACT = 1.22
TURNS = {
    "body": ((0, -5, -15), (0, 7, 22)),
}
MOVES = {
    "body": ((0, -0.12, 0.12), (0, 0.20, 0.12)),
}
VIEWS = {
    "front": ((2.0, 4.8, 2.0), (0, 0.15, 0.6)),
    "behind_above": ((-2.4, -4.8, 3.3), (0, 0.15, 0.6)),
}


if __name__ == "__main__":
    strike(
        __file__,
        lambda: Pokemon(JAR, "0101_electrode", "ground_idle"),
        IMPACT,
        TURNS,
        MOVES,
        views=VIEWS,
        out=(sys.argv[1:] or [None])[0],
    )
