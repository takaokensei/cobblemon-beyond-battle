"""Misdreavus pulls back, raises its trailing hair, and throws its head into Shadow Ball.

    ~/bpy/bin/python tools/blender/strike_misdreavus_shadowball.py -- docs/experiments/strike-misdreavus
"""
import shutil
import sys
import tempfile
from pathlib import Path

sys.path.insert(0, str(Path(__file__).parent))
from charge_rig import strike
from pokemon import Pokemon

JAR = Path(__file__).resolve().parents[2] / "local/cobblemon.jar"
IMPACT = 2.02
TURNS = {
    "torso": ((-7, 0, -5), (10, 0, 6)),
    "head": ((-17, 0, 0), (32, 0, 0)),
    "hair_back": ((-8, 0, 0), (12, 0, 0)),
    "hair_front_left": ((0, 0, -8), (0, 0, 14)),
    "hair_front_right": ((0, 0, 8), (0, 0, -14)),
    "hair_back_outer_left": ((0, 0, -12), (0, 0, 18)),
    "hair_back_outer_left2": ((0, 0, -15), (0, 0, 22)),
    "hair_back_outer_right": ((0, 0, 12), (0, 0, -18)),
    "hair_back_outer_right2": ((0, 0, 15), (0, 0, -22)),
}
MOVES = {
    "body": ((0, -0.12, 0), (0, 0.16, 0)),
    "head": ((0, -0.07, 0), (0, 0.12, 0)),
}
VIEWS = {
    "side": ((3.0, 1.75, 1.25), (0.0, 0.05, 0.82)),
    "behind": ((-1.8, -2.9, 2.0), (0.0, 0.05, 0.82)),
}


def main(output=None):
    args = (output,) if output else ()
    if args:
        output = Path(output).resolve()
        with tempfile.TemporaryDirectory(prefix="misdreavus-strike-") as preview:
            strike(__file__, lambda: Pokemon(JAR, "0200_misdreavus", "ground_idle"), IMPACT,
                   TURNS, MOVES, views=VIEWS, out=preview)
            output.mkdir(parents=True, exist_ok=True)
            shutil.copy2(Path(preview) / "strike_misdreavus_shadowball.jpg",
                         output / "misdreavus-shadowball.jpg")
    else:
        strike(__file__, lambda: Pokemon(JAR, "0200_misdreavus", "ground_idle"), IMPACT,
               TURNS, MOVES, views=VIEWS)


if __name__ == "__main__":
    args = sys.argv[sys.argv.index("--") + 1:] if "--" in sys.argv else sys.argv[1:]
    main((args or [None])[0])
