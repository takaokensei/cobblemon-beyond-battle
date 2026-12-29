"""Infernape crouches around its growing fire while the trainer holds G.

    blender --background --python tools/blender/infernape_hold.py -- /tmp/infernape-hold

The feet stay planted as it drops low. One hand reaches the ground while the
other draws back, and the fire and tail keep moving after full charge.
"""
import subprocess
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).parent))
from charge_rig import fold, hold, lowest, release
from pokemon import Pokemon

ROOT = Path(__file__).resolve().parents[2]
JAR = ROOT / "local/cobblemon.jar"
CLIP = ROOT / "src/main/resources/assets/companions/bedrock/animations/companions_infernape.animation.json"

TURNS = {
    "body": ((-2, 0, -4), 0.00, (2.2, 0, 1.4)),
    "waist": ((-8, 0, -5), 0.00, (1.4, 0, 2.0)),
    "torso": ((-29, 0, -9), 0.06, (3.2, 0, 2.4)),
    "torso_ruff": ((-9, 0, -8), 0.12, (1.0, 0, 2.5)),
    "neck": ((-8, 0, 4), 0.15, (1.0, 0, 1.0)),
    "head": ((10, 0, 0), 0.20, (0.8, 0, 0.5)),
    "arm_right": ((-6, 0, -12), 0.05, (1.0, 0, 2.0)),
    "arm_right2": ((-8, 0, -8), 0.10, (1.5, 0, 2.5)),
    "hand_right": ((-5, 0, -8), 0.15, (1.0, 0, 2.0)),
    "tail": ((-16, 0, 7), 0.12, (0, 0, 4)),
    "tail2": ((-22, 0, 9), 0.18, (0, 0, 5)),
    "tail3": ((-24, 0, 10), 0.24, (0, 0, 6)),
    "tail4": ((-18, 0, 8), 0.30, (0, 0, 7)),
    "tail5": ((-12, 0, 5), 0.36, (0, 0, 8)),
    "fire": ((4, 0, -4), 0.12, (1, 0, 4)),
    "fire2": ((8, 0, 5), 0.18, (2, 0, 8)),
    "fire3": ((13, 0, -8), 0.24, (2, 0, 10)),
    "fire3_bottom": ((-10, 0, 6), 0.30, (2, 0, 10)),
    "fire4": ((12, 0, -8), 0.36, (2, 0, 12)),
    "fire5": ((-10, 0, 7), 0.42, (2, 0, 14)),
    "fire6": ((13, 0, -8), 0.48, (2, 0, 16)),
}
MOVES = {}
PLANTS = (
    ("foot_left", ("leg_left", "leg_left2"), (-0.04, 0.06, 0.10), True),
    ("foot_right", ("leg_right", "leg_right2"), (0.04, 0.06, 0.10), True),
    ("hand_left", ("arm_left", "arm_left2"), (-0.02, 0.22, -0.35), False),
    ("hand_right", ("arm_right", "arm_right2"), (0.02, -0.75, 0.08), False),
)
VIEWS = {
    "side": ((4.4, 3.6, 2.5), (0, 0.05, 0.92)),
    "behind": ((-3.6, -5.0, 3.5), (0, -0.1, 0.95)),
}


def model():
    return fold(Pokemon(JAR, "0392_infernape", "ground_idle"))


def make_hold():
    p = model()
    hold(p, TURNS, MOVES, PLANTS)
    add_floor_clearance(p, release_clip=False)
    return p


def make_release():
    p = model()
    release(p, TURNS, MOVES, PLANTS)
    add_floor_clearance(p, release_clip=True)
    return p


def add_floor_clearance(p, release_clip):
    """Lift the idle clip's tiny toe intersection without changing the release endpoint."""
    frames = round(p.seconds * 20)
    control = p.keys["body"]
    original = []
    for frame in range(frames + 1):
        p.scene.frame_set(frame)
        original.append(tuple(control.location))
    for frame, (x, y, z) in enumerate(original):
        fade = 1.0 - frame / frames if release_clip else 1.0
        control.location = (x, y + 0.60 * fade, z)
        control.keyframe_insert("location", frame=frame)


def render_sheet(out):
    out.mkdir(parents=True, exist_ok=True)
    side = VIEWS["side"]
    images = []
    p = make_hold()
    p.stage(eye=side[0], look=side[1], width=400, height=400)
    for label, frame in (("Before", 0), ("Half charge", 20), ("Full charge", 40)):
        path = out / f"infernape_{label.lower().replace(' ', '_').replace(',', '')}.png"
        p.shoot(frame, str(path))
        images.extend(["-label", label, str(path)])
    r = make_release()
    r.stage(eye=side[0], look=side[1], width=400, height=400)
    path = out / "infernape_release.png"
    r.shoot(3.5, str(path))
    images.extend(["-label", "Release", str(path)])
    behind = VIEWS["behind"]
    top = make_hold()
    top.stage(eye=behind[0], look=behind[1], width=400, height=400)
    path = out / "infernape_full_behind.png"
    top.shoot(40, str(path))
    images.extend(["-label", "Full, behind", str(path)])
    sheet = ROOT / "docs/experiments/infernape-hold/infernape-hold-sheet.jpg"
    sheet.parent.mkdir(parents=True, exist_ok=True)
    subprocess.run(["montage", *images, "-geometry", "400x400+6+6", "-tile", "3x2",
                    "-background", "#20252c", "-quality", "86", str(sheet)], check=True)
    print("Review sheet", sheet.relative_to(ROOT), sheet.stat().st_size, "bytes")


if __name__ == "__main__":
    r = make_release()
    r.write(CLIP, "animation.companions_infernape.release")
    release_floor = min((lowest(r, frame)[0], frame, lowest(r, frame)[1]) for frame in range(8))
    print("lowest release frame", release_floor)
    p = make_hold()
    p.write(CLIP, "animation.companions_infernape.hold")
    hold_floor = min((lowest(p, frame)[0], frame, lowest(p, frame)[1]) for frame in range(113))
    print("lowest hold frame", hold_floor)
    if len(sys.argv) > 1:
        render_sheet(Path(sys.argv[-1]))
