"""One ram, solved on any rig. Run with bpy 5.3.1 to rebuild companions_ram.animation.json.

The whole body is the weapon: gather low with weight back on the hind legs, drive horizontally forward into a head,
shoulder or chest impact on HIT (tick 24 / 1.2 s), recoil off the blow and settle cleanly to rest.
Change HIT to re-bake other impact times; every curve before HIT scales with it.
"""
import json
import math
import re
import subprocess
import sys
import tempfile
from pathlib import Path

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))
sys.path.insert(0, str(HERE.parent))

from bite import (
    ART,
    FPS,
    PARTS,
    PROBLEMS,
    Vector,
    bpy,
    compact,
    curve,
    first,
    learners,
    links,
    load,
    passes,
    prepare,
    solve,
    spin,
)

# Impact tick (24 = 1.20 s at 20 FPS). Pre-hit keys scale with HIT so other timings can be re-baked cleanly.
HIT = 24
END = HIT + 22
TWITCH = 0.08  # Same, for a corner that jumps away and back in a single tick.
SNAP = 0.06  # Most that any corner may move per half tick while the body settles, in heights.
MOVES = set(
    "suckerpunch pursuit frustration horndrill tackle flamecharge flamewheel "
    "aerialace quickattack playrough return hornattack".split()
)
STAGE1 = ("mightyena", "feraligatr", "aerodactyl", "seviper", "sharpedo", "snorlax")


def _pre(u):
    return u * HIT


def _post(d):
    return HIT + d


# Whole-body translation (in body heights): deep gather back and low, explosive horizontal drive to HIT,
# crisp impact crunch, physical bounce-back recoil, damped settle to exact rest.
DRIVE = (
    (0, 0.0),
    (_pre(0.32), -0.14),
    (_pre(0.68), -0.28),
    (_pre(0.84), 0.18),
    (HIT, 0.54),
    (_post(2.5), 0.49),
    (_post(7.0), 0.03),
    (_post(13.0), -0.05),
    (END, 0.0),
)
LIFT = (
    (0, 0.0),
    (_pre(0.34), -0.09),
    (_pre(0.68), -0.16),
    (_pre(0.84), -0.04),
    (HIT, -0.06),
    (_post(2.5), -0.08),
    (_post(7.0), 0.04),
    (_post(13.0), -0.01),
    (END, 0.0),
)
# Flyers lift slightly off the ground during gather and swoop cleanly forward so ground-idle wings never scrape.
FLY_LIFT = (
    (0, 0.0),
    (_pre(0.34), 0.02),
    (_pre(0.68), 0.04),
    (_pre(0.84), 0.07),
    (HIT, 0.05),
    (_post(2.5), 0.03),
    (_post(7.5), 0.07),
    (_post(14.0), 0.01),
    (END, 0.0),
)

# Trunk pitch (+x pitches up, -x pitches forward/down). Kept horizontal at impact so the body drives
# straight forward into the target instead of bowing into the floor.
PITCH = (
    (0, 0.0),
    (_pre(0.34), 7.0),
    (_pre(0.68), 13.0),
    (_pre(0.84), -9.0),
    (HIT, -15.0),
    (_post(2.5), -13.0),
    (_post(7.5), 13.0),
    (_post(14.0), -2.5),
    (END, 0.0),
)
# Quadrupeds drop low onto haunches in gather, then drive straight forward into HIT with minimal skyward recoil.
QUAD_PITCH = (
    (0, 0.0),
    (_pre(0.34), -5.0),
    (_pre(0.68), -9.0),
    (_pre(0.84), -12.0),
    (HIT, -16.0),
    (_post(2.5), -13.0),
    (_post(7.5), 8.0),
    (_post(14.0), -2.0),
    (END, 0.0),
)
# Extra torso pitch: wind back in gather, drive chest/shoulder forward on HIT, absorb shock on recoil.
TORSO_PITCH = (
    (0, 0.0),
    (_pre(0.35), 4.5),
    (_pre(0.68), 9.0),
    (_pre(0.85), -6.5),
    (HIT, -12.0),
    (_post(2.5), -10.0),
    (_post(7.5), 10.0),
    (_post(14.0), -2.0),
    (END, 0.0),
)
# Shoulder/chest yaw for upright bipeds (+z pulls left shoulder back in gather, -z drives left shoulder forward on HIT).
SHOULDER = (
    (0, 0.0),
    (_pre(0.34), 15.0),
    (_pre(0.68), 31.0),
    (_pre(0.85), -18.0),
    (HIT, -40.0),
    (_post(2.5), -35.0),
    (_post(8.0), 14.0),
    (_post(14.0), -3.0),
    (END, 0.0),
)
# Body roll into the charging shoulder or torpedo surge.
ROLL = (
    (0, 0.0),
    (_pre(0.68), 8.0),
    (_pre(0.85), -7.0),
    (HIT, -15.0),
    (_post(2.5), -12.0),
    (_post(8.0), 8.0),
    (END, 0.0),
)

# Neck and head: quadrupeds/flyers lower into a horizontal battering-ram line; bipeds keep head up behind the shoulder.
NECK_CHARGE = (
    (0, 0.0),
    (_pre(0.35), 5.0),
    (_pre(0.68), 9.0),
    (_pre(0.85), -7.0),
    (HIT, -12.0),
    (_post(2.5), -9.0),
    (_post(7.5), 7.0),
    (_post(14.0), -2.0),
    (END, 0.0),
)
HEAD_CHARGE = (
    (0, 0.0),
    (_pre(0.35), -4.0),
    (_pre(0.68), -8.0),
    (_pre(0.85), 6.0),
    (HIT, 12.0),
    (_post(2.5), 11.0),
    (_post(7.5), 5.0),
    (_post(14.0), -1.5),
    (END, 0.0),
)
NECK_BIPED = (
    (0, 0.0),
    (_pre(0.35), -3.0),
    (_pre(0.68), -6.0),
    (_pre(0.85), 3.0),
    (HIT, 6.0),
    (_post(2.5), 5.0),
    (_post(7.5), -4.0),
    (_post(14.0), 1.0),
    (END, 0.0),
)
HEAD_BIPED = (
    (0, 0.0),
    (_pre(0.35), -4.0),
    (_pre(0.68), -8.0),
    (_pre(0.85), 10.0),
    (HIT, 17.0),
    (_post(2.5), 15.0),
    (_post(7.5), 5.0),
    (_post(14.0), -2.0),
    (END, 0.0),
)
TAIL = (
    (0, 0.0),
    (_pre(0.35), -11.0),
    (_pre(0.68), -20.0),
    (_pre(0.85), 14.0),
    (HIT, 24.0),
    (_post(3.0), 20.0),
    (_post(8.5), -14.0),
    (_post(15.0), 3.0),
    (END, 0.0),
)

# Limbs (arms/wings/fins): +1 loads/flares in gather, -1 sweeps sharp back during charge, +0.75 flares to brake on recoil.
LIMB = (
    (0, 0.0),
    (_pre(0.35), 0.55),
    (_pre(0.68), 1.0),
    (_pre(0.85), -0.68),
    (HIT, -1.0),
    (_post(2.5), -0.85),
    (_post(7.5), 0.75),
    (_post(14.0), -0.15),
    (END, 0.0),
)
# Serpentine S-coil factor: tight horizontal/vertical coil in gather, uncoil straight like a spear into HIT, recoil ripple.
COIL = (
    (0, 0.0),
    (_pre(0.35), 0.7),
    (_pre(0.68), 1.5),
    (_pre(0.86), -0.25),
    (HIT, -0.65),
    (_post(3.0), 0.55),
    (_post(9.0), -0.40),
    (_post(15.0), 0.12),
    (END, 0.0),
)
# Serpentine front-body pitch: subtle trunk tilt so coils never sink, while neck chain rears back like a cobra
# in gather, lunges horizontally flat like a spear on HIT, and snaps back on recoil.
SERPENT_BODY_PITCH = (
    (0, 0.0),
    (_pre(0.35), 3.0),
    (_pre(0.68), 6.0),
    (_pre(0.85), -4.0),
    (HIT, -7.0),
    (_post(2.5), -5.0),
    (_post(7.5), 6.0),
    (_post(14.0), -1.0),
    (END, 0.0),
)
SERPENT_NECK = (
    (0, 0.0),
    (_pre(0.35), 14.0),
    (_pre(0.68), 28.0),
    (_pre(0.85), -24.0),
    (HIT, -44.0),
    (_post(2.5), -36.0),
    (_post(7.5), 24.0),
    (_post(14.0), -5.0),
    (END, 0.0),
)
SERPENT_HEAD = (
    (0, 0.0),
    (_pre(0.35), -12.0),
    (_pre(0.68), -24.0),
    (_pre(0.85), 16.0),
    (HIT, 32.0),
    (_post(2.5), 26.0),
    (_post(7.5), -12.0),
    (_post(14.0), 3.0),
    (END, 0.0),
)
# Tail-end pitch for serpentine rear coils: curl up slightly in gather, stream flat behind on HIT.
SERPENT_TAIL = (
    (0, 0.0),
    (_pre(0.35), -6.0),
    (_pre(0.68), -12.0),
    (_pre(0.85), 16.0),
    (HIT, 28.0),
    (_post(3.0), 22.0),
    (_post(8.5), -14.0),
    (_post(15.0), 4.0),
    (END, 0.0),
)

# Footwork: hind/trailing feet stay anchored through gather and launch to drive off; leading feet step forward
# cleanly onto HIT to catch the charge, then reset during recoil.
LEAD = (
    (0, 0.0),
    (_pre(0.70), 0.0),
    (HIT, 0.42),
    (_post(4.5), 0.39),
    (_post(13.0), 0.0),
    (END, 0.0),
)
LEAD_UP = (
    (0, 0.0),
    (_pre(0.70), 0.0),
    (_pre(0.85), 0.14),
    (HIT, 0.0),
    (_post(4.5), 0.0),
    (_post(9.0), 0.07),
    (_post(13.0), 0.0),
    (END, 0.0),
)
TRAIL = (
    (0, 0.0),
    (_pre(0.76), 0.0),
    (_post(1.0), 0.25),
    (_post(7.0), 0.25),
    (_post(15.0), 0.0),
    (END, 0.0),
)
TRAIL_UP = (
    (0, 0.0),
    (_pre(0.76), 0.0),
    (_pre(0.90), 0.07),
    (_post(1.0), 0.0),
    (_post(7.0), 0.0),
    (_post(11.0), 0.05),
    (_post(15.0), 0.0),
    (END, 0.0),
)


def late(t, lag):
    """Delay the middle of a curve while keeping start and end anchored at rest."""
    return max(0.0, t - lag) * END / (END - lag)


def _visible(rig, bone):
    return not any(not any(rig.p.bones[n].scale) for n in rig.path(bone))


def prepare_ram(rig):
    """Derive generic body traits and visible limbs/chains from rig anatomy without naming any species."""
    prepare(rig)
    # Include numbered neck descendants even when an intermediate squish/helper bone sits between them.
    if rig.chains["neck"]:
        neck_root = rig.chains["neck"][0]
        extra = [
            n
            for n in rig.still
            if n not in rig.chains["neck"]
            and neck_root in rig.path(n)[1:]
            and re.fullmatch(r"neck_?\d+", n)
            and _visible(rig, n)
        ]
        rig.chains["neck"] = rig.chains["neck"] + extra

    used = {n for c in rig.chains.values() for n in c} | {n for _, c, _, _ in rig.plants for n in c}

    # Catch tail chains rooted at tail_1 when anatomy.Rig only looked for tail/tail1.
    if not rig.chains["tail"]:
        tail_root = next(
            (n for n in rig.still if re.fullmatch(r"tail_?1", n) and rig.body in rig.path(n) and _visible(rig, n)),
            None,
        )
        if tail_root:
            rig.roles["tail"] = tail_root
            rig.chains["tail"] = links(rig, "tail")
            used |= set(rig.chains["tail"])

    # Prefer visible wings, arms and side fins (flyers often keep wing_air_* at scale 0 in ground_idle).
    cand = first(rig, r"(wing|arm|fin)(_air|_ground|_upper|_open|_closed)?_(left|right)1?")
    rig.ram_limbs = [n for n in cand if n not in used and _visible(rig, n)]
    # Collect visible secondary wing/arm segments (e.g. wing_ground_left2, arm_left2) for snappy follow-through.
    rig.limb_subs = {}
    for top in rig.ram_limbs:
        sub = [
            n
            for n in rig.still
            if rig.parent(n) == top and _visible(rig, n) and re.fullmatch(re.escape(top) + r"_?2", n)
        ]
        if sub:
            rig.limb_subs[top] = sub[0]

    rig.has_wings = any("wing" in n for n in rig.ram_limbs)
    rig.is_quad = len(rig.stand) > 2
    rig.is_flyer = rig.family == "flying" or rig.has_wings
    rig.is_biped = len(rig.stand) == 2 and not rig.is_flyer
    rig.is_serpent = rig.family == "serpentine" and bool(rig.coils)
    rig.is_floater = rig.swims and not rig.is_serpent


def steps(rig, t, scale):
    plants = []
    # Keep foot steps proportionate to leg length so short-legged bipeds stay solidly planted.
    step_gain = 1.05 if rig.is_quad else (0.76 if rig.is_biped else 0.90)
    for tip, chain, _, level in rig.stand:
        ahead, up = (LEAD, LEAD_UP) if tip in rig.lead else (TRAIL, TRAIL_UP)
        place = Vector((0, curve(ahead, t) * step_gain, curve(up, t))) * rig.stride * scale
        plants.append((tip, chain, place, level))
    return plants


def ram(rig, t, scale=1.0, rise=0.0):
    if rig.is_quad:
        pitch = curve(QUAD_PITCH, t)
    elif rig.is_serpent:
        pitch = curve(SERPENT_BODY_PITCH, t)
    else:
        pitch = curve(PITCH, t)
    torso_pitch = curve(TORSO_PITCH, t)
    shoulder = curve(SHOULDER, t)
    roll = curve(ROLL, t)

    # Bipeds throw their shoulder and chest forward; quadrupeds, flyers and floaters drive straighter.
    yaw_body = shoulder * (0.45 if rig.is_biped else 0.0)
    roll_body = roll * (0.65 if rig.is_biped else (1.15 if rig.is_floater else 0.25))
    # Cap trunk pitch gain so short-trunk floaters torpedo horizontally instead of nosediving into the floor.
    if rig.is_serpent:
        pitch_gain = 0.85
    elif rig.is_floater:
        pitch_gain = 1.05
    else:
        pitch_gain = min(rig.trunk, 1.05)
    turns = {rig.body: spin((pitch * pitch_gain, roll_body, yaw_body), scale)}

    if "torso" in rig.roles:
        torso_yaw = shoulder * (0.62 if rig.is_biped else 0.0)
        torso_roll = roll * (0.40 if rig.is_biped else 0.10)
        torso_p = torso_pitch * (0.20 if rig.is_serpent else (0.75 if rig.is_biped else 0.45))
        turns[rig.roles["torso"]] = spin((torso_p, torso_roll, torso_yaw), scale)

    if rig.is_serpent:
        neck_keys, head_keys = SERPENT_NECK, SERPENT_HEAD
    elif rig.is_biped:
        neck_keys, head_keys = NECK_BIPED, HEAD_BIPED
    else:
        neck_keys, head_keys = NECK_CHARGE, HEAD_CHARGE

    # Counter-yaw head on a shoulder ram so eyes stay locked forward toward the target.
    head_counter = -shoulder * 0.65 if rig.is_biped else 0.0
    for role, keys, lag, each, yaw_val in (
        ("neck", neck_keys, 0.4, 0.45, head_counter * 0.35),
        ("head", head_keys, 0.7, 0.4, head_counter * 0.65),
        ("tail", TAIL, 1.4, 0.9, -yaw_body * 0.7),
    ):
        chain = rig.chains[role]
        for i, n in enumerate(chain):
            at = late(t, lag + i * each)
            p_val = curve(keys, at) * (0.30 if (rig.is_floater and role == "head") else 1.0)
            turns[n] = spin(
                (p_val, 0.0, yaw_val * (1.0 if role != "tail" else 1.15)),
                scale / len(chain) ** 0.7,
            )

    # Serpentine bodies coil tightly in gather, uncoil straight forward into HIT, and stream rear coils behind.
    n_coils = len(rig.coils)
    for i, n in enumerate(rig.coils):
        at = late(t, i * 0.35)
        amp = 32.0 * (1.0 - 0.2 * (i / max(1, n_coils)))
        tail_weight = max(0.0, (i - n_coils * 0.55) / max(1.0, n_coils * 0.45))
        seg_pitch = curve(SERPENT_TAIL, at) * 0.45 * tail_weight
        turns[n] = spin((seg_pitch, 0.0, (-1) ** i * amp * curve(COIL, at)), scale)

    # Wings lift/spread without dipping tips into the floor, then sweep sharply back into a dart on charge.
    # Arms brace the leading shoulder and fling the trailing arm back; side fins flare to gather/brake and sweep sleek.
    limb_v = curve(LIMB, t)
    limb_sub_v = curve(LIMB, late(t, 1.2))
    for n in rig.ram_limbs:
        side = -1 if "left" in n else 1
        if "wing" in n:
            # Negative side*roll lifts wings UP; keep gather roll lifted too so ground-idle wingtips stay above floor.
            # The clearance fades in and out with the sweep. A constant would snap off at rest.
            clear = 14.0 * min(1.0, 4.0 * abs(limb_v))
            wing_roll = side * (-clear - 20.0 * abs(limb_v)) if limb_v < 0 else side * (-10.0 * limb_v)
            turns[n] = spin((-12.0 * limb_v, wing_roll, side * 36.0 * limb_v), scale)
            if n in rig.limb_subs:
                sub_roll = side * (-14.0 * abs(limb_sub_v))
                turns[rig.limb_subs[n]] = spin((0.0, sub_roll, side * 24.0 * limb_sub_v), scale)
        elif "fin" in n:
            turns[n] = spin((0.0, side * 22.0 * limb_v, side * 46.0 * limb_v), scale)
        else:
            # Leading left arm tucks tight against ribs/shoulder; trailing right arm sweeps further back on charge.
            is_left = "left" in n
            arm_pitch = (24.0 if is_left else 38.0) * limb_v
            arm_yaw = (side * 28.0 if is_left else side * 18.0) * limb_v
            turns[n] = spin((arm_pitch, side * 20.0 * limb_v, arm_yaw), scale)
            if n in rig.limb_subs:
                turns[rig.limb_subs[n]] = spin((-22.0 * abs(limb_sub_v), 0.0, side * 14.0 * limb_sub_v), scale)

    # Translation: bold horizontal lunge. Swimmers/serpents travel far; flyers swoop cleanly; ground rigs match stride.
    if rig.is_floater:
        far, lift_vec, travel = 1.72, curve(LIFT, t) * 0.55, rig.size
    elif rig.is_serpent:
        far, lift_vec, travel = 1.65, curve(LIFT, t) * 0.35, rig.size
    elif rig.is_flyer:
        far, lift_vec, travel = 1.15, curve(FLY_LIFT, t), min(rig.size, max(rig.stride * 1.05, 0.72 * rig.size))
    elif rig.is_quad:
        far, lift_vec, travel = 1.04, curve(LIFT, t) * 0.92, min(rig.size, max(rig.stride * 1.12, 0.65 * rig.size))
    else:
        far, lift_vec, travel = 0.96, curve(LIFT, t) * 0.85, min(rig.size, max(rig.stride * 1.12, 0.45 * rig.size))

    moves = {
        rig.body: Vector((0.0, curve(DRIVE, t) * far * travel, lift_vec * rig.size)) * scale
        + Vector((0.0, 0.0, rise))
    }

    rig.plants = steps(rig, t, scale)
    rig.reach(turns, moves, 1.0)
    return turns, moves


def faults(rig, state):
    """How far each foot is from its planned step, floor penetration, and part overlap, in body heights."""
    miss = max(((state[tip][1] - rig.base[tip][1] - place).length for tip, _, place, _ in rig.plants), default=0.0)
    _, sink, overlap = rig.errors(state)
    return miss / rig.height, sink, overlap


def fitted(rig, t, _gain, previous, _response):
    """Keep feet on their steps and body above the floor, reducing scale only where geometry demands it."""
    best = None
    for scale in (1.0, 0.88, 0.76, 0.62, 0.48, 0.36):
        rise = 0.0
        for _ in range(4):
            turns, moves = ram(rig, t, scale, rise)
            miss, sink, overlap = faults(rig, rig.solve(turns, moves))
            loss = (
                rig.pride * (1.0 - scale) ** 2
                + 0.06 * (scale - previous) ** 2
                + 4.0 * max(0.0, miss - 0.03) ** 2
                + 4.0 * sink ** 2
                + 24.0 * max(0.0, sink - 0.035) ** 2
                + 6.0 * overlap ** 2
            )
            if best is None or loss < best[0]:
                best = loss, turns, moves, scale
            if sink < 0.01:
                break
            rise += sink * rig.height
    return best[1:]


def _num(x, digits):
    v = round(x, digits)
    if abs(v) < 1e-6:
        return 0
    return int(v) if v == int(v) else v


def _thin_ram(channel, slack, digits):
    """Drop keys that linear interpolation already hits within `slack`, keeping endpoints exact."""
    keys = [(float(t), v) for t, v in channel.items()]
    keep = {0, len(keys) - 1}

    def split(a, b):
        (t0, u), (t1, v) = keys[a], keys[b]
        off, i = max(
            (
                (max(abs(w - x - (y - x) * (t - t0) / (t1 - t0)) for w, x, y in zip(at, u, v)), i)
                for i, (t, at) in enumerate(keys[a + 1 : b], a + 1)
            ),
            default=(0.0, 0),
        )
        if off > slack:
            keep.add(i)
            split(a, i)
            split(i, b)

    split(0, len(keys) - 1)
    return {str(_num(keys[i][0], 3)): [_num(x, digits) for x in keys[i][1]] for i in sorted(keep)}


def _wrap180(a):
    return (a + 180.0) % 360.0 - 180.0


def _unwrap_rotation(channel, base_angles, power):
    """Write every pose with the angles that make the whole track shortest, from rest and back to rest.

    The same pose has two sets of XYZ angles and any number of full turns. Choosing tick by tick can end half a turn
    away from [0, 0, 0] and snap back on the last tick, so this looks at all the ticks together.
    A higher power prefers many small steps over one large one."""
    items = [(t, list(v)) for t, v in channel.items()]
    if len(items) <= 2:
        return channel
    bx, by, bz = base_angles

    def options(d):
        dx, dy, dz = d
        # (x, y, z) and (x+180, 180-y, z+180) give the same rotation matrix.
        twins = (dx, dy, dz), (dx + 180.0, 180.0 - 2.0 * by - dy, dz + 180.0)
        near = [[_wrap180(a) for a in twin] for twin in twins]
        return [
            (x + i, y + j, z + k)
            for x, y, z in near
            for i in (-360.0, 0.0, 360.0)
            for j in (-360.0, 0.0, 360.0)
            for k in (-360.0, 0.0, 360.0)
            if max(abs(x + i), abs(y + j), abs(z + k)) <= 270.0
        ]

    rest = (0.0, 0.0, 0.0)
    layers = [[rest], *(options(v) for _, v in items[1:-1]), [rest]]
    cost, back = [0.0], []
    for before, now in zip(layers, layers[1:]):
        fresh, origin = [], []
        for b in now:
            step, k = min((c + sum(abs(x - y) ** power for x, y in zip(a, b)), k) for k, (a, c) in enumerate(zip(before, cost)))
            fresh.append(step)
            origin.append(k)
        cost = fresh
        back.append(origin)
    path, k = [], 0
    for layer, origin in zip(reversed(layers[1:]), reversed(back)):
        path.append(list(layer[k]))
        k = origin[k]
    return {t: v for (t, _), v in zip(items, [list(rest), *reversed(path)])}


def calm_legs(rig, clip):
    """The leg solver can find another knee for a single tick. Pass through that tick between its neighbors."""
    bones = dict(clip["bones"])
    for tip, chain, _, _ in rig.stand:
        limb = [n for n in (*chain, tip) if bones.get(n, {}).get("rotation")]
        turns = {
            n: [
                rig.p._euler([a + b for a, b in zip(rig.still[n][2], v)]).to_quaternion()
                for v in bones[n]["rotation"].values()
            ]
            for n in limb
        }
        ticks = min(map(len, turns.values()), default=0)
        odd = set()
        for _ in range(3):
            for t in range(1, ticks - 1):
                middles = {n: q[t - 1].slerp(q[t + 1], 0.5) for n, q in turns.items()}
                if any(
                    _apart(q[t], middles[n]) > max(18.0, _apart(q[t - 1], q[t + 1])) for n, q in turns.items()
                ):
                    odd.add(t)
                    for n, q in turns.items():
                        q[t] = middles[n]
        for n in limb if odd else ():
            angles = {}
            for t, ((stamp, old), q) in enumerate(zip(bones[n]["rotation"].items(), turns[n])):
                base = rig.still[n][2]
                angles[stamp] = [math.degrees(a) - b for a, b in zip(q.to_euler("XYZ"), base)] if t in odd else old
            bones[n] = dict(bones[n], rotation=angles)
    return dict(clip, bones=bones)


def _apart(a, b):
    """Degrees between two rotations."""
    return math.degrees(2 * math.acos(min(1.0, abs(a.dot(b)))))


def compact_ram(clip, rig=None, rot_slack=1.5, pos_slack=0.10, power=2):
    """Compact Bedrock tracks so 700+ ram species fit well under the 4 MB asset budget."""
    bones = {}
    for name, tracks in clip["bones"].items():
        small = {}
        for kind, channel in tracks.items():
            if kind == "rotation" and rig is not None and name in rig.still:
                channel = _unwrap_rotation(channel, rig.still[name][2], power)
            peak = max(abs(x) for v in channel.values() for x in v)
            if kind == "rotation" and peak > 0.35:
                small[kind] = _thin_ram(channel, rot_slack, 1)
            elif kind != "rotation" and peak > 0.04:
                small[kind] = _thin_ram(channel, pos_slack, 1)
        if small:
            bones[name] = small
    return dict(clip, bones=bones)


def bake(rig):
    solve.TICKS = END
    solve.action = lambda r, t, *_args, **_named: ram(r, t)
    solve.corrected = fitted
    clip, least = solve.bake(rig, 0, True)
    return clip, least


def check(rig, clip):
    """Read the exported clip back, including half-ticks between keys."""
    worst = [0.0, 0.0, 0.0]
    jump, before = 0.0, None
    snap, outline = 0.0, None
    for i in range(2 * END + 1):
        rig.plants = steps(rig, i / 2, 1.0)
        state = rig.playback(clip["bones"], i / 2 / FPS)
        worst = [max(a, b) for a, b in zip(worst, faults(rig, state))]
        head = state[rig.roles.get("head", rig.body)][1].copy()
        if before is not None:
            jump = max(jump, (head - before).length / rig.height)
        before = head
        # Every corner has to settle. The head alone can hide a wing or a toe that snaps into place.
        if i / 2 >= END - 4:
            points = [v for _, v, _ in rig.points(state)]
            if outline:
                snap = max(snap, max((a - b).length for a, b in zip(points, outline)) / rig.height)
            outline = points
    return dict(
        zip(("miss", "sink", "overlap"), (round(x, 3) for x in worst)), jump=round(jump, 3), snap=round(snap, 3)
    )


def twitch(rig, clip):
    """How far a corner leaves its path for a single tick and comes back, in heights."""
    frames = [[v for _, v, _ in rig.points(rig.playback(clip["bones"], t / FPS))] for t in range(END + 1)]
    return max(
        min((b - a).length, (b - c).length) - (c - a).length
        for before, now, after in zip(frames, frames[1:], frames[2:])
        for a, b, c in zip(before, now, after)
    ) / rig.height


def settled(found):
    return passes(found) and found["snap"] <= SNAP


def build(row):
    """Bake the common model clip and evaluate any alternate forms."""
    name, folder, models, family, _ = row
    best = rig = None
    for pride in (0.3, 0.08, 0.02, 0.002):
        try:
            if rig is None or models[1:]:
                rig = load(folder, models[0], family)
                prepare_ram(rig)
            rig.pride = pride
            raw, least = bake(rig)
            # Keep more keys only on the bodies that need them.
            tried = None
            smooth = calm_legs(rig, raw)
            for source, *options in (
                (smooth, 1.6, 0.11),
                (smooth, 0.4, 0.04),
                (raw, 1.6, 0.11),
                (raw, 1.6, 0.11, 4),
                (raw, 0.4, 0.04),
                (raw, 0.4, 0.04, 1),
            ):
                clip = compact_ram(source, rig, *options)
                result = check(rig, clip)
                result["twitch"] = round(twitch(rig, clip), 3)
                fits = not settled(result), max(0.0, result["twitch"] - TWITCH)
                if tried is None or fits < tried[0]:
                    tried = fits, clip, result
                if not any(fits):
                    break
            _, clip, result = tried
            found = dict(
                result,
                least=round(least, 2),
                pride=pride,
                family=family,
                head="head" in rig.roles,
                feet=len(rig.stand),
                bones=len(clip["bones"]),
                others={},
            )
        except PROBLEMS as e:
            return name, None, {"error": f"{type(e).__name__}: {e}"}
        for model in models[1:]:
            try:
                form = load(folder, model, family)
                prepare_ram(form)
                found["others"][model] = dict(check(form, clip), known=sum(n in form.still for n in clip["bones"]))
            except PROBLEMS as e:
                found["others"][model] = {"error": f"{type(e).__name__}: {e}"}
        rank = (
            not settled(found),
            round(
                sum(
                    max(0.0, o["sink"] - 1 / 16) + max(0.0, o["miss"] - 0.15)
                    for o in found["others"].values()
                    if "error" not in o
                ),
                3,
            ),
            max(0.0, found["twitch"] - TWITCH),
        )
        if best is None or rank < best[0]:
            best = rank, clip, found
        if not any(rank):
            break
    return name, best[1], best[2]


def write_clips(clips, report):
    lines = ",\n".join(json.dumps(k) + ":" + json.dumps(v, separators=(",", ":")) for k, v in clips.items())
    text = '{"format_version":"1.8.0","animations":{\n' + lines + "\n}}\n"
    (ART / "companions_ram.animation.json").write_text(text)
    Path("build").mkdir(exist_ok=True)
    Path("build/ram-report.json").write_text(json.dumps(report, indent=1))
    return len(text)


def main():
    if bpy.app.version != (5, 3, 1):
        sys.exit("Expected bpy 5.3.1")
    args = sys.argv[1:]
    if args[:1] == ["--part"]:
        rows = list(learners(MOVES, "physical"))
        spec, out = args[1], Path(args[2])
        part, total = (int(x) for x in spec.split("/")) if "/" in spec else (int(spec), PARTS)
        out.parent.mkdir(parents=True, exist_ok=True)
        out.write_text(json.dumps([build(row) for row in rows[part::total]]))
        return

    if args[:1] == ["--merge"]:
        rows = list(learners(MOVES, "physical"))
        done = [x for path in args[1:] for x in json.loads(Path(path).read_text())]
        order = [row[0] for row in rows]
        done.sort(key=lambda x: order.index(x[0]))
        should_write = True
    elif args[:1] == ["--stage1"]:
        by_name = {row[0]: row for row in learners(None, None)}
        rows = [by_name[name] for name in STAGE1]
        done = [build(row) for row in rows]
        should_write = True
    elif args:
        should_write = "--write" in args
        only = [a for a in args if a != "--write"]
        by_name = {row[0]: row for row in learners(None, None)}
        rows = [by_name[name] for name in only]
        done = [build(row) for row in rows]
    else:
        rows = list(learners(MOVES, "physical"))
        with tempfile.TemporaryDirectory() as folder:
            outs = [Path(folder) / f"{i}.json" for i in range(PARTS)]
            jobs = [subprocess.Popen([sys.executable, __file__, "--part", str(i), out]) for i, out in enumerate(outs)]
            if any(job.wait() for job in jobs):
                sys.exit("One part failed")
            done = [x for out in outs for x in json.loads(out.read_text())]
        order = [row[0] for row in rows]
        done.sort(key=lambda x: order.index(x[0]))
        should_write = True

    clips, report = {}, {}
    for name, clip, found in done:
        good = clip is not None and settled(found)
        print("" if good else "LEFT OUT", name, found, flush=True)
        report[name] = found
        if good:
            clips["animation.companions_ram." + name] = clip

    if not should_write:
        return
    size = write_clips(clips, report)
    print(len(clips), "of", len(rows), "species,", size // 1024, "KB")


if __name__ == "__main__":
    main()
