"""Totodile snaps its jaws at the air during two quick hops, then settles.

    ~/bpy/bin/python tools/blender/habit_totodile.py docs/experiments/habit-totodile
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
CLIP = "animation.companions_habit_totodile.habit"
VIEWS = {
    "front": ((1.3, 3.5, 1.55), (0.0, 0.0, 0.55)),
    "behind": ((-1.9, -3.1, 2.4), (0.0, 0.0, 0.55)),
}


def model():
    p = fold(Pokemon(JAR, "0158_totodile", "ground_idle"))
    p.seconds = SECONDS

    # Compress, spring up twice, then let the spined tail catch up to the landing.
    p.flow("body", {
        0.00: (0, 0, 0), 0.36: (0, 0, 0), 0.44: (0, 1.0, 0.8),
        0.48: (0, 1.8, 1.6), 0.58: (0, 3.2, 0.4), 0.72: (0, 4.2, 0),
        0.82: (0, 2.5, 0), 0.92: (0, 1.0, 0), 1.05: (0, 0.7, 0), 1.20: (0, 0, 0),
        1.32: (0, 1.1, 0.7), 1.44: (0, 3.0, 0.2), 1.56: (0, 5.2, 0),
        1.68: (0, 2.3, 0), 1.80: (0, 0.9, 0), 2.00: (0, 0.5, 0),
        2.40: (0, 0, 0), 2.55: (0, 0, 0), 2.90: (0, 0, 0), SECONDS: (0, 0, 0),
    }, what="move")
    p.flow("torso", {
        0.00: (0, 0, 0), 0.32: (0, 0, 0), 0.44: (9, 0, 0),
        0.62: (-4, 0, 0), 0.78: (-2, 0, 0), 0.94: (4, 0, 0),
        1.24: (0, 0, 0), 1.36: (8, 0, 0), 1.58: (-3, 0, 0), 1.82: (3, 0, 0),
        2.45: (0, 0, 0), 2.84: (0, 0, 0), SECONDS: (0, 0, 0),
    })
    p.flow("head", {
        0.00: (0, 0, 0), 0.34: (0, 0, 0), 0.44: (8, 0, 0),
        0.58: (-8, 0, 0), 0.78: (-5, 0, 0), 0.94: (4, 0, 0),
        1.28: (0, 0, 0), 1.40: (7, 0, 0), 1.58: (-8, 0, 3), 1.84: (3, 0, 0),
        2.50: (0, 0, 0), 2.88: (0, 0, 0), SECONDS: (0, 0, 0),
    })
    # The two quick mouth snaps are the clearest read of Totodile's bite.
    p.flow("jaw", {
        0.00: (0, 0, 0), 0.38: (0, 0, 0), 0.46: (24, 0, 0), 0.58: (24, 0, 0),
        0.68: (-5, 0, 0), 0.80: (0, 0, 0), 1.30: (0, 0, 0),
        1.40: (22, 0, 0), 1.54: (22, 0, 0), 1.64: (-4, 0, 0), 1.78: (0, 0, 0),
        2.50: (0, 0, 0), 2.90: (0, 0, 0), SECONDS: (0, 0, 0),
    })
    p.flow("arm_left", {
        0.00: (0, 0, 0), 0.36: (0, 0, 0), 0.52: (-18, 0, -7),
        0.72: (-10, 0, -4), 0.92: (0, 0, 0), 1.32: (0, 0, 0),
        1.48: (-22, 0, -8), 1.66: (-12, 0, -4), 1.84: (0, 0, 0),
        2.50: (0, 0, 0), 2.92: (0, 0, 0), SECONDS: (0, 0, 0),
    })
    p.flow("arm_right", {
        0.00: (0, 0, 0), 0.36: (0, 0, 0), 0.52: (-18, 0, 7),
        0.72: (-10, 0, 4), 0.92: (0, 0, 0), 1.32: (0, 0, 0),
        1.48: (-18, 0, 6), 1.66: (-10, 0, 3), 1.84: (0, 0, 0),
        2.50: (0, 0, 0), 2.92: (0, 0, 0), SECONDS: (0, 0, 0),
    })
    p.flow("leg_left", {
        0.00: (0, 0, 0), 0.36: (0, 0, 0), 0.46: (14, 0, 0),
        0.60: (-12, 0, 0), 0.76: (-9, 0, 0), 0.90: (6, 0, 0),
        1.30: (0, 0, 0), 1.40: (12, 0, 0), 1.58: (-17, 0, 0), 1.78: (5, 0, 0),
        2.45: (0, 0, 0), 2.92: (0, 0, 0), SECONDS: (0, 0, 0),
    })
    p.flow("leg_right", {
        0.00: (0, 0, 0), 0.36: (0, 0, 0), 0.46: (14, 0, 0),
        0.60: (-12, 0, 0), 0.76: (-9, 0, 0), 0.90: (6, 0, 0),
        1.30: (0, 0, 0), 1.40: (12, 0, 0), 1.58: (-8, 0, 0), 1.78: (5, 0, 0),
        2.45: (0, 0, 0), 2.92: (0, 0, 0), SECONDS: (0, 0, 0),
    })
    p.flow("tail", {
        0.00: (0, 0, 0), 0.52: (0, 0, 0), 0.78: (10, 0, -6),
        1.04: (0, 0, 0), 1.40: (0, 0, 0), 1.68: (6, 0, -3),
        1.98: (0, 0, 0), 2.52: (0, 0, 0), 2.92: (0, 0, 0), SECONDS: (0, 0, 0),
    })
    p.flow("tail2", {
        0.00: (0, 0, 0), 0.60: (0, 0, 0), 0.86: (5, 0, -3),
        1.10: (0, 0, 0), 1.48: (0, 0, 0), 1.76: (6, 0, -4),
        2.06: (0, 0, 0), 2.56: (0, 0, 0), 2.94: (0, 0, 0), SECONDS: (0, 0, 0),
    })
    return p


if __name__ == "__main__":
    args = sys.argv[sys.argv.index("--") + 1:] if "--" in sys.argv else sys.argv[1:]
    p = model()
    clip_path = Path(__file__).resolve().parents[2] / (
        "src/main/resources/assets/companions/bedrock/animations/companions_habit_totodile.animation.json"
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
        frames = (("before", 0), ("bite_one", 10), ("hop_one", 14), ("bite_two", 31), ("settle", 64))
        names = []
        for view, (eye, look) in VIEWS.items():
            p.scene.camera.location = eye
            p.scene.camera.rotation_euler = (Vector(look) - Vector(eye)).to_track_quat("-Z", "Y").to_euler()
            for label, frame in frames:
                name = out / f"totodile_{view}_{label}.png"
                p.shoot(frame, str(name))
                names.append(str(name))
        montage = out / "companions_habit_totodile.jpg"
        subprocess.run(
            ["montage", "-label", "%t", *names, "-geometry", "300x300+4+4", "-tile", "5x", "-quality", "85", str(montage)],
            check=True,
        )
