"""Gyarados winds its tail around the base of a low coil, then shoots straight up.

    python tools/blender/strike_gyarados_waterfall.py [preview folder]
"""
import json
import sys
from pathlib import Path

from charge_rig import strike
from pokemon import Pokemon

JAR = Path(__file__).resolve().parents[2] / "local/cobblemon.jar"
IMPACT = 1.4
TURNS = {
    "neck1": ((28, 0, 18), (-22, 0, 0)),
    "neck2": ((22, 0, 18), (-19, 0, 0)),
    "neck3": ((-10, 0, 8), (15, 0, 0)),
    "neck4": ((-58, 0, -12), (32, 0, 0)),
    "neck5": ((-48, 0, -22), (55, 0, 0)),
    "head": ((62, 0, -10), (-14, 0, 0)),
    "jaw": ((18, 0, 0), (-10, 0, 0)),
    "segment": ((0, 0, 10), (6, 0, 0)),
    "segment2": ((0, 0, 18), (17, 0, 0)),
    "segment3": ((0, 0, 20), (34, 0, 0)),
    "segment4": ((0, 0, 20), (6, 0, 0)),
    "segment5": ((0, 0, 12), (9, 0, -25)),
    "segment6": ((0, 0, 22), (0, 0, 0)),
    "segment7": ((0, 0, 27), (8, 0, 20)),
    "segment8": ((0, 0, 26), (-4, 0, 5)),
    "segment9": ((0, 0, 24), (-22, 0, 0)),
    "tail1": ((-10, 0, 16), (-32, 0, 0)),
}
MOVES = {"body": ((0, -0.55, 0.4), (0, 0.35, 4.98))}
VIEWS = {
    "side": ((15, 8, 5), (0, -0.7, 4.35)),
    "behind": ((-10, -15, 10), (0, -0.7, 4.35)),
}

if __name__ == "__main__":
    strike(__file__, lambda: Pokemon(JAR, "0130_gyarados", model="gyarados_male"),
           IMPACT, TURNS, MOVES, views=VIEWS, out=(sys.argv[1:] or [None])[0])

    # Keep the two-space indentation of the existing Gyarados clips.
    path = JAR.parents[1] / "src/main/resources/assets/companions/bedrock/animations/companions_gyarados.animation.json"
    path.write_text(json.dumps(json.loads(path.read_text()), indent=2) + "\n")
