"""Mudkip raises and turns its head fin to feel the air.

    python tools/blender/habit_mudkip.py [folder for preview pictures]
"""
import sys
import json
from pathlib import Path
import bpy
sys.path.insert(0, str(Path(__file__).parent))
from charge_rig import habit
from pokemon import Pokemon

JAR = Path(__file__).resolve().parents[2] / "local/cobblemon.jar"
# bone: (turn, how late it starts, how far it swings while the gesture lasts)
TURNS = {
    "torso": ((-3, 0, 0), 0.0, (1, 0, 0)),
    "head": ((22, 0, 9), 0.08, (4, 4, 4)),
    "fin": ((14, 0, -38), 0.18, (4, 0, -42)),
    "fin2": ((10, 0, 25), 0.25, (3, 0, 30)),
    "tail": ((0, 0, -8), 0.12, (0, 0, 12)),
    "tail2": ((0, 0, 10), 0.20, (0, 0, -16)),
}
VIEWS = {
    "front": ((1.3, 3.4, 1.5), (0, 0, 0.66)),
    "behind": ((-1.8, -2.8, 2.3), (0, 0, 0.65)),
}


def make():
    p = Pokemon(JAR, "0258_mudkip", "ground_idle")
    # Mudkip's idle mesh extends less than half a pixel under the render plane.
    root = bpy.data.objects["root"]
    transform = root.matrix_world.copy()
    transform.translation.z += 0.03125
    root.matrix_world = transform
    return p

if __name__ == "__main__":
    habit(__file__, make,
          TURNS, views=VIEWS, out=(sys.argv[1:] or [None])[0], seconds=3.0)
    clip = Path(__file__).resolve().parents[2] / "src/main/resources/assets/companions/bedrock/animations/companions_habit_mudkip.animation.json"
    data = json.loads(clip.read_text())
    bones = data["animations"]["animation.companions_habit_mudkip.habit"]["bones"]
    bones.setdefault("mudkip", {})["position"] = {"0.0": [0, 0, 0.5], "3.0": [0, 0, 0.5]}
    clip.write_text(json.dumps(data, indent=1) + "\n")
