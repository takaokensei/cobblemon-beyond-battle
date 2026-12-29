"""Sylveon while the trainer holds G: takes a breath and unfurls her feelers.

    blender -b --python tools/blender/sylveon_hold.py -- [folder for preview pictures]

`hold` is 5.6 s; `release` returns to idle in 0.35 s as the move begins.
"""
import math
import sys
from pathlib import Path
sys.path.insert(0, str(Path(__file__).parent))
from pokemon import Pokemon

ROOT = Path(__file__).resolve().parents[2]
CLIP = ROOT / "src/main/resources/assets/companions/bedrock/animations/companions_sylveon.animation.json"
IN, FULL, OUT = 0.42, 2.0, 0.35
WAIT = 5.6

# Values are additive to Cobblemon's ground_idle clip. Paws and ribbons arrive
# after the chest, each with its own delay, so the pose reads as one long breath.
POSES = {
    # Cobblemon's ground_idle leaves the lowest pixel cuboid a few thousandths
    # below y=0. A tiny whole-body lift clears the plane without reading as flight.
    "body": ((0, 0.4, 0), 0.0, "move"),
    "torso": ((-5.0, 0, 0), 0.0, "turn"),
    "torso2": ((-8.0, 0, 0), 0.02, "turn"),
    "torso3": ((-5.0, 0, 0), 0.04, "turn"),
    "neck": ((-3.0, 0, 0), 0.07, "turn"),
    "head_angle": ((10.0, 0, 0), 0.12, "turn"),
    "ear_left": ((-5, 0, -3), 0.16, "turn"),
    "ear_right": ((-4, 0, 3), 0.19, "turn"),
    "tail": ((-5, 0, 0), 0.24, "turn"),
    "tail2": ((7, 0, 0), 0.32, "turn"),
    "tail3": ((-6, 0, 0), 0.39, "turn"),
}

# Sylveon's right paw rises first, then the left paw and shoulder settle to keep
# the stance balanced. The elbow folds under the lifted paw instead of clipping it.
POSES.update({
    "front_leg_right": ((-24, 0, 0), 0.25, "turn"),
    "elbow_right": ((-38, 0, 0), 0.34, "turn"),
    "frontpaw_right": ((18, 0, 0), 0.42, "turn"),
    "front_leg_left": ((-2, 0, 0), 0.37, "turn"),
    "elbow_left": ((3, 0, 0), 0.45, "turn"),
    "frontpaw_left": ((-1, 0, 0), 0.50, "turn"),
})


def ribbon_poses(prefix, side, count, start, delay, base, swing):
    """Delayed wave through a ribbon chain, with the near bow moving first."""
    result = {}
    for i in range(1, count + 1):
        key = f"{prefix}{side}" if i == 1 else f"{prefix}{side}{i}"
        result[key] = (base, start + delay * (i - 1), swing, i)
    return result


RIBBONS = {}
RIBBONS.update(ribbon_poses("ribbon_neck_", "left", 8, 0.18, 0.095, (0, -17, -8), 1.0))
RIBBONS.update(ribbon_poses("ribbon_neck_", "right", 8, 0.31, 0.082, (0, 16, 10), -1.0))
RIBBONS.update(ribbon_poses("ribbon_ear_", "left", 6, 0.23, 0.11, (0, -14, -10), -1.0))
RIBBONS.update(ribbon_poses("ribbon_ear_", "right", 6, 0.39, 0.10, (0, 14, 11), 1.0))


def model(seconds):
    p = Pokemon(ROOT / "local/cobblemon.jar", "0700_sylveon", "ground_idle")
    p.seconds = seconds
    return p


def hold():
    p = model(WAIT)
    for n, (bone, (pose, late, what)) in enumerate(POSES.items()):
        if bone not in p.bones:
            continue
        # Anticipation, then a readable chest-first inhale; strength is reached
        # at exactly 2 s and the small breath continues throughout the long hold.
        body_offset = bone == "body"
        keys = {0: pose if body_offset else (0, 0, 0), 0.14: pose if body_offset else tuple(-0.10 * v for v in pose)}
        t = IN + late + 0.12
        while t < WAIT - 0.12:
            charge = min(1.0, max(0.0, t / FULL))
            ripple = math.sin(t * 2.15 - n * 0.55)
            if bone == "body":
                keys[t] = pose
            elif bone.startswith("front") or bone.startswith("elbow"):
                keys[t] = (pose[0] * charge + 0.65 * charge * ripple, pose[1] * charge, pose[2] * charge + 0.45 * charge * math.cos(t * 2.3 + n))
            else:
                keys[t] = (pose[0] * charge + pose[0] * 0.045 * math.sin(t * 2.8 + n * 0.45) + 1.15 * charge * ripple, pose[1] * charge + 0.7 * charge * math.sin(t * 2.1 + n), pose[2] * charge + 0.7 * charge * math.cos(t * 2.35 + n))
            t += 0.10
        keys[FULL] = pose
        keys[WAIT] = pose
        p.flow(bone, keys, late, what)

    # A small translation through the chest makes the breath read vertically;
    # separate torso links keep the lift smooth into the neck.
    for bone, amount, late in (("torso", 0.45, 0.0), ("torso2", 0.4, 0.02), ("torso3", 0.3, 0.04)):
        if bone in p.bones:
            p.flow(bone, {
                0: (0, 0, 0), 0.14: (0, 0, 0), IN: (0, 0.12, 0),
                1.0: (0, amount * 0.5, 0), FULL: (0, amount, 0),
                2.6: (0, amount * 0.98, 0), 3.2: (0, amount, 0),
                3.8: (0, amount * 0.97, 0), 4.5: (0, amount, 0), WAIT: (0, amount, 0),
            }, late, "move")

    # Part the mouth for the sustained note. Release closes it together with
    # the pose over 0.35 s.
    p.snap("mouth_open_thin", {0: (0, 0, 0), 0.14: (0, 0, -0.2), WAIT: (0, 0, -0.2)})

    for bone, (base, start, swing, i) in RIBBONS.items():
        if bone not in p.bones:
            continue
        # Base pose ramps in after the ribbons nearest the bow. Different
        # phases and delays keep the long flat strips separated and buoyant.
        p.flow(bone, {
            0.0: (0, 0, 0),
            0.14: (0, 0, 0),
            start: tuple(v * 0.12 for v in base),
            start + 0.44: base,
            1.0: tuple(v * 0.50 for v in base),
            2.0: base,
            2.45: (base[0] + 1.8 * swing, base[1] - 1.8 * swing, base[2] + 1.0 * swing),
            3.15: (base[0] - 1.5 * swing, base[1] + 1.5 * swing, base[2] - 1.2 * swing),
            3.9: (base[0] + 1.4 * swing, base[1] - 1.3 * swing, base[2] + 0.9 * swing),
            4.65: (base[0] - 1.1 * swing, base[1] + 1.1 * swing, base[2] - 0.8 * swing),
            WAIT: base,
        }, start + i * 0.01, "turn")
    return p


def release():
    p = model(OUT)
    for bone, (pose, _, what) in POSES.items():
        if bone in p.bones:
            end = pose if bone == "body" else (0, 0, 0)
            p.flow(bone, {0: pose, OUT: end}, 0, what)
    for bone, (base, _, _, _) in RIBBONS.items():
        if bone in p.bones:
            p.flow(bone, {0: base, 0.12: tuple(v * 0.72 for v in base), OUT: (0, 0, 0)}, 0, "turn")
    for bone, amount in (("torso", 0.45), ("torso2", 0.4), ("torso3", 0.3)):
        if bone in p.bones:
            p.flow(bone, {0: (0, amount, 0), OUT: (0, 0, 0)}, 0, "move")
    p.snap("mouth_open_thin", {0: (0, 0, -0.2), 0.12: (0, 0, -0.12), OUT: (0, 0, 0)})
    return p


if __name__ == "__main__":
    release().write(CLIP, "animation.companions_sylveon.release", OUT)
    p = hold()
    p.write(CLIP, "animation.companions_sylveon.hold", WAIT)
    print("Wrote hold & release to", CLIP.relative_to(ROOT))
    if "--" in sys.argv:
        out = Path(sys.argv[sys.argv.index("--") + 1])
        out.mkdir(parents=True, exist_ok=True)
        p.stage(eye=(-3.0, 3.6, 2.0), look=(0, 0.05, 1.15), width=640, height=640)
        p.scene.cycles.samples = 32
        p.scene.cycles.use_denoising = False
        for name, frame in (("before", 0), ("half", 20), ("full", 40), ("sustain", 88)):
            p.shoot(frame, str(out / f"sylveon_{name}.png"))
        r = release()
        r.stage(eye=(-3.0, 3.6, 2.0), look=(0, 0.05, 1.15), width=640, height=640)
        r.scene.cycles.samples = 32
        r.scene.cycles.use_denoising = False
        r.shoot(3.5, str(out / "sylveon_release.png"))
