"""Pidgeot's flight: a tight raptor crouch, a surging wingbeat burst, and a flared talon landing.

    ~/bpy/bin/python tools/blender/pidgeot_flight.py [folder for preview pictures] [clip]

Cobblemon's ground pose uses `wing_closed_*` while `air_fly` swaps to `wing_open_*` (and `Trip` calls
`setFlying(true)` at 0.4 s). `takeoff` animates both sets so the crouch reads on the ground and the
power downstroke punches cleanly right after launch.
"""
import sys
from pathlib import Path
sys.path.insert(0, str(Path(__file__).parent))
from pokemon import Pokemon

ROOT = Path(__file__).resolve().parents[2]
CLIP = ROOT / "src/main/resources/assets/companions/bedrock/animations/companions_pidgeot.animation.json"
ONLY = sys.argv[2] if len(sys.argv) > 2 else ""


def clip(name, idle, seconds, times, poses):
    """[poses] has one pose per time for each bone. `late` delays a bone for flowing motion."""
    if ONLY and ONLY != name:
        return
    p = Pokemon(ROOT / "local/cobblemon.jar", "0018_pidgeot", idle)
    for (bone, what, late), values in poses.items():
        for side, s in (("right", 1), ("left", -1)) if "*" in bone else (("", 1),):
            p.key(bone.replace("*", side), 0, **{what: (0, 0, 0)})
            for t, (x, y, z) in zip(times, values):
                p.key(bone.replace("*", side), min(t + late, seconds - 0.05), **{what: (x, y * s, z * s)})
            p.key(bone.replace("*", side), seconds, **{what: (0, 0, 0)})
    p.write(CLIP, f"animation.companions_pidgeot.{name}", seconds)
    print("Wrote", name)
    if len(sys.argv) > 1:
        out = Path(sys.argv[1])
        out.mkdir(parents=True, exist_ok=True)
        p.stage(eye=(-7.5, 3.6, 2.5), look=(0, 0.1, 1.4))
        for f in range(0, round(seconds * 20) + 1, 2):
            p.shoot(f, str(out / f"pidgeot_{name}_{f:03d}.png"))


# Low crouch with chest pitched and closed wings puffed, then spring upward as open wings slam down.
clip("takeoff", "ground_idle", 1.0, (0.14, 0.34, 0.46, 0.72), {
    ("body", "move", 0): ((0, -0.4, 0), (0, -3.4, 1.6), (0, 3.6, -2.0), (0, 1.2, -0.6)),
    ("torso", "turn", 0): ((4, 0, 0), (26, 0, 0), (-14, 0, 0), (-4, 0, 0)),
    ("chest", "turn", 0.01): ((3, 0, 0), (14, 0, 0), (-10, 0, 0), (-3, 0, 0)),
    ("neck", "turn", 0.02): ((-3, 0, 0), (-20, 0, 0), (14, 0, 0), (4, 0, 0)),
    ("neck2", "turn", 0.03): ((-2, 0, 0), (-12, 0, 0), (10, 0, 0), (3, 0, 0)),
    ("head", "turn", 0.04): ((2, 0, 0), (-12, 0, 0), (10, 0, 0), (2, 0, 0)),
    ("hair", "turn", 0.05): ((0, 0, 0), (6, 0, 0), (-14, 0, 0), (-6, 0, 0)),
    ("hair2", "turn", 0.08): ((0, 0, 0), (4, 0, 0), (-12, 0, 0), (-5, 0, 0)),
    ("leg_*", "turn", 0): ((4, 0, 0), (-34, 0, 0), (32, 0, 0), (18, 0, 0)),
    ("foot_*", "turn", 0.02): ((-2, 0, 0), (18, 0, 0), (22, 0, 0), (10, 0, 0)),
    ("wing_closed_*", "turn", 0): ((0, 0, 0), (-14, 16, 10), (10, -10, -8), (0, 0, 0)),
    ("wing_closed_*2", "turn", 0.03): ((0, 0, 0), (-10, 8, 6), (8, -6, -4), (0, 0, 0)),
    ("wing_open_*", "turn", 0): ((0, 0, 0), (0, 0, 28), (6, -8, -44), (0, 0, -10)),
    ("wing_open_*2", "turn", 0.03): ((0, 0, 0), (0, 0, 14), (0, -6, -24), (0, 0, -6)),
    ("wing_open_*3", "turn", 0.06): ((0, 0, 0), (0, 0, 10), (0, -4, -18), (0, 0, -4)),
    ("tail", "turn", 0.02): ((-2, 0, 0), (-18, 0, 0), (16, 0, 0), (5, 0, 0)),
    ("tail2", "turn", 0.05): ((-2, 0, 0), (-20, 0, 0), (20, 0, 0), (6, 0, 0)),
})

# One falcon surge: wings sweep high and back, snap hard forward-down, then tuck slightly into a fast dive-glide.
clip("boost", "air_fly", 1.6, (0.20, 0.36, 0.56, 1.12), {
    ("body", "turn", 0): ((-12, 0, 0), (14, 0, 0), (16, 0, 0), (10, 0, 0)),
    ("body", "move", 0): ((0, 2.2, 2.6), (0, -1.6, -4.8), (0, -0.4, -3.2), (0, 0, -1.8)),
    ("chest", "turn", 0.01): ((-8, 0, 0), (10, 0, 0), (6, 0, 0), (4, 0, 0)),
    ("neck", "turn", 0.02): ((-10, 0, 0), (4, 0, 0), (-6, 0, 0), (-4, 0, 0)),
    ("head", "turn", 0.04): ((-6, 0, 0), (4, 0, 0), (-8, 0, 0), (-6, 0, 0)),
    ("hair", "turn", 0.05): ((2, 0, 0), (-6, 0, 0), (-8, 0, 0), (-4, 0, 0)),
    ("hair2", "turn", 0.09): ((2, 0, 0), (-5, 0, 0), (-6, 0, 0), (-3, 0, 0)),
    ("wing_open_*", "turn", 0): ((0, 12, 40), (8, -14, -52), (-4, 16, -24), (-2, 12, -16)),
    ("wing_open_*2", "turn", 0.03): ((0, 8, 18), (0, -10, -24), (0, 10, -10), (0, 8, -8)),
    ("wing_open_*3", "turn", 0.06): ((0, 6, 16), (0, -8, -22), (0, 8, -8), (0, 6, -6)),
    ("wing_open_*4", "turn", 0.09): ((0, 4, 14), (0, -6, -18), (0, 6, -4), (0, 4, -4)),
    ("leg_*", "turn", 0.02): ((-10, 0, 0), (14, 0, 0), (18, 0, 0), (12, 0, 0)),
    ("tail", "turn", 0.03): ((10, 0, 0), (-12, 0, 0), (-6, 0, 0), (-4, 0, 0)),
    ("tail2", "turn", 0.06): ((12, 0, 0), (-16, 0, 0), (-4, 0, 0), (-2, 0, 0)),
    ("tail_left", "turn", 0.04): ((0, -6, 0), (0, -10, 0), (0, 4, 0), (0, 2, 0)),
    ("tail_right", "turn", 0.04): ((0, 6, 0), (0, 10, 0), (0, -4, 0), (0, -2, 0)),
})

# Brake upright in the air, cup the wide wings forward against the wind, fan the tail, and swing talons ahead.
clip("landing", "air_fly", 1.0, (0.16, 0.34, 0.56, 0.80), {
    ("body", "turn", 0): ((-26, 0, 0), (-48, 0, 0), (-44, 0, 0), (-16, 0, 0)),
    ("body", "move", 0): ((0, 1.0, 1.0), (0, 2.2, 2.0), (0, -1.8, 1.0), (0, -1.6, 0)),
    ("chest", "turn", 0.01): ((-8, 0, 0), (-14, 0, 0), (4, 0, 0), (2, 0, 0)),
    ("neck", "turn", 0.03): ((8, 0, 0), (14, 0, 0), (6, 0, 0), (0, 0, 0)),
    ("head", "turn", 0.04): ((6, 0, 0), (10, 0, 0), (4, 0, 0), (0, 0, 0)),
    ("hair", "turn", 0.06): ((-8, 0, 0), (-14, 0, 0), (4, 0, 0), (2, 0, 0)),
    ("wing_open_*", "turn", 0): ((0, -8, 22), (-6, -18, 36), (4, -10, -26), (0, 0, 10)),
    ("wing_open_*2", "turn", 0.03): ((0, -8, 10), (0, -14, 16), (0, -8, -14), (0, 0, 4)),
    ("wing_open_*3", "turn", 0.06): ((0, -6, 10), (0, -12, 16), (0, -6, -16), (0, 0, 4)),
    ("leg_*", "turn", 0): ((-26, 0, 0), (-58, 0, 0), (-36, 0, 0), (-12, 0, 0)),
    ("foot_*", "turn", 0.03): ((-10, 0, 0), (-26, 0, 0), (-12, 0, 0), (0, 0, 0)),
    ("tail", "turn", 0.02): ((12, 0, 0), (24, 0, 0), (14, 0, 0), (4, 0, 0)),
    ("tail2", "turn", 0.05): ((12, 0, 0), (26, 0, 0), (-4, 0, 0), (0, 0, 0)),
    ("tail_left", "turn", 0.04): ((0, 10, 0), (0, 18, 0), (0, 10, 0), (0, 2, 0)),
    ("tail_right", "turn", 0.04): ((0, -10, 0), (0, -18, 0), (0, -10, 0), (0, -2, 0)),
})
