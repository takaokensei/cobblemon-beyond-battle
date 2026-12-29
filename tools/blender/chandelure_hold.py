"""Chandelure floats and opens its candelabra arms while the trainer holds G.

    python tools/blender/chandelure_hold.py [folder for preview pictures]

The hold reaches full charge at two seconds, keeps a slow body turn and lagging
flames through 5.6 seconds, then release unwinds in 0.35 seconds.
"""
import math
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).parent))
from pokemon import Pokemon

ROOT = Path(__file__).resolve().parents[2]
CLIP = ROOT / "src/main/resources/assets/companions/bedrock/animations/companions_chandelure.animation.json"
IN, FULL, OUT = 0.34, 2.0, 0.35
WAIT = 5.6  # The server releases automatically after five seconds.

POSES = {
    # A small lift lets the whole chandelier feel suspended without losing scale.
    "chandelure_move": ((0, 5.5, 0), 0.10, 0.0, "move"),
    # The body slowly yaws while its flame and arm assembly follows a beat later.
    "body": ((0, 8.0, 0), 0.38, 0.0, "turn"),
    "swing": ((-2.0, 0, 3.0), 0.34, 0.08, "turn"),
}

# Each arm rises in a small, even bend. The mirrored turns make both sides open
# upward, while keeping all four candle branches attached to the main structure.
for side, sign in (("left", 1), ("right", -1)):
    for bone, angle, late in (
        (f"arm_{side}", 14.0, 0.04),
        (f"arm_{side}2", 16.0, 0.08),
        (f"arm_{side}3", 16.0, 0.12),
        (f"arm_{side}4", 12.0, 0.16),
        (f"arm_{side}5", 8.0, 0.20),
        (f"arm_{side}6", 5.0, 0.24),
        (f"arm_{side}7", 4.0, 0.28),
    ):
        POSES[bone] = ((0, 0, -sign * angle), 0.55, late, "turn")
    # Front and rear candles flare on slightly different beats.
    for candle, tilt, late in (
        (f"candle_front_{side}", 14.0, 0.18),
        (f"candle_back_{side}", 10.0, 0.23),
    ):
        POSES[candle] = ((0, 0, -sign * tilt), 0.32, late, "turn")
        flame = candle.replace("candle_", "flame_")
        POSES[flame] = ((0, 0, sign * 5.0), 5.0, late + 0.07, "turn")

# The center fire leans against the slow body turn, with the tip lagging behind.
for bone, pose, shake, late in (
    ("flame_inner3", (3.0, 0, -2.0), 3.5, 0.12),
    ("flame_middle3", (-2.0, 0, 2.0), 4.0, 0.16),
    ("flame_middle4", (2.0, 0, -1.0), 5.0, 0.22),
    ("flame_middle5", (-1.0, 0, 1.0), 6.0, 0.28),
):
    POSES[bone] = (pose, shake, late, "turn")


def _bone(key):
    return key[:-5] if key.endswith("_move") else key


def smooth(value):
    value = max(0.0, min(1.0, value))
    return value * value * (3.0 - 2.0 * value)


def model(seconds):
    p = Pokemon(ROOT / "local/cobblemon.jar", "0609_chandelure", "ground_idle")
    p.seconds = seconds
    return p


def value_at(key, pose, shake, late, t):
    grow = smooth((t - late) / (FULL - late))
    if key.endswith("_move"):
        bob = 0.28 * math.sin(t * 2.0) if t >= FULL else 0.0
        return (pose[0], pose[1] * grow + bob, pose[2])
    value = [v * grow for v in pose]
    if key == "body":
        value[1] += 5.0 * grow * math.sin(t * 1.45)
        value[2] += 1.5 * grow * math.sin(t * 0.9 + 0.4)
    elif key.startswith("flame_"):
        # Flame roots follow the arm/body motion late and on different phases.
        lag = shake * (0.25 + 0.75 * grow) * math.sin(t * 2.25 - late * 7.0)
        value[0] += lag * 0.55
        value[2] += lag
    elif key.startswith("candle_"):
        lag = shake * grow * math.sin(t * 1.7 - late * 4.0)
        value[2] += lag
    elif key.startswith("arm_"):
        value[2] += shake * grow * math.sin(t * 1.25 - late * 3.0)
    elif key == "swing":
        value[2] += 2.2 * grow * math.sin(t * 1.45 - 0.6)
    return tuple(value)


def hold():
    p = model(WAIT)
    for key, (pose, shake, late, what) in POSES.items():
        bone = _bone(key)
        if bone not in p.bones:
            continue
        keys = {0: (0, 0, 0), 0.14: tuple(-0.08 * v for v in pose)}
        t = IN
        while t < WAIT:
            keys[t] = value_at(key, pose, shake, late, t)
            t = round(t + 0.08, 4)
        # This sampled final pose is also the first pose of release.
        keys[WAIT] = value_at(key, pose, shake, late, WAIT)
        p.flow(bone, keys, 0, what)
    return p


def release():
    p = model(OUT)
    for key, (pose, shake, late, what) in POSES.items():
        bone = _bone(key)
        if bone not in p.bones:
            continue
        start = value_at(key, pose, shake, late, WAIT)
        p.flow(bone, {0: start, OUT: (0, 0, 0)}, 0, what)
    return p


def prepare_camera(p, eye, look, width=480, height=360):
    p.stage(eye=eye, look=look, width=width, height=height)
    p.scene.cycles.samples = 24
    p.scene.cycles.use_denoising = True
    p.scene.camera.data.type = "ORTHO"
    p.scene.camera.data.ortho_scale = 7.8


if __name__ == "__main__":
    release().write(CLIP, "animation.companions_chandelure.release")
    p = hold()
    p.write(CLIP, "animation.companions_chandelure.hold")
    print("Wrote hold & release to", CLIP.relative_to(ROOT))
    if len(sys.argv) > 1:
        out = Path(sys.argv[1])
        out.mkdir(parents=True, exist_ok=True)
        side_eye, side_look = (-6.5, 5.5, 3.8), (0, 0, 1.4)
        prepare_camera(p, side_eye, side_look)
        for frame in (0, 20, 40, 80, 112):
            p.shoot(frame, str(out / f"chandelure_hold_{frame:03d}.png"))
        camera = p.scene.camera
        camera.location = (0, -8, 7)
        from mathutils import Vector
        camera.rotation_euler = (Vector((0, 0, 1.4)) - camera.location).to_track_quat("-Z", "Y").to_euler()
        p.shoot(40, str(out / "chandelure_full_behind.png"))
        r = release()
        prepare_camera(r, side_eye, side_look)
        r.shoot(3.5, str(out / "chandelure_release_003.png"))
