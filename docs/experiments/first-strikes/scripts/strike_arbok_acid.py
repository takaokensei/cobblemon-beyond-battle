"""Arbok gathers its hood, coils back, then sways and spits Acid.

    python tools/blender/strike_arbok_acid.py [folder for preview pictures]
"""
import json
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).parent))
from charge_rig import strike
from pokemon import Pokemon

JAR = Path(__file__).resolve().parents[2] / "local/cobblemon.jar"
IMPACT = 1.83
# Turns in model space: x pitches, y rolls, z yaws. Arbok's long coil winds away,
# then the raised hood and neck whip the snout forward at the spit.
TURNS = {
    "body": ((0, 0, -8), (0, 0, 10)),
    "body_upper_rotation": ((8, 0, -6), (-6, 0, 10)),
    "body_upper": ((0, 0, -10), (0, 0, 14)),
    "body_upper_rotation2": ((6, 0, -5), (-6, 0, 8)),
    "body_upper2": ((0, 0, -12), (0, 0, 18)),
    "neck": ((10, 0, -6), (-8, 0, 12)),
    "head": ((0, 0, 0), (0, 0, 8)),
    "head_angle": ((0, 0, -8), (0, 0, 24)),
    "jaw": ((-8, 0, 0), (28, 0, 0)),
    "tail_base": ((0, 0, 8), (0, 0, -10)),
    "tail": ((0, 0, 10), (0, 0, -12)),
    "tail2": ((0, 0, 8), (0, 0, -10)),
    "tail3": ((0, 0, 6), (0, 0, -8)),
    "tail4": ((0, 0, 5), (0, 0, -6)),
    "tail5": ((0, 0, 4), (0, 0, -5)),
    "tail6": ((0, 0, 3), (0, 0, -4)),
    "tail7": ((0, 0, 2), (0, 0, -3)),
}
# Shift the coil back as the hood gathers, then carry the weight into the spit.
MOVES = {
    "body": ((0, -0.12, 0.03), (0, 0.14, 0.06)),
    "body_upper": ((0, -0.08, 0.10), (0, 0.12, 0.12)),
    "body_upper2": ((0, -0.06, 0.10), (0, 0.08, 0.10)),
    "neck": ((0, -0.08, 0.14), (0, 0.24, 0.15)),
    "head": ((0, -0.08, 0.14), (0, 0.15, 0.10)),
}
VIEWS = {
    "front": ((-8.0, -4.5, 3.8), (0, 0.0, 0.85)),
    "player": ((8.0, -8.0, 5.2), (0, 0.0, 0.8)),
}

if __name__ == "__main__":
    strike(__file__, lambda: Pokemon(JAR, "0024_arbok", "ground_idle"), IMPACT,
           TURNS, MOVES, views=VIEWS, out=(sys.argv[1:] or [None])[0])
    # The stock mesh rests 0.00125 blocks below the floor by a fraction of a pixel.
    # A 0.032-pixel root lift clears it while keeping both endpoints visually idle.
    clip_path = Path(__file__).resolve().parents[2] / (
        "src/main/resources/assets/companions/bedrock/animations/companions_arbok.animation.json")
    data = json.loads(clip_path.read_text())
    clip = data["animations"]["animation.companions_arbok.acid"]
    root = clip["bones"].setdefault("arbok", {})
    root["position"] = {"0.0": [0, 0.032, 0], f"{clip['animation_length']:g}": [0, 0.032, 0]}
    clip_path.write_text(json.dumps(data, indent=1) + "\n")
