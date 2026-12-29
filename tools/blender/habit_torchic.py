"""Torchic pauses to scratch with one foot, then the other.

Run directly with Blender's Python or inside Blender:
    blender -b --python tools/blender/habit_torchic.py -- run/habit-torchic-preview
"""
import subprocess
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).parent))
from charge_rig import fold, lowest
from pokemon import Pokemon
from mathutils import Vector

JAR = Path(__file__).resolve().parents[2] / "local/cobblemon.jar"

SECONDS = 3.2
CLIP = "animation.companions_habit_torchic.habit"


def model():
    p = fold(Pokemon(JAR, "0255_torchic", "ground_idle", model="torchic_male"))
    p.seconds = SECONDS

    # Dip to inspect the ground, scratch twice with the right foot, then the left.
    # A small lift keeps each moving toe above the floor as its leg swings.
    p.flow("body", {
        0.0: (0, 0, 0), 0.34: (0, 0, 0), 0.60: (-3, 0, 0),
        2.62: (-3, 0, 0), 2.92: (0, 0, 0), SECONDS: (0, 0, 0),
    })
    p.flow("head", {
        0.0: (0, 0, 0), 0.34: (0, 0, 0), 0.58: (11, 0, 0),
        2.64: (11, 0, 0), 2.94: (0, 0, 0), SECONDS: (0, 0, 0),
    })
    p.flow("tail", {
        0.0: (0, 0, 0), 0.58: (0, 0, -4), 1.45: (0, 0, 5),
        2.22: (0, 0, -4), 2.82: (0, 0, 0), SECONDS: (0, 0, 0),
    })
    p.flow("leg_right", {
        0.0: (0, 0, 0), 0.48: (0, 0, 0), 0.68: (29, 0, 0),
        0.84: (22, 0, 0), 0.98: (32, 0, 0), 1.12: (22, 0, 0),
        1.28: (27, 0, 0), 1.52: (0, 0, 0), SECONDS: (0, 0, 0),
    })
    p.flow("leg_right", {
        0.0: (0, 0, 0), 0.48: (0, 0, 0), 0.68: (0, 3.8, -2),
        0.84: (0, 3.8, -4.5), 0.98: (0, 3.8, 2.8), 1.12: (0, 3.8, -3.8),
        1.28: (0, 3.4, 2.0), 1.52: (0, 0, 0), SECONDS: (0, 0, 0),
    }, what="move")
    p.flow("foot_right", {
        0.0: (0, 0, 0), 0.48: (0, 0, 0), 0.62: (8, 0, 0), 0.84: (-5, 0, 0),
        0.98: (9, 0, 0), 1.14: (-5, 0, 0), 1.32: (5, 0, 0),
        1.52: (0, 0, 0), SECONDS: (0, 0, 0),
    })
    p.flow("leg_left", {
        0.0: (0, 0, 0), 1.36: (0, 0, 0), 1.56: (29, 0, 0),
        1.72: (22, 0, 0), 1.88: (32, 0, 0), 2.02: (22, 0, 0),
        2.18: (27, 0, 0), 2.42: (0, 0, 0), SECONDS: (0, 0, 0),
    })
    p.flow("leg_left", {
        0.0: (0, 0, 0), 1.36: (0, 0, 0), 1.56: (0, 3.8, -2),
        1.72: (0, 3.8, -4.5), 1.88: (0, 3.8, 2.8), 2.02: (0, 3.8, -3.8),
        2.18: (0, 3.4, 2.0), 2.42: (0, 0, 0), SECONDS: (0, 0, 0),
    }, what="move")
    p.flow("foot_left", {
        0.0: (0, 0, 0), 1.50: (0, 0, 0), 1.70: (8, 0, 0),
        1.90: (-5, 0, 0), 2.04: (9, 0, 0), 2.18: (-5, 0, 0),
        2.34: (5, 0, 0), 2.48: (0, 0, 0), SECONDS: (0, 0, 0),
    })
    return p

VIEWS = {
    "front": ((1.3, 3.4, 1.5), (0, 0, 0.75)),
    "behind": ((-1.8, -2.8, 2.3), (0, 0, 0.7)),
}


if __name__ == "__main__":
    args = sys.argv[sys.argv.index("--") + 1:] if "--" in sys.argv else sys.argv[1:]
    p = model()
    clip_path = Path(__file__).resolve().parents[2] / (
        "src/main/resources/assets/companions/bedrock/animations/companions_habit_torchic.animation.json"
    )
    p.write(clip_path, CLIP, SECONDS)

    floors = [(frame, lowest(p, frame)) for frame in range(round(SECONDS * 20) + 1)]
    lowest_frame, (height, bone) = min(floors, key=lambda item: item[1][0])
    print("habit floor minimum", f"{height:.3f}", bone, "frame", lowest_frame)

    if args:
        out = Path(args[0])
        out.mkdir(parents=True, exist_ok=True)
        p.stage(width=300, height=300)
        p.scene.cycles.samples = 8
        frames = (("before", 0), ("right", 20), ("middle", 32), ("left", 44), ("after", 64))
        names = []
        for view, (eye, look) in VIEWS.items():
            p.scene.camera.location = eye
            p.scene.camera.rotation_euler = (Vector(look) - Vector(eye)).to_track_quat("-Z", "Y").to_euler()
            for label, frame in frames:
                name = out / f"torchic_{view}_{label}.png"
                p.shoot(frame, str(name))
                names.append(str(name))
        montage = out / "companions_habit_torchic.jpg"
        subprocess.run(
            ["montage", "-label", "%t", *names, "-geometry", "300x300+4+4", "-tile", "5x", "-quality", "85", str(montage)],
            check=True,
        )
