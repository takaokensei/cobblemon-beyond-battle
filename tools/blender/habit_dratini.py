"""Dratini rises into a question-mark curl and gives its ear fins a quick wiggle."""
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).parent))
from charge_rig import habit
from pokemon import FPS, Pokemon

JAR = Path(__file__).resolve().parents[2] / "local/cobblemon.jar"
# The tail follows the body in a delayed upward curl; the little wing fins answer last.
TURNS = {
    "body": ((2, 0, 0), 0.0, (0.7, 0, 0.4)),
    "neck": ((7, 0, 0), 0.08, (1.3, 0, 0.6)),
    "head": ((-5, 0, 0), 0.18, (1.2, 0, 0.7)),
    "segment1": ((-5, 0, 0), 0.08, (1.0, 0.3, 0.6)),
    "segment2": ((-8.4, 0, 0), 0.14, (1.2, 0.4, 0.7)),
    "segment3": ((-10.4, 0, 0), 0.20, (1.5, 0.5, 0.8)),
    "segment4": ((-10.4, 0, 0), 0.26, (1.6, 0.5, 0.9)),
    "segment5": ((-7.8, 0, 0), 0.32, (1.6, 0.5, 0.9)),
    "segment6": ((-2.8, 0, 0), 0.38, (1.5, 0.4, 0.8)),
    "segment7": ((5, 0, 0), 0.44, (1.3, 0.4, 0.7)),
    "segment8": ((6.4, 0, 0), 0.50, (1.2, 0.4, 0.7)),
    "wing_left": ((-8, 14, 26), 0.48, (-5, 18, 38)),
    "wing_right": ((-8, -14, -26), 0.54, (-5, -18, -38)),
}
VIEWS = {
    "front": ((2.8, 4.0, 2.0), (0, 0, 0.7)),
    "behind": ((-3.2, -4.2, 3.0), (0, 0, 0.7)),
}


def make():
    p = Pokemon(JAR, "0147_dratini", "ground_idle")
    write = p.write

    def write_with_floor_clearance(path, clip, seconds=None):
        # Cobblemon's resting Dratini clips one pixel below y=0; keep the pose grounded.
        duration = seconds or p.seconds
        for frame in range(round(duration * FPS) + 1):
            p.key("dratini", frame / FPS, move=(0, 1, 0))
        write(path, clip, seconds)

    p.write = write_with_floor_clearance
    return p

if __name__ == "__main__":
    habit(__file__, make, TURNS, views=VIEWS,
          out=(sys.argv[1:] or [None])[0], seconds=3.0)
