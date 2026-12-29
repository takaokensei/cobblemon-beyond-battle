"""Charizard's flight: the leap from the ground, the wing beat that shoots it forward, and the landing.

    python tools/blender/charizard_flight.py [folder for preview pictures]

Cobblemon already has the calm flying pose. These clips go on top of it for the moments that need weight.
Times match `Trip`: the leap leaves the ground after 0.4 s, and the boost starts 0.55 s later.
"""
import sys
from pathlib import Path
sys.path.insert(0, str(Path(__file__).parent))
from pokemon import Pokemon

ROOT = Path(__file__).resolve().parents[2]
CLIP = ROOT / "src/main/resources/assets/companions/bedrock/animations/companions_charizard.animation.json"
ONLY = sys.argv[2] if len(sys.argv) > 2 else ""


def clip(name, idle, seconds, times, poses):
    """[poses] has one pose per time for each bone. `late` moves the poses of a bone, so the body flows."""
    if ONLY and ONLY != name:
        return
    p = Pokemon(ROOT / "local/cobblemon.jar", "0006_charizard", idle)
    for (bone, what, late), values in poses.items():
        for side, s in (("right", 1), ("left", -1)) if "*" in bone else (("", 1),):
            p.key(bone.replace("*", side), 0, **{what: (0, 0, 0)})
            for t, (x, y, z) in zip(times, values):
                p.key(bone.replace("*", side), min(t + late, seconds - 0.05), **{what: (x, y * s, z * s)})
            p.key(bone.replace("*", side), seconds, **{what: (0, 0, 0)})
    p.write(CLIP, f"animation.companions_charizard.{name}", seconds)
    print("Wrote", name)
    if len(sys.argv) > 1:
        p.stage(eye=(-9.0, 4.5, 3.4), look=(0, 0.2, 1.9))
        for f in range(0, round(seconds * 20) + 1, 2):
            p.shoot(f, str(Path(sys.argv[1]) / f"{name}_{f:03d}.png"))


# Down onto its legs with the wings high, then everything stretches at once and the wings slam down.
clip("takeoff", "ground_idle", 1.0, (0.14, 0.34, 0.46, 0.70), {
    ("body", "move", 0): ((0, 0.6, 0), (0, -5.5, 2), (0, 3, -2), (0, 1, 0)),
    ("torso", "turn", 0): ((-3, 0, 0), (24, 0, 0), (-16, 0, 0), (-5, 0, 0)),
    ("torso2", "turn", 0.01): ((-2, 0, 0), (12, 0, 0), (-10, 0, 0), (-3, 0, 0)),
    ("neck", "turn", 0.02): ((3, 0, 0), (-20, 0, 0), (12, 0, 0), (4, 0, 0)),
    ("neck3", "turn", 0.04): ((2, 0, 0), (-16, 0, 0), (12, 0, 0), (4, 0, 0)),
    ("head", "turn", 0.05): ((2, 0, 0), (-10, 0, 0), (8, 0, 0), (2, 0, 0)),
    ("leg_*", "turn", 0): ((2, 0, 0), (-38, 0, 0), (26, 0, 0), (10, 0, 0)),
    ("knee_*", "turn", 0): ((-2, 0, 0), (58, 0, 0), (-14, 0, 0), (0, 0, 0)),
    ("foot_*", "turn", 0): ((0, 0, 0), (-22, 0, 0), (34, 0, 0), (18, 0, 0)),
    ("shoulder_*", "turn", 0.02): ((0, 4, 4), (0, -14, -16), (0, 16, 18), (0, 5, 6)),
    ("wing_*_base", "turn", 0): ((0, 0, -6), (0, 10, 48), (0, -6, -58), (0, 0, -14)),
    ("wing_*_bend", "turn", 0.03): ((0, 0, -4), (0, 24, 14), (0, -14, -18), (0, 0, -6)),
    ("wing_*_mid", "turn", 0.06): ((0, 0, -4), (0, 18, 16), (0, -10, -26), (0, 0, -8)),
    ("wing_*_end", "turn", 0.09): ((0, 0, 0), (0, 10, 12), (0, -8, -22), (0, 0, -8)),
    ("tail", "turn", 0.02): ((2, 0, 0), (-14, 0, 0), (20, 0, 0), (6, 0, 0)),
    ("tail3", "turn", 0.06): ((2, 0, 0), (-18, 0, 0), (26, 0, 0), (8, 0, 0)),
    ("tail5", "turn", 0.10): ((2, 0, 0), (-20, 0, 0), (28, 0, 0), (8, 0, 0)),
})

# One great beat: the wings gather high, slam down, and beat low and wide while the body flies like an arrow.
clip("boost", "air_fly", 1.6, (0.22, 0.38, 0.55, 1.15), {
    ("body", "turn", 0): ((-16, 0, 0), (8, 0, 0), (12, 0, 0), (10, 0, 0)),
    ("body", "move", 0): ((0, 2.5, 3), (0, -1.5, -5), (0, 0, -3), (0, 0, -2)),
    ("torso2", "turn", 0.01): ((-10, 0, 0), (12, 0, 0), (5, 0, 0), (4, 0, 0)),
    ("neck", "turn", 0.02): ((-12, 0, 0), (4, 0, 0), (-6, 0, 0), (-5, 0, 0)),
    ("neck3", "turn", 0.04): ((-10, 0, 0), (2, 0, 0), (-6, 0, 0), (-5, 0, 0)),
    ("head", "turn", 0.05): ((-6, 0, 0), (4, 0, 0), (-8, 0, 0), (-8, 0, 0)),
    ("wing_*_base", "turn", 0): ((0, 6, 42), (0, -8, -48), (-4, 6, -16), (-3, 5, -12)),
    ("wing_*_bend", "turn", 0.03): ((0, 12, 12), (0, -10, -18), (0, 6, -6), (0, 5, -5)),
    ("wing_*_mid", "turn", 0.06): ((0, 10, 14), (0, -8, -22), (0, 4, -6), (0, 3, -5)),
    ("wing_*_end", "turn", 0.09): ((0, 6, 12), (0, -6, -20), (0, 6, 0), (0, 5, 0)),
    ("shoulder_*", "turn", 0.02): ((0, -10, -10), (0, 12, 12), (0, 18, 18), (0, 16, 16)),
    ("leg_*", "turn", 0.02): ((-16, 0, 0), (18, 0, 0), (12, 0, 0), (10, 0, 0)),
    ("tail", "turn", 0.03): ((12, 0, 0), (-12, 0, 0), (-4, 0, 0), (-4, 0, 0)),
    ("tail3", "turn", 0.07): ((14, 0, 0), (-16, 0, 0), (2, 0, 0), (0, 0, 0)),
    ("tail5", "turn", 0.11): ((16, 0, 0), (-18, 0, 0), (4, 0, 0), (0, 0, 0)),
})

# It stands up in the air, opens the wings against the wind and reaches for the ground with its feet.
clip("landing", "air_fly", 1.0, (0.16, 0.34, 0.56, 0.78), {
    ("body", "turn", 0): ((-30, 0, 0), (-52, 0, 0), (-50, 0, 0), (-18, 0, 0)),
    ("body", "move", 0): ((0, 1, 1), (0, 2, 2), (0, -2, 1), (0, -2, 0)),
    ("torso2", "turn", 0.02): ((-6, 0, 0), (-10, 0, 0), (4, 0, 0), (4, 0, 0)),
    ("neck", "turn", 0.03): ((8, 0, 0), (14, 0, 0), (6, 0, 0), (0, 0, 0)),
    ("neck3", "turn", 0.05): ((6, 0, 0), (12, 0, 0), (6, 0, 0), (0, 0, 0)),
    ("wing_*_base", "turn", 0): ((0, 0, 24), (0, -10, 34), (0, -8, -30), (0, 0, 10)),
    ("wing_*_bend", "turn", 0.03): ((0, -8, 8), (0, -16, 12), (0, -10, -14), (0, 0, 4)),
    ("wing_*_mid", "turn", 0.06): ((0, -6, 8), (0, -12, 12), (0, -8, -18), (0, 0, 4)),
    ("leg_*", "turn", 0): ((-18, 0, 0), (-42, 0, 0), (-28, 0, 0), (-8, 0, 0)),
    ("foot_*", "turn", 0.03): ((-8, 0, 0), (-24, 0, 0), (-10, 0, 0), (0, 0, 0)),
    ("tail", "turn", 0.03): ((8, 0, 0), (18, 0, 0), (12, 0, 0), (2, 0, 0)),
    ("tail3", "turn", 0.07): ((8, 0, 0), (20, 0, 0), (-6, 0, 0), (0, 0, 0)),
})
