"""Mewtwo's Psychic: a coiled levitation gather, twin-palm telekinetic snap, and 9-segment tail whip.

    ~/bpy/bin/python tools/blender/mewtwo_psychic.py [folder for preview pictures]

Additive on top of Cobblemon's `ground_idle` pose (Mewtwo has no `special` clip in Cobblemon 1.8.4).
Drives torso, neck, head, ears, arms, forearms, wrists, all 3 articulated fingers on both hands,
legs/feet, and a delayed S-wave across all 9 tail segments.
"""
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).parent))
from pokemon import Pokemon

ROOT = Path(__file__).resolve().parents[2]
CLIP = ROOT / "src/main/resources/assets/companions/bedrock/animations/companions_mewtwo.animation.json"

p = Pokemon(ROOT / "local/cobblemon.jar", "0150_mewtwo", "ground_idle")
p.seconds = 5.2


def key(bone, times_values, what="turn", late=0.0, mirror=1):
    """Write smooth keys anchored cleanly to zero at start and end."""
    if bone not in p.bones:
        return
    p.key(bone, 0.0, **{what: (0, 0, 0)})
    for t, (x, y, z) in times_values:
        tt = min(max(0.02, t + late), p.seconds - 0.04)
        p.key(bone, tt, **{what: (x, y * mirror, z * mirror)})
        if t == T_RISE:
            # The float drifts a little further instead of standing still.
            p.key(bone, T_SNAP - 0.22 + late, **{what: (x * 1.18, y * mirror * 1.12, z * mirror * 1.12)})
    p.key(bone, p.seconds, **{what: (0, 0, 0)})


# Keyframe beats: gather -> float peak -> telekinetic SNAP -> strain hold (a, b, c) -> settle.
# The times follow Mindbreak.kt: the world is broken at 2.0 s, and the rings meet on the target at 3.6 s.
# It hangs in the air in between, and the palms close on the hit and stay out until the last ring is gone.
T_COIL = 0.60
T_RISE = 2.00
T_SNAP = 3.45
T_HOLD_A = 3.75
T_HOLD_B = 4.10
T_HOLD_C = 4.50
T_EASE = 4.85

# 1. Body: crouch-gather, levitate upward, surge forward at release, tremble gently, settle down.
key("body", [
    (T_COIL, (0, -2.6, 1.4)),
    (T_RISE, (0, 3.2, 2.2)),
    (T_SNAP, (0, 2.2, -3.6)),
    (T_HOLD_A, (0, 2.8, -2.8)),
    (T_HOLD_B, (0, 2.1, -3.1)),
    (T_HOLD_C, (0, 2.4, -2.4)),
    (T_EASE, (0, 0.6, -0.6)),
], what="move")

key("body", [
    (T_COIL, (8, 0, 0)),
    (T_RISE, (-12, 0, 0)),
    (T_SNAP, (8, 0, 0)),
    (T_HOLD_A, (5, 0, -2)),
    (T_HOLD_B, (7, 0, 2)),
    (T_HOLD_C, (5, 0, 0)),
    (T_EASE, (1, 0, 0)),
])

# 2. Spine & torso chain: coil inward, arch proudly at levitation peak, drive forward on release.
for idx, (bname, amp) in enumerate((("torso", 1.0), ("torso2", 0.75), ("torso3", 0.65))):
    late = idx * 0.02
    key(bname, [
        (T_COIL, (8 * amp, 0, 0)),
        (T_RISE, (-14 * amp, 0, 0)),
        (T_SNAP, (10 * amp, 0, 0)),
        (T_HOLD_A, (7 * amp, 0, 1.5)),
        (T_HOLD_B, (6 * amp, 0, -1.5)),
        (T_HOLD_C, (5 * amp, 0, 0)),
        (T_EASE, (2 * amp, 0, 0)),
    ], late=late)

# 3. Neck, head & ears: keep gaze locked sharply on the target while ears flare back on release.
key("neck", [
    (T_COIL, (-8, 0, 0)),
    (T_RISE, (14, 0, 0)),
    (T_SNAP, (-10, 0, 0)),
    (T_HOLD_A, (-7, 0, 0)),
    (T_HOLD_B, (-8, 0, 0)),
    (T_HOLD_C, (-6, 0, 0)),
    (T_EASE, (-2, 0, 0)),
], late=0.04)

key("head", [
    (T_COIL, (-6, 0, 2)),
    (T_RISE, (10, 0, -2)),
    (T_SNAP, (-10, 0, 0)),
    (T_HOLD_A, (-7, 0, 2)),
    (T_HOLD_B, (-9, 0, -2)),
    (T_HOLD_C, (-6, 0, 0)),
    (T_EASE, (-2, 0, 0)),
], late=0.05)

for side, s in (("right", 1), ("left", -1)):
    key(f"ear_{side}", [
        (T_COIL, (-10, 0, 0)),
        (T_RISE, (16, 0, -6)),
        (T_SNAP, (-26, 0, 10)),
        (T_HOLD_A, (-18, 0, 6)),
        (T_HOLD_B, (-22, 0, 8)),
        (T_HOLD_C, (-16, 0, 5)),
        (T_EASE, (-4, 0, 2)),
    ], late=0.06, mirror=s)

# 4. Arms, forearms, wrists & all 3 articulated fingers on BOTH hands!
# Gather tight near chest -> raise high -> SNAP straight forward at shoulder height with wide splayed palms!
for side, s in (("right", 1), ("left", -1)):
    key(f"arm_{side}", [
        (T_COIL, (-16, -24, 34)),
        (T_RISE, (-52, 18, 28)),
        (T_SNAP, (-10, -76, 46)),
        (T_HOLD_A, (-8, -72, 44)),
        (T_HOLD_B, (-12, -74, 45)),
        (T_HOLD_C, (-8, -64, 40)),
        (T_EASE, (-3, -20, 12)),
    ], late=0.01, mirror=s)

    key(f"arm_{side}2", [
        (T_COIL, (0, -76, 0)),
        (T_RISE, (0, -60, 0)),
        (T_SNAP, (0, -8, 0)),
        (T_HOLD_A, (0, -12, 0)),
        (T_HOLD_B, (0, -6, 0)),
        (T_HOLD_C, (0, -14, 0)),
        (T_EASE, (0, -4, 0)),
    ], late=0.03, mirror=s)

    key(f"hand_{side}", [
        (T_COIL, (18, 0, 18)),
        (T_RISE, (28, 0, 10)),
        (T_SNAP, (0, 0, 42)),
        (T_HOLD_A, (0, 0, 36)),
        (T_HOLD_B, (0, 0, 40)),
        (T_HOLD_C, (0, 0, 30)),
        (T_EASE, (0, 0, 8)),
    ], late=0.045, mirror=s)

    # Fingers curl tightly around the psychic pressure, then splay wide on release!
    for fprefix, spread in (("finger_thumb", -22), ("finger_front", 18), ("finger_back", -18)):
        for seg, mult in (("", 1.0), ("2", 0.9), ("3", 0.7)):
            key(f"{fprefix}_{side}{seg}", [
                (T_COIL, (0, 0, 32 * mult)),
                (T_RISE, (0, 0, 40 * mult)),
                (T_SNAP, (0, spread * 0.6, -28 * mult)),
                (T_HOLD_A, (0, spread * 0.5, -22 * mult)),
                (T_HOLD_B, (0, spread * 0.65, -26 * mult)),
                (T_HOLD_C, (0, spread * 0.4, -18 * mult)),
                (T_EASE, (0, 0, -4 * mult)),
            ], late=0.055 + (0.01 if seg == "2" else 0.02 if seg == "3" else 0.0), mirror=s)

# 5. Legs & feet: deep bend to coil, dangle gracefully upward while floating, brace on landing!
for side, s in (("right", 1), ("left", -1)):
    key(f"leg_{side}", [
        (T_COIL, (-26, 0, 0)),
        (T_RISE, (28, 0, -6)),
        (T_SNAP, (20, 0, -10)),
        (T_HOLD_A, (24, 0, -8)),
        (T_HOLD_B, (18, 0, -10)),
        (T_HOLD_C, (20, 0, -6)),
        (T_EASE, (-4, 0, 0)),
    ], late=0.0, mirror=s)

    key(f"leg_{side}2", [
        (T_COIL, (42, 0, 0)),
        (T_RISE, (-20, 0, 0)),
        (T_SNAP, (-10, 0, 0)),
        (T_HOLD_A, (-14, 0, 0)),
        (T_HOLD_B, (-8, 0, 0)),
        (T_HOLD_C, (-12, 0, 0)),
        (T_EASE, (6, 0, 0)),
    ], late=0.015, mirror=s)

    key(f"foot_{side}", [
        (T_COIL, (-16, 0, 0)),
        (T_RISE, (36, 0, 0)),
        (T_SNAP, (32, 0, 0)),
        (T_HOLD_A, (30, 0, 0)),
        (T_HOLD_B, (34, 0, 0)),
        (T_HOLD_C, (26, 0, 0)),
        (T_EASE, (4, 0, 0)),
    ], late=0.03, mirror=s)

# 6. Flowing 9-segment tail whip: delayed traveling wave!
for i in range(9):
    bname = "tail" if i == 0 else f"tail{i + 1}"
    late = 0.02 + 0.022 * i
    sign = 1 if i % 2 == 0 else -1
    amp = 6.0 + i * 1.4
    key(bname, [
        (T_COIL, (amp * 0.8, amp * 0.7 * sign, 0)),
        (T_RISE, (-amp * 0.9, -amp * 0.5 * sign, 0)),
        (T_SNAP, (-amp * 1.3, amp * 0.9 * sign, 0)),
        (T_HOLD_A, (-amp * 0.7, -amp * 0.8 * sign, 0)),
        (T_HOLD_B, (-amp * 1.1, amp * 0.85 * sign, 0)),
        (T_HOLD_C, (-amp * 0.6, -amp * 0.5 * sign, 0)),
        (T_EASE, (amp * 0.25, amp * 0.2 * sign, 0)),
    ], late=late)

p.write(CLIP, "animation.companions_mewtwo.psychic", p.seconds)
print("Wrote", CLIP.relative_to(ROOT))

if len(sys.argv) > 1:
    out = Path(sys.argv[1])
    out.mkdir(parents=True, exist_ok=True)
    # 1. Side animation sequence (every 2 frames across the full clip)
    p.stage(eye=(-7.8, 2.2, 2.2), look=(0, 0.2, 1.8))
    for f in range(0, round(p.seconds * 20) + 1, 2):
        p.shoot(f, str(out / f"side_{f:03d}.png"))
    # 2. Hero 3/4 front key poses (gather, rise, snap, hold)
    p.stage(eye=(-4.6, 5.6, 2.7), look=(0, 0.3, 1.8))
    for label, f in (("gather", 11), ("rise", 26), ("snap", 32), ("hold", 46)):
        p.shoot(f, str(out / f"hero_{label}.png"))
    print("Rendered side sequence and 3/4 hero frames in", out)
