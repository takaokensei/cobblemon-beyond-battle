"""Zoroark gathers a Shadow Ball with its claws curved around the space between them.

Run with Blender's Python from the repository root:
    blender -b --python tools/blender/zoroark_hold.py -- /tmp/zoroark-hold
"""
import subprocess
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).parent))
from charge_rig import fold, hold, release, run
from pokemon import Pokemon

ROOT = Path(__file__).resolve().parents[2]
JAR = ROOT / "local/cobblemon.jar"
TURNS = {
    "body": ((-7, 0, 0), 0.00, (1.0, 0, 0)),
    "waist": ((18, 0, 0), 0.02, (1.4, 0, 0)),
    "waist2": ((12, 0, 0), 0.04, (1.6, 0, 0)),
    "chest": ((-15, 0, 0), 0.06, (1.2, 0, 0)),
    "neck": ((-10, 0, 0), 0.08, (1.0, 0, 0)),
    "head": ((-7, 0, 0), 0.10, (1.0, 0, 0)),
    "arms": ((-24, 0, 0), 0.04, (1.2, 0, 0)),
    "arm_right": ((-16, 0, -28), 0.07, (0.8, 0, -1.2)),
    "arm_left": ((-16, 0, 28), 0.08, (0.8, 0, 1.2)),
    "arm_right1": ((-45, 0, -20), 0.12, (0.5, 0, -1.0)),
    "arm_left1": ((-45, 0, 20), 0.13, (0.5, 0, 1.0)),
    "arm_right2": ((-30, 0, 50), 0.16, (0.5, 0, 1.0)),
    "arm_left2": ((-30, 0, -50), 0.17, (0.5, 0, -1.0)),
    "ear_left": ((0, -8, 9), 0.14, (0, 2, 0)),
    "ear_right": ((0, 8, -9), 0.16, (0, 2, 0)),
    "legs": ((-3, 0, 0), 0.00, (0.5, 0, 0)),
    "leg_left": ((0, 0, -17), 0.01, (0, 1.2, 0)),
    "leg_right": ((0, 0, 17), 0.01, (0, -1.2, 0)),
    "leg_left2": ((-25, 0, 0), 0.02, (1.0, 0, 0)),
    "leg_right2": ((-25, 0, 0), 0.03, (1.0, 0, 0)),
    "foot_left": ((30, 0, 0), 0.05, (0.8, 0, 0)),
    "foot_right": ((30, 0, 0), 0.06, (0.8, 0, 0)),
    "jaw": ((14, 0, 0), 0.12, (0.5, 0, 0)),
    "jaw2": ((12, 0, 0), 0.14, (0.5, 0, 0)),
}

# The mane lifts from the neck in a delayed wave, then keeps a small uneven tremble.
for i, name in enumerate(("hair", "hair2", "hair3", "hair4", "hair5", "hair6", "hair7", "hair8", "hair9", "bead", "hair10", "hair11", "hair12")):
    TURNS[name] = ((-8 - min(i, 8) * 3, 0, (1 if i % 2 else -1) * 2), 0.08 + i * 0.035, (1.0, 0.4, 0.8))
for name, angle in (("hair3_point", -10), ("hair5_point1", 9), ("hair5_point2", -9),
                    ("hair6_point1", 8), ("hair6_point2", -8), ("hair6_point3", 7),
                    ("hair6_point4", -7), ("hair6_point5", 10), ("hair7_point1", -8), ("hair7_point2", 9)):
    TURNS[name] = ((angle, 0, angle * 0.35), 0.18, (1.0, 0.5, 0.8))

MOVES = {"body": ((0, 0.08, -0.12), 0.0)}
PLANTS = (
    ("locator_hand_primary", ("arm_right", "arm_right1", "arm_right2"), (-0.48, 0.65, 0.90), True),
    ("locator_hand_secondary", ("arm_left", "arm_left1", "arm_left2"), (0.48, 0.65, 0.90), True),
)
VIEWS = {
    "side": ((0, 8.0, 3.2), (0, 0, 1.5)),
    "high": ((-10.0, -13.0, 11.0), (0, -1.0, 3.5)),
}


def model():
    return fold(Pokemon(JAR, "0571_zoroark", "ground_idle"))


def proof_sheet(folder):
    folder.mkdir(parents=True, exist_ok=True)
    p = model()
    p.stage(eye=VIEWS["side"][0], look=VIEWS["side"][1], width=420, height=420)
    p.scene.cycles.samples = 8
    hold(p, TURNS, MOVES, PLANTS)
    for label, frame in (("before", 0), ("half", 20), ("full", 40)):
        p.shoot(frame, str(folder / f"zoroark_{label}.png"))

    p = model()
    p.stage(eye=VIEWS["side"][0], look=VIEWS["side"][1], width=420, height=420)
    p.scene.cycles.samples = 8
    release(p, TURNS, MOVES, PLANTS)
    p.shoot(4, str(folder / "zoroark_release.png"))

    p = model()
    p.stage(eye=VIEWS["high"][0], look=VIEWS["high"][1], width=420, height=420)
    p.scene.camera.data.lens = 20
    p.scene.cycles.samples = 8
    hold(p, TURNS, MOVES, PLANTS)
    p.shoot(40, str(folder / "zoroark_full_high.png"))

    names = [str(folder / f"zoroark_{name}.png") for name in
             ("before", "half", "full", "release", "full_high")]
    labels = ("before", "half charge", "full charge", "release", "full, high rear")
    args = [item for name, label in zip(names, labels) for item in ("-label", label, name)]
    subprocess.run(["montage", *args, "-font", "DejaVu-Sans", "-pointsize", "18", "-geometry", "420x420+8+8", "-tile", "3x2",
                    "-quality", "82", str(folder / "zoroark-hold-sheet.jpg")], check=True)


if __name__ == "__main__":
    run(__file__, model, TURNS, MOVES, PLANTS, VIEWS)
    output = Path(sys.argv[-1]) if len(sys.argv) > 1 and sys.argv[-1].startswith("/") else Path("/tmp/zoroark-hold")
    proof_sheet(output)
