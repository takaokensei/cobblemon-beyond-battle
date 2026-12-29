"""Alakazam uses Psybeam: it crosses its spoons, then pushes them toward the target.

    python tools/blender/strike_alakazam_psybeam.py [folder for preview pictures]
"""
import sys
from pathlib import Path
from types import SimpleNamespace
import zipfile

sys.path.insert(0, str(Path(__file__).parent))
import pokemon as pokemon_loader
from charge_rig import strike

JAR = Path(__file__).resolve().parents[2] / "local/cobblemon.jar"
IMPACT = 1.43

# Model/animation files for Alakazam are sex-specific in Cobblemon. The shared loader asks
# for a generic animation name, so this local archive adapter points it at the male clip
# and adapts its animation key; the geometry and texture still come from alakazam_male.
_zip_file = zipfile.ZipFile


class _AlakazamArchive:
    def __init__(self, jar):
        self.archive = _zip_file(jar)

    def read(self, name):
        if name.endswith("/0065_alakazam/alakazam.animation.json"):
            male = name.replace("/alakazam.animation.json", "/alakazam_male.animation.json")
            return self.archive.read(male).replace(b"alakazam_male", b"alakazam")
        return self.archive.read(name)


def alakazam():
    old_zipfile = pokemon_loader.zipfile
    pokemon_loader.zipfile = SimpleNamespace(ZipFile=_AlakazamArchive)
    try:
        return pokemon_loader.Pokemon(JAR, "0065_alakazam", "ground_idle", model="alakazam_male")
    finally:
        pokemon_loader.zipfile = old_zipfile


# The hips and chest wind back while the head stays on the target; they drive forward at the hit.
TURNS = {
    "hips": ((-10, 0, -14), (18, 0, 22)),
    "lower_torso": ((8, 0, -10), (-16, 0, 18)),
    "upper_torso": ((12, 0, -16), (-20, 0, 24)),
    "head": ((-5, 0, 18), (12, 0, -24)),
    "spoon_left": ((0, 0, 18), (0, 0, -12)),
    "spoon_right": ((0, 0, -18), (0, 0, 12)),
}
MOVES = {"body": ((0, -0.12, -0.03), (0, 0.19, -0.02))}
STAY = ((0, 0, 0), (0, 0, 0))
REACHES = [
    ("foot_left", ["left_upper_leg", "left_lower_leg"], STAY, True),
    ("foot_right", ["right_upper_leg", "right_lower_leg"], STAY, True),
    ("hand_left", ["left_upper_arm", "left_lower_arm"], ((0.55, 0.3, 0.35), (-0.2, 1.05, 0.32)), False),
    ("hand_right", ["right_upper_arm", "right_lower_arm"], ((-0.45, 0.3, 0.18), (0.2, 1.05, 0.32)), False),
]
VIEWS = {
    "side": ((4.4, 1.4, 2.1), (0, 0.15, 1.0)),
    "behind": ((-2.3, -3.7, 3.0), (0, 0.1, 1.0)),
}

if __name__ == "__main__":
    strike(__file__, alakazam, IMPACT, TURNS, MOVES, REACHES,
           views=VIEWS, out=(sys.argv[1:] or [None])[0])
