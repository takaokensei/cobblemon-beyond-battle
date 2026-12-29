"""Sprigatito alternates its front paws in a quiet kneading habit.

    ~/bpy/bin/python tools/blender/habit_sprigatito.py -- docs/experiments/habit-sprigatito
"""
import shutil
import subprocess
import sys
import tempfile
from pathlib import Path

sys.path.insert(0, str(Path(__file__).parent))
from charge_rig import fold, lowest
from pokemon import Pokemon
from mathutils import Vector

JAR = Path(__file__).resolve().parents[2] / "local/cobblemon.jar"
SECONDS = 3.0
CLIP = "animation.companions_habit_sprigatito.habit"
VIEWS = {
    "front": ((1.35, 2.6, 1.0), (0.0, 0.05, 0.42)),
    "behind": ((-1.55, -2.15, 1.25), (0.0, -0.02, 0.42)),
}


def make():
    p = fold(Pokemon(JAR, "0906_sprigatito", "ground_idle"))
    p.seconds = SECONDS

    # Lift, press, and release one paw at a time, with a short pause between taps.
    left = {
        0.0: (0, 0, 0), 0.25: (0, 0, 0), 0.30: (-24, 0, 0), 0.40: (-38, 0, 0),
        0.50: (-13, 0, 0), 0.60: (0, 0, 0), 1.25: (0, 0, 0), 1.30: (-24, 0, 0),
        1.40: (-38, 0, 0), 1.50: (-13, 0, 0), 1.60: (0, 0, 0), 3.0: (0, 0, 0),
    }
    right = {
        0.0: (0, 0, 0), 0.65: (0, 0, 0), 0.70: (-24, 0, 0), 0.80: (-38, 0, 0),
        0.90: (-13, 0, 0), 1.0: (0, 0, 0), 1.95: (0, 0, 0), 2.0: (-24, 0, 0),
        2.10: (-38, 0, 0), 2.20: (-13, 0, 0), 2.30: (0, 0, 0), 3.0: (0, 0, 0),
    }
    for name, poses in (
        ("leg_front_left", left),
        ("leg_front_left2", {t: tuple(v * 0.6 for v in pose) for t, pose in left.items()}),
        ("leg_front_right", right),
        ("leg_front_right2", {t: tuple(v * 0.6 for v in pose) for t, pose in right.items()}),
    ):
        p.flow(name, poses)

    # A small head dip follows each press; the tail counters the alternating weight shift.
    p.flow("head", {
        0.0: (0, 0, 0), 0.35: (-3, 0, 0), 0.52: (0, 0, 0), 0.75: (-3, 0, 0),
        0.95: (0, 0, 0), 1.35: (-3, 0, 0), 1.55: (0, 0, 0), 2.05: (-3, 0, 0),
        2.25: (0, 0, 0), 3.0: (0, 0, 0),
    })
    p.flow("tail", {
        0.0: (0, 0, 0), 0.4: (0, 0, 9), 0.8: (0, 0, -5), 1.2: (0, 0, 5),
        1.6: (0, 0, -8), 2.0: (0, 0, 7), 2.4: (0, 0, -4), 3.0: (0, 0, 0),
    })
    return p


def main(output=None):
    p = make()
    clip_path = Path(__file__).resolve().parents[2] / (
        "src/main/resources/assets/companions/bedrock/animations/companions_habit_sprigatito.animation.json"
    )
    p.write(clip_path, CLIP, SECONDS)
    samples = (0, 6, 8, 10, 14, 16, 20, 24, 32, 40, 46, 60)
    floors = [lowest(p, frame) for frame in samples]
    print("habit floor", [f"{z:.3f} {bone}" for z, bone in floors])
    if not output:
        return

    output = Path(output).resolve()
    output.mkdir(parents=True, exist_ok=True)
    with tempfile.TemporaryDirectory(prefix="sprigatito-habit-") as preview:
        p.stage(width=300, height=300)
        names = []
        frames = (0, 8, 10, 16, 60)
        for view, (eye, look) in VIEWS.items():
            p.scene.camera.location = eye
            p.scene.camera.rotation_euler = (Vector(look) - Vector(eye)).to_track_quat("-Z", "Y").to_euler()
            for i, frame in enumerate(frames):
                path = Path(preview) / f"{view}_{i}.png"
                p.shoot(frame, str(path))
                names.append(str(path))
        sheet = Path(preview) / "sprigatito-habit.jpg"
        subprocess.run(["montage", *names, "-geometry", "300x300+4+4", "-tile", "5x", "-quality", "85", str(sheet)], check=True)
        shutil.copy2(sheet, output / "sprigatito-habit.jpg")


if __name__ == "__main__":
    args = sys.argv[sys.argv.index("--") + 1:] if "--" in sys.argv else sys.argv[1:]
    main((args or [None])[0])
