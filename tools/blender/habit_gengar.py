"""Gengar leans in and shakes silently with laughter, then returns to idle.

    ~/bpy/bin/python tools/blender/habit_gengar.py docs/experiments/habit-gengar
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
CLIP = "animation.companions_habit_gengar.habit"
VIEWS = {
    "front": ((2.2, 7.2, 2.5), (0.0, 0.2, 0.95)),
    "behind": ((-2.7, -7.0, 3.2), (0.0, 0.2, 0.95)),
}


def model():
    p = fold(Pokemon(JAR, "0094_gengar", "ground_idle"))
    p.seconds = SECONDS

    # A held breath, two short torso shakes, and a delayed ripple through the arms and tail.
    p.flow("torso", {
        0.00: (0, 0, 0), 0.32: (0, 0, 0), 0.48: (8, 0, 0),
        0.62: (2, 0, 0), 0.78: (-2, 0, 0), 0.90: (4, 5, 17),
        1.00: (-2, -5, -17), 1.10: (4, 5, 17), 1.20: (-2, -5, -17),
        1.30: (3, 4, 14), 1.40: (0, -4, -13), 1.52: (0, 0, 6), 1.68: (0, 0, 0),
        2.08: (5, 0, 0), 2.24: (1, 0, 0), 2.38: (5, 5, -16),
        2.48: (-2, -5, 16), 2.58: (5, 5, -16), 2.68: (-2, -5, 16),
        2.80: (0, 0, -8), 3.00: (0, 0, 0), SECONDS: (0, 0, 0),
    })
    p.flow("torso", {
        0.00: (0, 0, 0), 0.40: (0, 0, 0), 0.56: (0, 0.8, 0),
        0.78: (0, 0.2, 0), 0.90: (0, 0, 0), 1.68: (0, 0, 0),
        2.10: (0, 0.6, 0), 2.28: (0, 0, 0), 2.80: (0, 0, 0), SECONDS: (0, 0, 0),
    }, what="move")
    p.flow("arm_left", {
        0.00: (0, 0, 0), 0.34: (0, 0, 0), 0.52: (-22, 0, -24),
        0.78: (-11, 0, -24), 0.90: (-28, 0, -12), 1.02: (-8, 0, -32),
        1.14: (-28, 0, -12), 1.26: (-8, 0, -32), 1.40: (-18, 0, -22), 1.62: (0, 0, 0),
        2.12: (-20, 0, -21), 2.40: (-28, 0, -12), 2.52: (-8, 0, -32),
        2.64: (-28, 0, -12), 2.78: (-7, 0, -16), 3.00: (0, 0, 0), SECONDS: (0, 0, 0),
    })
    p.flow("arm_right", {
        0.00: (0, 0, 0), 0.34: (0, 0, 0), 0.52: (-22, 0, 24),
        0.78: (-11, 0, 24), 0.90: (-28, 0, 12), 1.02: (-8, 0, 32),
        1.14: (-28, 0, 12), 1.26: (-8, 0, 32), 1.40: (-18, 0, 22), 1.62: (0, 0, 0),
        2.12: (-20, 0, 21), 2.40: (-28, 0, 12), 2.52: (-8, 0, 32),
        2.64: (-28, 0, 12), 2.78: (-7, 0, 16), 3.00: (0, 0, 0), SECONDS: (0, 0, 0),
    })
    p.flow("arm_left2", {
        0.00: (0, 0, 0), 0.42: (0, 0, 0), 0.62: (2, 8, -8),
        0.92: (0, -8, 8), 1.06: (1, 8, -8), 1.20: (0, -8, 8),
        1.38: (0, 2, -3), 1.62: (0, 0, 0), 2.20: (0, 0, 0),
        2.46: (1, 8, -8), 2.60: (0, -8, 8), 2.76: (0, 2, -2),
        2.92: (0, 0, 0), SECONDS: (0, 0, 0),
    })
    p.flow("arm_right2", {
        0.00: (0, 0, 0), 0.42: (0, 0, 0), 0.62: (2, -8, 8),
        0.92: (0, 8, -8), 1.06: (1, -8, 8), 1.20: (0, 8, -8),
        1.38: (0, -2, 3), 1.62: (0, 0, 0), 2.20: (0, 0, 0),
        2.46: (1, -8, 8), 2.60: (0, 8, -8), 2.76: (0, -2, 2),
        2.92: (0, 0, 0), SECONDS: (0, 0, 0),
    })
    p.flow("tail", {
        0.00: (0, 0, 0), 0.50: (0, 0, 0), 0.90: (0, 0, 7),
        1.08: (0, 0, -8), 1.26: (0, 0, 7), 1.46: (0, 0, -6),
        1.76: (0, 0, 0), 2.20: (0, 0, 0), 2.48: (0, 0, 6),
        2.64: (0, 0, -7), 2.82: (0, 0, 0), 3.00: (0, 0, 0), SECONDS: (0, 0, 0),
    })
    p.flow("tail2", {
        0.00: (0, 0, 0), 0.60: (0, 0, 0), 1.00: (0, 0, -5),
        1.18: (0, 0, 6), 1.36: (0, 0, -5), 1.56: (0, 0, 4),
        1.82: (0, 0, 0), 2.30: (0, 0, 0), 2.58: (0, 0, -5),
        2.74: (0, 0, 6), 2.90: (0, 0, 0), 3.00: (0, 0, 0), SECONDS: (0, 0, 0),
    })
    return p


if __name__ == "__main__":
    args = sys.argv[sys.argv.index("--") + 1:] if "--" in sys.argv else sys.argv[1:]
    p = model()
    clip_path = Path(__file__).resolve().parents[2] / (
        "src/main/resources/assets/companions/bedrock/animations/companions_habit_gengar.animation.json"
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
        frames = (("before", 0), ("inhale", 11), ("laugh_one", 18), ("laugh_two", 50), ("settle", 64))
        names = []
        for view, (eye, look) in VIEWS.items():
            p.scene.camera.location = eye
            p.scene.camera.rotation_euler = (Vector(look) - Vector(eye)).to_track_quat("-Z", "Y").to_euler()
            for label, frame in frames:
                name = out / f"gengar_{view}_{label}.png"
                p.shoot(frame, str(name))
                names.append(str(name))
        montage = out / "companions_habit_gengar.jpg"
        subprocess.run(
            ["montage", "-label", "%t", *names, "-geometry", "300x300+4+4", "-tile", "5x", "-quality", "85", str(montage)],
            check=True,
        )
