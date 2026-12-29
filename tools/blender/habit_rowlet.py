"""Rowlet turns its head almost all the way around, then faces forward again.

Run with Blender's Python:
    ~/bpy/bin/python tools/blender/habit_rowlet.py docs/experiments/habit-rowlet
"""
import sys
import subprocess
from pathlib import Path

sys.path.insert(0, str(Path(__file__).parent))
from charge_rig import Charge, fold, lowest, smooth
from pokemon import FPS, Pokemon
from mathutils import Vector

JAR = Path(__file__).resolve().parents[2] / "local/cobblemon.jar"

SECONDS = 3.4
CLIP = "animation.companions_habit_rowlet.habit"

# Turn in model space, delayed arrival, small motion while Rowlet holds the look.
TURNS = {
    "body": ((-2, 0, -4), 0.0, (0, 0, 2)),
    "waist": ((0, 0, -7), 0.06, (0, 0, 2)),
    "head": ((0, 0, 166), 0.14, (0, 0, 4)),
    "tail": ((0, 0, -8), 0.2, (0, 0, 2)),
}

VIEWS = {
    "front": ((1.3, 3.4, 1.5), (0, 0, 0.75)),
    "behind": ((-1.8, -2.8, 2.3), (0, 0, 0.7)),
}


if __name__ == "__main__":
    p = fold(Pokemon(JAR, "0722_rowlet", "ground_idle"))
    p.seconds = SECONDS

    # A smooth, stepped sweep makes the look readable without spinning the whole body.
    envelope = ((0.0, 0.0), (0.34, 0.0), (0.62, 0.42), (0.96, 0.84),
                (1.2, 1.0), (1.54, 1.0), (1.82, 0.91), (2.12, 0.55),
                (2.42, 0.08), (2.7, 0.0), (SECONDS, 0.0))

    def grow(t, late):
        t = max(0.0, t - late)
        for (a, x), (b, y) in zip(envelope, envelope[1:]):
            if t <= b:
                u = smooth((t - a) / (b - a))
                return x + (y - x) * u
        return 0.0

    def alive(t):
        return smooth((t - 0.42) / 0.28) * smooth((2.68 - t) / 0.28)

    Charge(p, TURNS).write_keys(SECONDS, grow, alive)
    # Euler angles wrap at the full turn; put an explicit neutral key at the settled pose.
    p.key("head", 2.85, turn=(0, 0, 0))
    p.key("head", SECONDS, turn=(0, 0, 0))

    clip_path = Path(__file__).resolve().parents[2] / (
        "src/main/resources/assets/companions/bedrock/animations/companions_habit_rowlet.animation.json"
    )
    p.write(clip_path, CLIP, SECONDS)
    floors = [(frame, lowest(p, frame)) for frame in range(round(SECONDS * FPS) + 1)]
    lowest_frame, (height, bone) = min(floors, key=lambda item: item[1][0])
    print("habit floor minimum", f"{height:.3f}", bone, "frame", lowest_frame)

    args = sys.argv[1:]
    out = Path(args[0]) if args else None
    if out:
        out.mkdir(parents=True, exist_ok=True)
        p.stage(width=300, height=300)
        p.scene.cycles.samples = 8
        frames = (("start", 0), ("turn", 13), ("look", 25), ("return", 44), ("end", 68))
        names = []
        for view, (eye, look) in VIEWS.items():
            p.scene.camera.location = eye
            p.scene.camera.rotation_euler = (Vector(look) - Vector(eye)).to_track_quat("-Z", "Y").to_euler()
            for label, frame in frames:
                name = out / f"rowlet_{view}_{label}.png"
                p.shoot(frame, str(name))
                names.append(str(name))
        subprocess.run([
            "montage", "-label", "%t", *names, "-geometry", "300x300+4+4", "-tile", "5x",
            "-quality", "85", str(out / "companions_habit_rowlet.jpg"),
        ], check=True)
