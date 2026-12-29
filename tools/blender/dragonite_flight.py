"""Dragonite's flight: a heavy spring off the ground, a broad tail-whip surge, and a braced feet-first landing.

    ~/bpy/bin/python tools/blender/dragonite_flight.py [folder for preview pictures] [clip]

Cobblemon's Dragonite flaps its wings mostly on the Y axis (`wing_left` / `wing_right` and `*2`), and already
pitches `torso` +55° forward in `air_fly`. These clips add weight on top of those poses.
"""
import sys
from pathlib import Path
sys.path.insert(0, str(Path(__file__).parent))
from pokemon import Pokemon

ROOT = Path(__file__).resolve().parents[2]
CLIP = ROOT / "src/main/resources/assets/companions/bedrock/animations/companions_dragonite.animation.json"
ONLY = sys.argv[2] if len(sys.argv) > 2 else ""


def clip(name, idle, seconds, times, poses):
    """[poses] has one pose per time for each bone. `late` delays a bone for flowing motion."""
    if ONLY and ONLY != name:
        return
    p = Pokemon(ROOT / "local/cobblemon.jar", "0149_dragonite", idle)
    for (bone, what, late), values in poses.items():
        for side, s in (("right", 1), ("left", -1)) if "*" in bone else (("", 1),):
            p.key(bone.replace("*", side), 0, **{what: (0, 0, 0)})
            for t, (x, y, z) in zip(times, values):
                p.key(bone.replace("*", side), min(t + late, seconds - 0.05), **{what: (x, y * s, z * s)})
            p.key(bone.replace("*", side), seconds, **{what: (0, 0, 0)})
    p.write(CLIP, f"animation.companions_dragonite.{name}", seconds)
    print("Wrote", name)
    if len(sys.argv) > 1:
        out = Path(sys.argv[1])
        out.mkdir(parents=True, exist_ok=True)
        p.stage(eye=(-9.5, 4.5, 3.2), look=(0, 0.2, 2.0))
        for f in range(0, round(seconds * 20) + 1, 2):
            p.shoot(f, str(out / f"dragonite_{name}_{f:03d}.png"))


# Deep bend on its legs with wings pulled back wide, then heave skyward with tail sweeping down for lift.
clip("takeoff", "ground_idle", 1.0, (0.14, 0.34, 0.46, 0.72), {
    ("body", "move", 0): ((0, -0.8, 0), (0, -7.2, 2.8), (0, 4.6, -2.5), (0, 1.5, -0.8)),
    ("torso", "turn", 0): ((-2, 0, 0), (28, 0, 0), (-18, 0, 0), (-5, 0, 0)),
    ("neck", "turn", 0.02): ((2, 0, 0), (-18, 0, 0), (12, 0, 0), (4, 0, 0)),
    ("head", "turn", 0.04): ((2, 0, 0), (-12, 0, 0), (8, 0, 0), (2, 0, 0)),
    ("arm_*", "turn", 0.02): ((0, 4, 6), (0, -14, -14), (0, 18, 16), (0, 6, 6)),
    ("leg_*", "turn", 0): ((2, 0, 0), (-38, 0, 0), (28, 0, 0), (12, 0, 0)),
    ("leg_*2", "turn", 0.01): ((-2, 0, 0), (52, 0, 0), (-14, 0, 0), (0, 0, 0)),
    ("wing_*", "turn", 0): ((0, 4, 0), (0, -28, 0), (0, 38, 0), (0, 10, 0)),
    ("wing_*2", "turn", 0.02): ((0, 2, 0), (0, -14, 0), (0, 22, 0), (0, 6, 0)),
    ("tail1", "turn", 0.02): ((2, 0, 0), (-14, 0, 0), (22, 0, 0), (8, 0, 0)),
    ("tail3", "turn", 0.06): ((2, 0, 0), (-18, 0, 0), (26, 0, 0), (8, 0, 0)),
    ("tail5", "turn", 0.10): ((2, 0, 0), (-20, 0, 0), (28, 0, 0), (10, 0, 0)),
})

# One heavy beat: draw the wings back and wide on Y, slam them forward, then pitch nose-down into a fast cruise.
clip("boost", "air_fly", 1.6, (0.22, 0.38, 0.56, 1.15), {
    ("body", "turn", 0): ((-14, 0, 0), (10, 0, 0), (14, 0, 0), (8, 0, 0)),
    ("body", "move", 0): ((0, 2.4, 2.8), (0, -1.6, -4.6), (0, -0.3, -2.8), (0, 0, -1.6)),
    ("torso", "turn", 0.01): ((-8, 0, 0), (10, 0, 0), (5, 0, 0), (4, 0, 0)),
    ("neck", "turn", 0.02): ((-10, 0, 0), (4, 0, 0), (-6, 0, 0), (-4, 0, 0)),
    ("head", "turn", 0.04): ((-6, 0, 0), (4, 0, 0), (-8, 0, 0), (-6, 0, 0)),
    ("antenna_*", "turn", 0.05): ((-6, 0, 0), (10, 0, 0), (14, 0, 0), (8, 0, 0)),
    ("arm_*", "turn", 0.02): ((0, -10, -10), (0, 14, 12), (0, 18, 16), (0, 14, 12)),
    ("wing_*", "turn", 0): ((-10, -26, 0), (10, 36, 0), (-4, 16, 0), (-2, 10, 0)),
    ("wing_*2", "turn", 0.02): ((0, -14, 0), (0, 20, 0), (0, 8, 0), (0, 4, 0)),
    ("leg_*", "turn", 0.02): ((-12, 0, 0), (16, 0, 0), (14, 0, 0), (10, 0, 0)),
    ("tail1", "turn", 0.03): ((10, 0, 0), (-12, 0, 0), (-4, 0, 0), (-4, 0, 0)),
    ("tail3", "turn", 0.07): ((14, 0, 0), (-16, 0, 0), (2, 0, 0), (0, 0, 0)),
    ("tail5", "turn", 0.11): ((16, 0, 0), (-18, 0, 0), (4, 0, 0), (0, 0, 0)),
})

# Sit back upright in the air, flare both wings forward on Y to brake, and reach down with thick legs to absorb weight.
clip("landing", "air_fly", 1.0, (0.16, 0.34, 0.56, 0.78), {
    ("body", "turn", 0): ((-28, 0, 0), (-50, 0, 0), (-46, 0, 0), (-16, 0, 0)),
    ("body", "move", 0): ((0, 1.0, 1.0), (0, 2.2, 2.2), (0, -2.2, 1.0), (0, -1.8, 0)),
    ("torso", "turn", 0.01): ((-10, 0, 0), (-16, 0, 0), (4, 0, 0), (2, 0, 0)),
    ("neck", "turn", 0.03): ((8, 0, 0), (14, 0, 0), (6, 0, 0), (0, 0, 0)),
    ("head", "turn", 0.04): ((6, 0, 0), (10, 0, 0), (4, 0, 0), (0, 0, 0)),
    ("wing_*", "turn", 0): ((6, 18, 0), (10, 28, 0), (-8, -22, 0), (2, 6, 0)),
    ("wing_*2", "turn", 0.02): ((0, 10, 0), (0, 16, 0), (0, -12, 0), (0, 4, 0)),
    ("arm_*", "turn", 0.02): ((0, -8, -8), (0, -16, -12), (0, 10, 8), (0, 4, 4)),
    ("leg_*", "turn", 0): ((-20, 0, 0), (-44, 0, 0), (-26, 0, 0), (-8, 0, 0)),
    ("leg_*2", "turn", 0.02): ((10, 0, 0), (24, 0, 0), (14, 0, 0), (4, 0, 0)),
    ("tail1", "turn", 0.03): ((10, 0, 0), (20, 0, 0), (10, 0, 0), (2, 0, 0)),
    ("tail3", "turn", 0.07): ((10, 0, 0), (22, 0, 0), (-6, 0, 0), (0, 0, 0)),
    ("tail5", "turn", 0.11): ((12, 0, 0), (24, 0, 0), (-8, 0, 0), (0, 0, 0)),
})
