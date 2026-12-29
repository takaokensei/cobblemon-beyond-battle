"""Muk's Sludge Bomb: sink and spread, swell as sludge rises, heavy heave & hurl, then jelly wobble.

    ~/bpy/bin/python tools/blender/muk_sludgebomb.py [folder for preview pictures]

Timed directly from the measured `FieldLab official start move=sludgebomb impact=43 end=57` log:
- 0.00-0.45 s: sink low and spread wide (anticipation)
- 0.45-1.10 s: swell upward as sludge builds inside; right arm cocks way back overhead
- 1.20-1.35 s: heavy forward heave and hurl (matches sludgebomb_actor launch at ~1.25 s)
- 1.35-2.15 s: follow-through sway while the heavy blob arcs toward the target
- 2.15 s (tick 43): impact! Muk absorbs the rebound and wobbles like jelly past end=57 (2.85 s)
"""
import json
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).parent))
from pokemon import Pokemon

ROOT = Path(__file__).resolve().parents[2]
CLIP = ROOT / "src/main/resources/assets/companions/bedrock/animations/companions_muk.animation.json"

p = Pokemon(ROOT / "local/cobblemon.jar", "0089_muk", "ground_idle")
p.seconds = 3.5  # 70 ticks — holds jelly settle past end=57 (2.85 s)

# Measured timing constants (in seconds) anchored to `impact=43` (2.15 s) and `end=57` (2.85 s)
T_SINK = 0.40
T_SWELL = 1.00
T_COIL = 1.18
T_HURL = 1.34
T_FOLLOW = 1.66
T_IMPACT = 2.15
T_WOBBLE_1 = 2.38
T_WOBBLE_2 = 2.66
T_WOBBLE_3 = 2.94
T_WOBBLE_4 = 3.20


def key(bone, times_values, what="turn", late=0.0):
    if bone not in p.bones:
        return
    p.key(bone, 0.0, **{what: (0, 0, 0)})
    for t, (x, y, z) in times_values:
        tt = min(max(0.02, t + late), p.seconds - 0.04)
        p.key(bone, tt, **{what: (x, y, z)})
    p.key(bone, p.seconds, **{what: (0, 0, 0)})


# 1. Whole body mass: heavy sink, swollen lift, forward lunge heave, decaying jelly wobble.
key("body", [
    (T_SINK, (0, -1.0, 0.4)),
    (T_SWELL, (0, 0.8, 1.2)),
    (T_COIL, (0, 0.4, 1.8)),
    (T_HURL, (0, 0.2, -3.2)),
    (T_FOLLOW, (0, -0.4, -2.2)),
    (T_IMPACT, (0, 0.3, -1.2)),
    (T_WOBBLE_1, (0.6, -0.4, -0.5)),
    (T_WOBBLE_2, (-0.4, 0.2, 0.2)),
    (T_WOBBLE_3, (0.2, -0.1, -0.1)),
    (T_WOBBLE_4, (-0.1, 0.05, 0.0)),
], what="move")

key("body", [
    (T_SINK, (4, 0, 0)),
    (T_SWELL, (-6, -6, 0)),
    (T_COIL, (-8, -12, 2)),
    (T_HURL, (8, 14, -2)),
    (T_FOLLOW, (6, 9, -1)),
    (T_IMPACT, (2, -3, 2)),
    (T_WOBBLE_1, (-3, 4, -3)),
    (T_WOBBLE_2, (2, -2, 2)),
    (T_WOBBLE_3, (-1, 1, -1)),
    (T_WOBBLE_4, (0.5, -0.5, 0.5)),
])

# Upper torso carries the dramatic gelatinous lean, coil, heave, and jelly wobble while base stays planted.
key("body2", [
    (T_SINK, (14, 0, -4)),
    (T_SWELL, (-22, -14, 6)),
    (T_COIL, (-28, -20, 8)),
    (T_HURL, (30, 18, -8)),
    (T_FOLLOW, (22, 12, -5)),
    (T_IMPACT, (8, -6, 6)),
    (T_WOBBLE_1, (-13, 8, -8)),
    (T_WOBBLE_2, (8, -5, 5)),
    (T_WOBBLE_3, (-4, 3, -3)),
    (T_WOBBLE_4, (2, -1, 1)),
], late=0.04)

# Skirt / puddle base flaps spread outward when Muk sinks, pull inward as it swells, and slosh on impact!
for bname, out in (
    ("body_base_front", (0, 0, -1.6)),
    ("body_base_back", (0, 0, 1.8)),
    ("body_base_back2", (0, 0, 2.2)),
    ("body_base_left", (-2.0, 0, 0)),
    ("body_base_left2", (-2.4, 0, 0)),
    ("body_base_right", (2.0, 0, 0)),
    ("body_base_right2", (2.4, 0, 0)),
):
    key(bname, [
        (T_SINK, out),
        (T_SWELL, (-out[0] * 0.45, 0, -out[2] * 0.45)),
        (T_COIL, (-out[0] * 0.25, 0, -out[2] * 0.25)),
        (T_HURL, (out[0] * 0.85, 0, out[2] * 0.85)),
        (T_FOLLOW, (out[0] * 0.55, 0, out[2] * 0.55)),
        (T_IMPACT, (out[0] * 0.35, 0, out[2] * 0.35)),
        (T_WOBBLE_1, (-out[0] * 0.3, 0, -out[2] * 0.3)),
        (T_WOBBLE_2, (out[0] * 0.18, 0, out[2] * 0.18)),
        (T_WOBBLE_3, (-out[0] * 0.08, 0, -out[2] * 0.08)),
    ], what="move", late=0.03)

# 2. Head, jaw & oozing mouth: tilt back and gape wide during swell, snap forward on heave, drip-wobble after!
key("head", [
    (T_SINK, (8, 0, 0)),
    (T_SWELL, (-22, 6, 0)),
    (T_COIL, (-26, 10, -4)),
    (T_HURL, (18, -12, 4)),
    (T_FOLLOW, (12, -8, 2)),
    (T_IMPACT, (4, 3, -3)),
    (T_WOBBLE_1, (-7, -4, 4)),
    (T_WOBBLE_2, (4, 2, -2)),
    (T_WOBBLE_3, (-2, -1, 1)),
], late=0.06)

key("head2", [
    (T_SINK, (4, 0, 0)),
    (T_SWELL, (-10, 0, 0)),
    (T_HURL, (12, 0, 0)),
    (T_FOLLOW, (8, 0, 0)),
    (T_WOBBLE_1, (-6, 0, 0)),
    (T_WOBBLE_2, (3, 0, 0)),
], late=0.09)

for jname, mult in (("jaw", 1.0), ("jaw2", 0.65)):
    key(jname, [
        (T_SINK, (6 * mult, 0, 0)),
        (T_SWELL, (26 * mult, 0, 0)),
        (T_COIL, (30 * mult, 0, 0)),
        (T_HURL, (22 * mult, 0, 0)),
        (T_FOLLOW, (12 * mult, 0, 0)),
        (T_IMPACT, (6 * mult, 0, 0)),
        (T_WOBBLE_1, (-5 * mult, 0, 0)),
        (T_WOBBLE_2, (3 * mult, 0, 0)),
    ], late=0.07)

for mname, lag in (("mouth_sludge", 0.08), ("mouth_sludge2", 0.12), ("tongue", 0.10)):
    key(mname, [
        (T_SINK, (10, 0, 0)),
        (T_SWELL, (-14, 0, 0)),
        (T_COIL, (-20, 0, 0)),
        (T_HURL, (26, 0, 0)),
        (T_FOLLOW, (18, 0, 0)),
        (T_WOBBLE_1, (-14, 0, 0)),
        (T_WOBBLE_2, (9, 0, 0)),
        (T_WOBBLE_3, (-4, 0, 0)),
    ], late=lag)

# 3. Heavy throwing arm (RIGHT): dips low, cocks HUGE overhead & back, slams forward over the top to hurl!
# Remember Cobblemon ground_idle already holds arm_right forward (~35/40/25); keep magnitudes clean.
key("arm_right", [
    (T_SINK, (12, -10, -14)),
    (T_SWELL, (-88, -32, -26)),
    (T_COIL, (-104, -42, -32)),
    (T_HURL, (-14, 24, 14)),
    (T_FOLLOW, (16, 16, 8)),
    (T_IMPACT, (6, 4, 2)),
    (T_WOBBLE_1, (-10, -6, -4)),
    (T_WOBBLE_2, (6, 4, 2)),
    (T_WOBBLE_3, (-3, -2, -1)),
], late=0.02)

key("arm_right2", [
    (T_SINK, (10, 0, 0)),
    (T_SWELL, (-38, -10, 0)),
    (T_COIL, (-50, -14, 0)),
    (T_HURL, (-28, 10, 0)),
    (T_FOLLOW, (-12, 8, 0)),
    (T_WOBBLE_1, (-12, -4, 0)),
    (T_WOBBLE_2, (6, 2, 0)),
], late=0.05)

key("arm_right3", [
    (T_SINK, (8, 0, 0)),
    (T_SWELL, (-26, 0, 0)),
    (T_COIL, (-34, 0, 0)),
    (T_HURL, (-18, 0, 0)),
    (T_FOLLOW, (10, 0, 0)),
    (T_WOBBLE_1, (-10, 0, 0)),
    (T_WOBBLE_2, (5, 0, 0)),
], late=0.08)

key("hand_right", [
    (T_SINK, (0, 0, 0)),
    (T_SWELL, (-22, 0, -12)),
    (T_COIL, (-30, 0, -18)),
    (T_HURL, (34, 0, 12)),
    (T_FOLLOW, (22, 0, 8)),
    (T_WOBBLE_1, (-14, 0, -6)),
    (T_WOBBLE_2, (8, 0, 3)),
], late=0.10)

for f in ("finger_inner_right", "finger_middle_right", "finger_outer_right"):
    key(f, [
        (T_SWELL, (28, 0, 0)),
        (T_COIL, (34, 0, 0)),
        (T_HURL, (-32, 0, 0)),
        (T_FOLLOW, (-18, 0, 0)),
        (T_WOBBLE_1, (10, 0, 0)),
        (T_WOBBLE_2, (-5, 0, 0)),
    ], late=0.12)

for sbone, lag in (("slime_right", 0.09), ("slime_right2", 0.13)):
    key(sbone, [
        (T_SWELL, (-22, 0, 0)),
        (T_COIL, (-30, 0, 0)),
        (T_HURL, (38, 0, 0)),
        (T_FOLLOW, (26, 0, 0)),
        (T_WOBBLE_1, (-18, 0, 0)),
        (T_WOBBLE_2, (11, 0, 0)),
        (T_WOBBLE_3, (-5, 0, 0)),
    ], late=lag)

# 4. Left counterbalance arm: swings wide during coil, snaps back hard on release, trails lazily in wobble.
key("arm_left", [
    (T_SINK, (10, 8, 12)),
    (T_SWELL, (-38, 22, 24)),
    (T_COIL, (-50, 28, 30)),
    (T_HURL, (26, -24, -18)),
    (T_FOLLOW, (18, -14, -10)),
    (T_WOBBLE_1, (-12, 8, 6)),
    (T_WOBBLE_2, (7, -5, -4)),
    (T_WOBBLE_3, (-3, 2, 2)),
], late=0.04)

key("arm_left2", [
    (T_SINK, (6, 0, 0)),
    (T_SWELL, (-24, 0, 0)),
    (T_COIL, (-32, 0, 0)),
    (T_HURL, (18, 0, 0)),
    (T_FOLLOW, (10, 0, 0)),
    (T_WOBBLE_1, (-10, 0, 0)),
    (T_WOBBLE_2, (5, 0, 0)),
], late=0.07)

key("slime_left", [
    (T_SWELL, (-18, 0, 0)),
    (T_HURL, (30, 0, 0)),
    (T_FOLLOW, (20, 0, 0)),
    (T_WOBBLE_1, (-14, 0, 0)),
    (T_WOBBLE_2, (8, 0, 0)),
], late=0.11)

p.write(CLIP, "animation.companions_muk.sludgebomb", p.seconds)

# Add subtle squash-and-stretch `scale` directly to the exported clip for true jelly mass!
# Cobblemon multiplies active-animation scale onto the bone's base pose scale (1.0 = neutral).
data = json.loads(CLIP.read_text(encoding="utf8"))
bones_json = data["animations"]["animation.companions_muk.sludgebomb"]["bones"]
body_json = bones_json.setdefault("body", {})
body_json["scale"] = {
    "0": [1.0, 1.0, 1.0],
    "0.4": [1.22, 0.74, 1.22],     # sink & spread wide
    "1": [0.92, 1.24, 0.96],       # swell up tall as sludge rises
    "1.18": [0.90, 1.28, 0.98],    # peak pressure coil
    "1.34": [1.18, 0.84, 1.18],    # heavy heave squash
    "1.66": [0.96, 1.10, 0.96],    # follow-through stretch
    "2.15": [1.10, 0.90, 1.10],    # impact recoil bounce
    "2.38": [0.94, 1.08, 0.95],    # jelly wobble 1
    "2.66": [1.06, 0.94, 1.05],    # jelly wobble 2
    "2.94": [0.97, 1.03, 0.98],    # jelly wobble 3
    "3.2": [1.02, 0.98, 1.02],     # jelly wobble 4
    "3.5": [1.0, 1.0, 1.0],
}
CLIP.write_text(json.dumps(data, indent=2) + "\n", encoding="utf8")
print("Wrote", CLIP.relative_to(ROOT))

if len(sys.argv) > 1:
    out = Path(sys.argv[1])
    out.mkdir(parents=True, exist_ok=True)
    p.stage(eye=(-7.2, 2.2, 2.0), look=(0, 0.1, 1.2))
    for f in range(0, round(p.seconds * 20) + 1, 4):
        p.shoot(f, str(out / f"side_{f:03d}.png"))
    p.stage(eye=(-4.6, 5.2, 2.4), look=(0, 0.2, 1.2))
    for lbl, f in (("sink", 8), ("swell", 20), ("coil", 24), ("hurl", 27), ("follow", 33), ("wobble", 48)):
        p.shoot(f, str(out / f"hero_{lbl}.png"))
    print("Rendered Muk Blender previews in", out)
