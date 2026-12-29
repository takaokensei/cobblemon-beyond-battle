"""Oshawott takes the scalchop from its belly, rubs it clean, then puts it back.

    blender -b --python tools/blender/habit_oshawott.py -- [folder for preview pictures]
"""
import json
import subprocess
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).parent))
from charge_rig import Charge, fold, habit, smooth
from pokemon import Pokemon
from mathutils import Vector

ROOT = Path(__file__).resolve().parents[2]
JAR = ROOT / "local/cobblemon.jar"
SECONDS = 3.0

TURNS = {
    "torso": ((0, 0, 14), 0.0, (0, 0, 5)),
    "head": ((18, 0, 8), 0.08, (4, 4, 8)),
    "scalchop_torso": ((0, 0, 18), 0.18, (6, 0, 10)),
}

# Both paws meet at chest height while the shell moves there from its belly.
MOVES = {"scalchop_torso": ((-0.01, 0.12, 0.13), 0.18)}
PLANTS = (
    ("locator_hand_primary", ("arm_right",), (-0.20, 0.38, 0.01), False),
    ("locator_hand_secondary", ("arm_left",), (0.20, 0.38, 0.01), False),
)
VIEWS = {
    "front": ((1.6, 3.2, 1.5), (0, 0, 0.65)),
    "behind": ((-1.8, -2.8, 2.0), (0, 0, 0.65)),
}

# Hide the model's idle hand shell once the belly shell starts moving. Restore it
# as the belly shell returns, so the final frame matches Oshawott's idle pose.
SHELL_SCALE = ((0.0, 1.0), (0.08, 0.0), (2.86, 0.0), (3.0, 1.0))


def model():
    return Pokemon(JAR, "0501_oshawott", "ground_idle")


def shell_scale(t):
    for (a, start), (b, end) in zip(SHELL_SCALE, SHELL_SCALE[1:]):
        if t <= b:
            u = max(0.0, (t - a) / (b - a))
            return start + (end - start) * u
    return SHELL_SCALE[-1][1]


def inject_shell_scale():
    path = ROOT / "src/main/resources/assets/companions/bedrock/animations/companions_habit_oshawott.animation.json"
    data = json.loads(path.read_text())
    clip = data["animations"]["animation.companions_habit_oshawott.habit"]
    scale = clip["bones"].setdefault("scalchop_hand", {})
    scale["scale"] = {}
    for time, value in SHELL_SCALE:
        stamp = f"{time:.1f}" if time.is_integer() else f"{time:g}"
        scale["scale"][stamp] = [round(value, 3)] * 3
    path.write_text(json.dumps(data, indent=1) + "\n")


def render_review(out):
    p = fold(model())
    grow = lambda t, late: smooth((t - late * 0.5) / 0.55) * smooth((SECONDS - t) / 0.55)
    alive = lambda t: smooth((t - 0.45) / 0.3) * smooth((SECONDS - 0.45 - t) / 0.3)
    Charge(p, TURNS, MOVES, PLANTS).write_keys(SECONDS, grow, alive)
    p.stage(width=300, height=300)
    frames = (0, 9, 21, 36, 60)
    images = []
    for view, (eye, look) in VIEWS.items():
        camera = p.scene.camera
        camera.location = eye
        camera.rotation_euler = (Vector(look) - Vector(eye)).to_track_quat("-Z", "Y").to_euler()
        for frame in frames:
            t = frame / 20
            p.pose(frame)
            value = shell_scale(t)
            p.bones["scalchop_hand"].scale = (value, value, value)
            path = out / f"oshawott_{view}_{frame:03}.png"
            p.shoot(frame, str(path))
            images.append(str(path))
    subprocess.run(["montage", *images, "-geometry", "300x300+4+4", "-tile", "5x", "-quality", "85",
                    str(out / "habit-oshawott.jpg")], check=True)


if __name__ == "__main__":
    args = sys.argv[sys.argv.index("--") + 1:] if "--" in sys.argv else []
    habit(__file__, model, TURNS, MOVES, PLANTS, VIEWS, None, SECONDS)
    inject_shell_scale()
    if args:
        target = Path(args[0])
        target.mkdir(parents=True, exist_ok=True)
        render_review(target)
