"""Yamper spins once, then pants happily while it waits.

    python tools/blender/habit_yamper.py [folder for preview pictures]
"""
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).parent))
from charge_rig import habit
from pokemon import Pokemon

JAR = Path(__file__).resolve().parents[2] / "local/cobblemon.jar"
SECONDS = 3.5
VIEWS = {
    "front": ((1.05, 3.05, 1.3), (0, 0, 0.72)),
    "behind": ((-1.4, -2.75, 1.95), (0, 0, 0.72)),
}


def make():
    p = Pokemon(JAR, "0835_yamper", "ground_idle")
    # The 360-degree endpoint equals idle orientation; holding it avoids an unwinding spin.
    p.flow("yamper", {0.0: (0, 0, 0), 1.4: (0, 360, 0), SECONDS: (0, 360, 0)})
    # The jaw starts after the turn and opens and closes for three short pants.
    p.flow("jaw", {
        0.0: (0, 0, 0), 1.35: (0, 0, 0),
        1.58: (45, 0, 0), 1.82: (0, 0, 0),
        2.08: (45, 0, 0), 2.32: (0, 0, 0),
        2.58: (45, 0, 0), 2.82: (0, 0, 0),
        3.08: (45, 0, 0), 3.32: (0, 0, 0), SECONDS: (0, 0, 0),
    })
    p.flow("jaw", {
        0.0: (0, 0, 0), 1.5: (0, 0, 0),
        1.58: (0, -3.0, -1.5), 1.82: (0, 0, 0),
        2.08: (0, -3.0, -1.5), 2.32: (0, 0, 0),
        2.58: (0, -3.0, -1.5), 2.82: (0, 0, 0),
        3.08: (0, -3.0, -1.5), 3.32: (0, 0, 0), SECONDS: (0, 0, 0),
    }, what="move")
    p.flow("tongue", {
        0.0: (0, 0, 0), 1.5: (0, 0, 0),
        1.62: (22, 0, 0), 1.82: (0, 0, 0),
        2.12: (22, 0, 0), 2.32: (0, 0, 0),
        2.62: (22, 0, 0), 2.82: (0, 0, 0),
        3.12: (22, 0, 0), 3.32: (0, 0, 0), SECONDS: (0, 0, 0),
    })
    p.flow("tongue", {
        0.0: (0, 0, 0), 1.5: (0, 0, 0),
        1.62: (0, -1.0, -3.0), 1.82: (0, 0, 0),
        2.12: (0, -1.0, -3.0), 2.32: (0, 0, 0),
        2.62: (0, -1.0, -3.0), 2.82: (0, 0, 0),
        3.12: (0, -1.0, -3.0), 3.32: (0, 0, 0), SECONDS: (0, 0, 0),
    }, what="move")
    p.flow("head", {
        0.0: (0, 0, 0), 1.35: (0, 0, 0),
        1.58: (-3, 0, 0), 1.82: (2, 0, 0),
        2.08: (-3, 0, 0), 2.32: (2, 0, 0),
        2.58: (-3, 0, 0), 2.82: (2, 0, 0),
        3.08: (-3, 0, 0), 3.32: (2, 0, 0), SECONDS: (0, 0, 0),
    })
    p.flow("tail", {
        0.0: (0, 0, 0), 1.35: (0, 0, 0),
        1.7: (0, 0, 14), 2.0: (0, 0, -14),
        2.3: (0, 0, 14), 2.6: (0, 0, -14),
        2.9: (0, 0, 14), 3.2: (0, 0, -10), SECONDS: (0, 0, 0),
    })
    return p


if __name__ == "__main__":
    habit(__file__, make, {}, views=VIEWS, out=(sys.argv[1:] or [None])[0], seconds=SECONDS)
