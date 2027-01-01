"""Toxtricity strums its chest like a guitar, then snaps the last chord into Thundershock."""
import sys
import zipfile
from pathlib import Path

sys.path.insert(0, str(Path(__file__).parent))
from charge_rig import strike
from pokemon import Pokemon

JAR = Path(__file__).resolve().parents[2] / "local/cobblemon.jar"
IMPACT = 1.22

# Gather back across its strings, then drive forward on the electric down-strum.
TURNS = {
    "waist": ((2, 0, -2), (12, 0, 4)),
    "torso": ((8, 0, -2), (16, 0, 5)),
    "spine2": ((5, 0, -2), (12, 0, 5)),
    "spine1": ((3, 0, -1), (10, 0, 4)),
    "chest": ((8, 0, -2), (14, 0, 5)),
    "neck1": ((2, 0, 0), (9, 0, 0)),
    "neck2": ((1, 0, 0), (8, 0, 0)),
    "head": ((-3, 0, -4), (-8, 0, 4)),
    "arm_right1": ((-10, 0, -8), (10, 0, 8)),
    "arm_right2": ((-8, 0, -10), (12, 0, 8)),
    "arm_right3": ((-5, 0, -5), (8, 0, 6)),
    "wrist_right": ((0, 0, -6), (0, 0, 10)),
    "hand_right": ((0, 0, -4), (0, 0, 6)),
    "arm_left1": ((5, 0, 8), (-4, 0, -5)),
    "arm_left2": ((3, 0, 5), (-5, 0, -6)),
    "arm_left3": ((0, 0, 3), (-4, 0, -4)),
    "wrist_left": ((0, 0, 4), (0, 0, -5)),
    "hand_left": ((0, 0, 4), (0, 0, -4)),
    "finger_right1": ((0, 0, 0), (0, 0, 12)),
    "finger_right2": ((0, 0, 0), (0, 0, 8)),
    "finger_right3": ((0, 0, 0), (0, 0, -8)),
    "finger_right4": ((0, 0, 0), (0, 0, -12)),
    "finger_left1": ((0, 0, -8), (0, 0, 0)),
    "finger_left2": ((0, 0, -6), (0, 0, 0)),
    "finger_left3": ((0, 0, 6), (0, 0, 0)),
    "finger_left4": ((0, 0, 8), (0, 0, 0)),
}
MOVES = {"body": ((0, -0.08, 0), (0, 0.28, 0))}
STAY = ((0, 0, 0), (0, 0, 0))
# Keep both feet planted, fret with the left hand, and bring the right hand across the chest.
REACHES = [
    ("foot_left", ["leg_left", "leg_left2"], STAY, True),
    ("foot_right", ["leg_right", "leg_right2"], STAY, True),
    ("hand_left", ["arm_left1", "arm_left2", "arm_left3", "wrist_left"],
     ((0.35, 0.02, 0.50), (0.30, 0.10, 0.38)), False),
    ("hand_right", ["arm_right1", "arm_right2", "arm_right3", "wrist_right"],
     ((-0.10, -0.10, 0.45), (-0.80, 0.20, 0.42)), False),
]
VIEWS = {
    "front": ((1.0, 5.0, 2.1), (0, 0, 0.85)),
    "behind": ((-3.8, -4.5, 3.3), (0, 0, 0.85)),
}


def make():
    # Toxtricity's model, texture and idle use the form name in the jar; Pokemon expects the species name.
    original_read = zipfile.ZipFile.read
    root = "assets/cobblemon/bedrock/pokemon/"
    animation = f"{root}animations/0849_toxtricity/toxtricity_amped.animation.json"
    texture = "assets/cobblemon/textures/pokemon/0849_toxtricity/toxtricity_amped.png"
    aliases = {
        f"{root}animations/0849_toxtricity/toxtricity.animation.json": animation,
        "assets/cobblemon/textures/pokemon/0849_toxtricity/toxtricity.png": texture,
    }

    def read(pack, name, *args, **kwargs):
        data = original_read(pack, aliases.get(name, name), *args, **kwargs)
        if name == f"{root}animations/0849_toxtricity/toxtricity.animation.json":
            return data.replace(b"animation.toxtricity_amped.", b"animation.toxtricity.")
        return data

    zipfile.ZipFile.read = read
    try:
        return Pokemon(JAR, "0849_toxtricity", "ground_idle", model="toxtricity_amped")
    finally:
        zipfile.ZipFile.read = original_read


if __name__ == "__main__":
    strike(__file__, make, IMPACT, TURNS, MOVES, REACHES,
           views=VIEWS, out=(sys.argv[1:] or [None])[0])
