"""Glaceon while the trainer holds G: a low, precise crouch with a tail-to-nose shiver.

    blender -b --factory-startup -P tools/blender/glaceon_hold.py -- [preview folder]

The hold is 5.6 s and reaches full strength at 2 s. The 0.35 s release unwinds
the pose as Ice Beam begins. Both clips are additive to `ground_idle`.
"""
import math
import sys
from pathlib import Path
sys.path.insert(0, str(Path(__file__).parent))
from pokemon import Pokemon

ROOT = Path(__file__).resolve().parents[2]
CLIP = ROOT / "src/main/resources/assets/companions/bedrock/animations/companions_glaceon.animation.json"
IN, FULL, OUT = 0.38, 2.0, 0.35
WAIT = 5.6

# key: (full pose, tremble, delay, channel). The delay walks from the tail
# through the spine and neck to the nose. All bones are from Glaceon's real rig.
POSES = {
    # Hips rise a touch as the chest drops into the stalking crouch.
    "body_move": ((0, 3.5, 0), 0.10, 0.0, "move"),
    "torso": ((11, 0, 0), 0.35, 0.02, "turn"),
    "torso2": ((13, 0, 0), 0.50, 0.04, "turn"),
    "torso3": ((10, 0, 0), 0.65, 0.07, "turn"),
    "neck": ((-10, 0, 0), 0.85, 0.11, "turn"),
    "head_angle": ((12, 0, 0), 1.10, 0.15, "turn"),
    # Rear legs brace the lifted hips; ankles and feet settle late to the floor.
    "back_leg_left": ((-11, 4, -4), 0.45, 0.03, "turn"),
    "knee_left": ((17, 0, 0), 0.45, 0.06, "turn"),
    "ankle_left": ((-13, 0, 0), 0.40, 0.10, "turn"),
    "foot_left": ((2, 0, 3), 0.30, 0.12, "turn"),
    "foot_left_move": ((0, 0.3, 0), 0.0, 0.0, "move"),
    "back_leg_right": ((-11, -4, 4), 0.50, 0.04, "turn"),
    "knee_right": ((17, 0, 0), 0.50, 0.07, "turn"),
    "ankle_right": ((-13, 0, 0), 0.40, 0.11, "turn"),
    "foot_right": ((2, 0, -3), 0.35, 0.13, "turn"),
    "foot_right_move": ((0, 0.3, 0), 0.0, 0.13, "move"),
    # Forelegs fold underneath the lowered shoulders, with paws gripping low.
    "front_leg_left": ((17, -5, -4), 0.50, 0.08, "turn"),
    "elbow_left": ((-25, 0, 0), 0.60, 0.13, "turn"),
    "frontpaw_left": ((8, 0, 2), 0.35, 0.17, "turn"),
    "frontpaw_left_move": ((0, 0.3, 0), 0.0, 0.0, "move"),
    "front_leg_right": ((17, 5, 4), 0.55, 0.09, "turn"),
    "elbow_right": ((-25, 0, 0), 0.65, 0.14, "turn"),
    "frontpaw_right": ((8, 0, -2), 0.40, 0.18, "turn"),
    "frontpaw_right_move": ((0, 0.3, 0), 0.0, 0.0, "move"),
    # The flat ears lift and open; the four-part cheek tassels drift after them.
    "ear_left": ((-14, -8, -11), 0.65, 0.12, "turn"),
    "ear2_right": ((-9, -6, -6), 0.75, 0.18, "turn"),
    "ear_right": ((-14, 8, 11), 0.70, 0.14, "turn"),
    "ear2_left": ((-9, 6, 6), 0.80, 0.20, "turn"),
    "hair_left": ((-9, -8, -5), 0.70, 0.17, "turn"),
    "hair_left2": ((-7, -6, -3), 0.80, 0.21, "turn"),
    "hair_left3": ((-6, -5, -2), 0.95, 0.25, "turn"),
    "hair_left4": ((-5, -4, -2), 1.05, 0.29, "turn"),
    "hair_right": ((-9, 8, 5), 0.75, 0.19, "turn"),
    "hair_right2": ((-7, 6, 3), 0.85, 0.23, "turn"),
    "hair_right3": ((-6, 5, 2), 1.00, 0.27, "turn"),
    "hair_right4": ((-5, 4, 2), 1.10, 0.31, "turn"),
    # A four-link tail curls up, then shivers in a delayed wave.
    "tail": ((-14, 0, 0), 1.15, 0.01, "turn"),
    "tail2": ((16, 0, 0), 1.35, 0.04, "turn"),
    "tail3": ((-18, 0, 0), 1.55, 0.07, "turn"),
    "tail4": ((18, 0, 0), 1.70, 0.10, "turn"),
}

# Progress of the traveling shiver: tail tip, hips, chest, neck, then nose.
WAVE_PHASE = {
    "tail": 0.0, "tail2": 0.58, "tail3": 1.16, "tail4": 1.74,
    "body": 2.25, "torso": 2.82, "torso2": 3.39, "torso3": 3.96,
    "neck": 4.53, "head_angle": 5.10,
}


def _bone(key):
    return key[:-5] if key.endswith("_move") else key


def model(seconds):
    p = Pokemon(ROOT / "local/cobblemon.jar", "0471_glaceon", "ground_idle")
    p.seconds = seconds
    return p


def hold():
    p = model(WAIT)
    for n, (key, (pose, shake, late, what)) in enumerate(POSES.items()):
        bone = _bone(key)
        if bone not in p.bones:
            continue
        # The half pose is about half size at 1 s. It does not arrive all at once.
        at_in = tuple(v * (IN / FULL) for v in pose)
        keys = {0: pose if bone in ("foot_left", "foot_right", "frontpaw_left", "frontpaw_right") and what == "move" else (0, 0, 0), 0.12: pose if bone in ("foot_left", "foot_right", "frontpaw_left", "frontpaw_right") and what == "move" else ((0, 0, 0) if what == "move" else tuple(-0.10 * v for v in pose)), IN: at_in}
        t, i = IN + 0.08, 0
        while t < WAIT - 0.1:
            charge = min(1.0, max(0.0, t / FULL))
            # Independent phases send a fine tremble from tail to nose and keep
            # the 2-to-5-second hold from freezing into a still frame.
            wave = math.sin(t * 4.1 - WAVE_PHASE.get(bone, n * 0.45))
            tremor = shake * (0.16 + 0.84 * charge) * wave
            breath = 1.0 + 0.045 * math.sin(t * 3.0 + n * 0.32)
            keys[t] = tuple(v * charge * breath + tremor * (1.0 if axis == 0 else 0.22) for axis, v in enumerate(pose))
            t, i = t + 0.08, i + 1
        keys[FULL] = pose
        keys[WAIT] = pose
        p.flow(bone, keys, late, what)
    # A small open mouth supports the held breath; release restores the idle face.
    p.snap("mouth_open_thin", {0: (0, 0, 0), 0.14: (0, 0, -0.2), WAIT: (0, 0, -0.2)})
    return p


def release():
    p = model(OUT)
    for key, (pose, _, _, what) in POSES.items():
        bone = _bone(key)
        if bone in p.bones:
            p.flow(bone, {0: pose, OUT: pose if bone in ("foot_left", "foot_right", "frontpaw_left", "frontpaw_right") and what == "move" else (0, 0, 0)}, 0, what)
    p.snap("mouth_open_thin", {0: (0, 0, -0.2), 0.12: (0, 0, -0.12), OUT: (0, 0, 0)})
    return p


if __name__ == "__main__":
    release().write(CLIP, "animation.companions_glaceon.release", OUT)
    p = hold()
    p.write(CLIP, "animation.companions_glaceon.hold", WAIT)
    print("Wrote hold & release to", CLIP.relative_to(ROOT))
    if "--" in sys.argv:
        out = Path(sys.argv[sys.argv.index("--") + 1])
        out.mkdir(parents=True, exist_ok=True)
        p.stage(eye=(-3.8, 4.1, 2.7), look=(0, 0.0, 1.0), width=640, height=640)
        p.scene.cycles.samples = 32
        p.scene.cycles.use_denoising = False
        for name, frame in (("before", 1), ("half", 20), ("full", 40), ("sustain", 90)):
            p.shoot(frame, str(out / f"glaceon_{name}.png"))
        p.stage(eye=(3.8, -4.2, 4.4), look=(0, 0.0, 1.0), width=640, height=640)
        p.scene.cycles.samples = 32
        p.scene.cycles.use_denoising = False
        p.shoot(40, str(out / "glaceon_rear_above.png"))
        r = release()
        r.stage(eye=(-3.8, 4.1, 2.7), look=(0, 0.0, 1.0), width=640, height=640)
        r.scene.cycles.samples = 32
        r.scene.cycles.use_denoising = False
        r.shoot(3.5, str(out / "glaceon_release.png"))
