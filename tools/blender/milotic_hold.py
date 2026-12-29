"""Milotic gathers into a loose spiral before releasing Hydro Pump."""
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
sys.path.insert(0, str(Path(__file__).parent))
from pokemon import Pokemon
from charge_rig import run


TURNS = {
    # The middle of the body begins the coil; each section of the long tail
    # arrives later so the curve rolls outward instead of kinking in one place.
    "tail1": ((-2, 1, 12), 0.12, (1.2, 1.0, 2.0)),
    "tail2": ((-1, 1, 15), 0.18, (1.0, 1.0, 2.2)),
    "tail3": ((1, 0, 16), 0.24, (1.0, 1.2, 2.3)),
    "tail4": ((3, -1, 14), 0.30, (1.2, 1.0, 2.0)),
    "tail5": ((5, -1, 8), 0.34, (1.4, 1.0, 1.8)),
    "tail6": ((6, 0, -2), 0.38, (1.4, 1.2, 1.8)),
    "tail7": ((5, 1, -12), 0.42, (1.2, 1.2, 2.0)),
    "tail8": ((3, 1, -17), 0.46, (1.0, 1.2, 2.2)),
    "tail_fins": ((0, 0, 4), 0.30, (1.0, 1.0, 2.5)),
    # The neck draws back in a shallow S while the face remains visible.
    "neck": ((2, 0, 0), 0.08, (1.0, 0.8, 1.0)),
    "neck2": ((5, 0, -2), 0.12, (1.2, 0.8, 1.2)),
    "neck3": ((7, 0, -5), 0.16, (1.2, 0.8, 1.0)),
    "neck4": ((5, 0, -5), 0.20, (1.0, 0.8, 1.2)),
    "neck5": ((-2, 0, 2), 0.24, (1.0, 0.8, 1.2)),
    "head": ((-3, 0, 4), 0.30, (1.0, 0.8, 1.0)),
    # Four separate fin rays open like a fan and lag behind the tail.
    "tail_fin": ((-5, -25, -8), 0.38, (1.5, 2.0, 1.5)),
    "tail_fin2": ((-2, -12, -4), 0.40, (1.2, 1.5, 1.2)),
    "tail_fin3": ((2, 12, 4), 0.42, (1.2, 1.5, 1.2)),
    "tail_fin4": ((5, 25, 8), 0.44, (1.5, 2.0, 1.5)),
}

MOVES = {
    # Lift the last coil just clear of the ground as it gathers.
    "tail4": ((0, 0, 0.16), 0.28),
}


def make():
    p = Pokemon(ROOT / "local/cobblemon.jar", "0350_milotic", "ground_idle", model="milotic_male")
    p.seconds = 5.6
    return p


if __name__ == "__main__":
    args = sys.argv[sys.argv.index("--") + 1:] if "--" in sys.argv else []
    run(
        __file__,
        make,
        TURNS,
        MOVES,
        (),
        {
            "side": ((-5.8, 3.6, 2.3), (0, 0, 0.65)),
            "overhead": ((4.5, -5.0, 6.0), (0, 0, 0.55)),
        },
        args[0] if args else None,
    )
