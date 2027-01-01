"""Bake one lateral throw over an idle pose. Pass names for a preview or run without arguments for all learners."""
import json
import math
import re
import sys

from bite import (ART, FPS, PROBLEMS, Vector, bpy, compact, curve, first, learners,
                  load, passes, prepare, solve, spin, thin)

RELEASE = 24
END = RELEASE + 20

# Time relative to release. Hips reverse before the shoulders, the tip goes through last.
SWING = ((-24, 0), (-19, .10), (-8, -.78), (-5, -.83), (0, 1), (3, .86),
         (10, -.13), (15, .04), (20, 0))
LOAD = ((-24, 0), (-17, .25), (-6, 1), (-2, -.32), (2, .28), (9, -.1), (20, 0))
LASH = ((-24, 0), (-17, .18), (-6, -.68), (-2, -.9), (2, 1), (4, .92),
        (10, -.22), (15, .08), (20, 0))


def beat(keys, tick, lag=0):
    # Stretch preparation with RELEASE, taper the lag to zero at both ends.
    t = tick - RELEASE
    start = SWING[0][0]
    if t < 0:
        t *= -start / RELEASE
    return curve(keys, t - lag * min(1, (t - start) / 6, (20 - t) / 6))


def setup(rig):
    prepare(rig)
    tail = rig.chains["tail"]
    if not tail:
        tail = [n for n in rig.still if re.fullmatch(r"tail_\d+", n)]
    if rig.coils:
        tail = rig.coils
    rig.whip = sorted(tail, key=lambda n: len(rig.path(n)))
    rig.chest = first(rig, r"chest|torso2|upper_torso")
    rig.chest = [n for n in rig.chest if n != rig.body]
    rig.leaves = first(rig, r"(leaf|leaves|petal|frond|shell|flower)_?\d*") if not tail else []
    rig.elbows = first(rig, r"arm_(left|right)2") if not tail else []
    rig.fans = first(rig, r"(fin|leaf|ear|wing_ground)_(left|right)")
    rig.anchor = bool(rig.feet)
    rig.supports = {n for tip, _, _ in rig.feet.values() for n in rig.path(tip)}
    # Some quadrupeds attach all four legs directly to the body. Swinging
    # the torso around a rear pivot then pulls the chest away from the paws.
    rig.split = (rig.family == "quadruped" and bool(rig.whip) and len(rig.feet) >= 4
                 and "torso" in rig.roles and rig.roles["torso"] not in rig.supports)
    # A tail group (or a trimmed tail) still has a useful common pivot.
    quad = rig.family == "quadruped" and len(rig.feet) >= 2
    rig.brush = first(rig, r"tails|tail_medium") if quad and not rig.whip else []
    if rig.brush:
        rig.whip = rig.brush
    rig.fan_width = sum(rig.parent(n) in rig.brush for n in rig.still if n.startswith("tail"))
    rig.free_parts = []
    rig.spine = .16 if rig.split else 1.
    if quad and not rig.split:
        torso = rig.roles.get("torso")
        # Bound the arc at the leg sockets, including rigs where only the
        # hind legs live outside the torso. Long, low bodies need less yaw.
        if torso:
            radius = max(((rig.base[n][1] - rig.base[torso][1]).length
                          for n in rig.feet if torso not in rig.path(n)), default=0.)
            if radius:
                angle = 24 if rig.whip else 46
                rig.spine = min(1., .065 * rig.height / (math.radians(angle) * radius))
        rig.free_parts = [n for n in first(rig, r"bulb_master|bulb|foliage|stinger|ice|mushrooms|claw_(left|right)")
                          if n not in rig.supports]
    rig.low = quad and len(rig.feet) == 2 and "arms" in rig.still
    if rig.low:
        # On a prone body the forelimbs rest along the floor.
        rig.limbs = [n for n in rig.limbs if "arms" not in rig.path(n)]
    rig.upright = (rig.split and len(rig.whip) > 1 and
                   rig.base[rig.whip[-1]][1].z - rig.base[rig.whip[0]][1].z > .22 * rig.height)
    rig.crest = []
    if rig.split:
        rig.crest = [n for n in rig.still if re.fullmatch(r"(forehead_|head_)?leaf_?\d*", n)
                     and rig.roles.get("head") in rig.path(n)]
        rig.crest.sort(key=lambda n: len(rig.path(n)))
    rig.stance = "free"
    rig.blades = first(rig, "tail_blade")


def step(rig):
    # Keep supports at the idle footprint. Let the knees take the weight.
    return [(tip, chain, Vector(), level) for tip, chain, _, level in rig.stand]


def action(rig, tick, gain=1, response=None, rise=0):
    hips = beat(SWING, tick, -1.4)
    swing = beat(SWING, tick)
    low = beat(LOAD, tick)
    body = 10 if rig.anchor else 38
    shoulder = 24 if rig.whip else 46
    spine = rig.spine
    shoulder *= spine
    weight = .55 if spine < 1. else 1.
    body *= weight
    turns = {rig.body: spin((-5 * low * weight, 5 * swing * weight, body * hips), gain)}
    if "torso" in rig.roles:
        turns[rig.roles["torso"]] = spin((-7 * low * spine, -6 * swing * spine, shoulder * swing), gain)
    else:
        shoulder = 0
    # Stretch through the chest as the hips brake. Keep the gaze near the target.
    for bone in rig.chest:
        turns[bone] = spin((-6 * low, -8 * swing, 12 * beat(SWING, tick, .65)), gain * spine)
    gaze = body + shoulder + 12 * bool(rig.chest) * spine
    for role, delay, share in (("neck", .5, .32), ("head", 1, .42)):
        chain = rig.chains[role]
        for i, bone in enumerate(chain):
            s = beat(SWING, tick, delay + .4*i)
            yaw = -share * gaze * s
            if role == "head" and spine < 1 and not (rig.whip or rig.free_parts):
                yaw += 18 * beat(LASH, tick, .4)
            turns[bone] = spin((5 * low, 3 * s, yaw), gain / len(chain))
    if rig.low:
        turns["arms"] = spin((0, 0, 18 * beat(LASH, tick, .5)), gain)
    for bone in rig.free_parts:
        wave = beat(LASH, tick, .35)
        turns[bone] = spin((-4 * low, 12 * wave, 29 * wave), gain)
    for i, bone in enumerate(rig.whip):
        u = i / max(1, len(rig.whip)-1)
        whip = beat(LASH, tick, 1.6 * u - .9)
        if rig.low:
            turns[bone] = spin((0, 0, 74 * whip), gain / len(rig.whip))
            continue
        if rig.brush:
            # Keep the outside of a wide fan behind the shoulders.
            yaw = min(49, 165 / max(1, rig.fan_width))
            turns[bone] = spin((-9 * abs(whip), 8 * whip, yaw * whip), gain)
            continue
        if rig.upright:
            # Sweep an upright tail sideways from the base instead of twisting its tip.
            turns[bone] = spin((-12 * abs(whip), 57 * whip, 14 * whip), gain / len(rig.whip))
            continue
        turns[bone] = spin((-23 * abs(whip), 12 * whip, 108 * whip), gain / len(rig.whip))
    # A flat blade turns edge-on at the end of a big sweep. Show its broad face.
    for blade in rig.blades:
        turns[blade] = spin((-12 * low, 24 * swing, -42 * swing), gain)
    for leaf in rig.leaves:
        wave = beat(LASH, tick, .5)
        turns[leaf] = spin((-12 * low, 25 * wave, 40 * wave), gain)
    for i, bone in enumerate(rig.crest):
        u = i / max(1, len(rig.crest)-1)
        wave = beat(LASH, tick, 1.8 * u - .8)
        turns[bone] = spin((-18 * abs(wave), 23 * wave, 80 * wave), gain * (.25 if rig.upright else 1.) / len(rig.crest))
    for elbow in rig.elbows:
        side = -1 if "left" in elbow else 1
        follow = beat(LASH, tick, .8)
        turns[elbow] = spin((side * 32 * follow, 0, 26 * follow), gain)
    for bone in rig.limbs + rig.fans:
        side = -1 if "left" in bone else 1
        s = beat(LASH, tick, -1.2 if not rig.whip else .6)
        if "wing" in bone:
            turns[bone] = spin((-5 * low, side * 12 * abs(s), 34 * s), gain)
        elif "arm" in bone:
            turns[bone] = spin((side * 63 * s, side * 27 * abs(s), 33 * s), gain)
        else:
            turns[bone] = spin((-8*low, side * 21*low + 12*s, 20*s), gain * (.3 if rig.split else 1.))
    travel = .025 if rig.anchor else .09
    moves = {rig.body: rig.size * gain * weight * Vector((-travel*swing, -travel*low, -.034*low)) + Vector((0, 0, rise))}
    if rig.stance == "tail":
        # A low wing or a long carried object can hit the ground on another
        # form. Keep the feet still and turn the free trunk around vertical.
        turns = {n: turns[n] for n in rig.whip if n not in rig.supports}
        torso = rig.roles.get("torso")
        if torso and torso not in rig.supports:
            turns[torso] = spin((0, 0, shoulder * swing), gain)
        return turns, {rig.body: Vector((0, 0, rise))}
    if rig.stance == "braced":
        # On short or rigid legs keep the sweep above the support joints.
        moves[rig.body] *= .24
        moves[rig.body].z += .76 * rise
        for bone in turns.keys() & rig.supports:
            q = turns[bone].to_quaternion()
            q.angle *= .24
            turns[bone] = q.to_matrix()
    rig.plants = step(rig)
    rig.reach(turns, moves, 1)
    return turns, moves


def fit(rig, tick, gain, previous, response):
    turns, moves = action(rig, tick, gain)
    state = rig.solve(turns, moves)
    sink = rig.floor - min(v.z for _, v, _ in rig.points(state))
    if sink > .01:
        turns, moves = action(rig, tick, gain, rise=sink)
    return turns, moves, gain


def check(rig, clip):
    worst = [0.] * 3
    last, jump = None, 0.
    lift = 0.
    for half in range(2*END+1):
        state = rig.playback(clip["bones"], half / (2*FPS))
        slip, sink, overlap = rig.errors(state)
        if rig.family == "quadruped":
            for tip, v, local in rig.feet.values():
                rot, pos = state[tip]
                lift = max(lift, (pos + rot @ local - v).z / rig.height)
        worst = [max(a, b) for a, b in zip(worst, (slip*rig.height, sink*rig.height, overlap))]
        head = state[rig.roles.get("head", rig.body)][1]
        if last is not None:
            jump = max(jump, (head-last).length/rig.height)
        last = head
    return dict(zip(("miss", "sink", "overlap"), worst), jump=jump, lift=lift)


def grounded(stats):
    return passes(stats) and stats["lift"] <= .07


def bake(row):
    _, folder, models, family, _ = row
    solve.TICKS, solve.action, solve.corrected = END, action, fit
    # Every form plays the same clip. Cache its local transforms and bounds
    # before loading the common model, which needs the live Blender scene.
    forms = []
    for model in models[1:]:
        form = load(folder, model, family)
        setup(form)
        form.parent = {n: form.parent(n) for n in form.still}.get
        forms.append(form)
    rig = load(folder, models[0], family)
    setup(rig)
    attempts = [(gain, "free") for gain in (1., .85, .7, .55, .4)]
    attempts.extend((gain, "braced") for gain in (.7, .5, .4))
    if rig.whip:
        attempts.append((.85, "tail"))
    for gain, stance in attempts:
        rig.stance = stance
        if stance == "tail":
            rig.p.keys.clear()  # Drop limb tracks keyed by the previous full-body attempt.
        clip = pack(rig, solve.bake(rig, gain, True)[0])
        stats = check(rig, clip)
        print(row[0], stance, gain, {k: round(v, 4) for k, v in stats.items()}, flush=True)
        if not grounded(stats) or stats["jump"] >= .2:
            continue
        if any(abrupt(b.get("rotation", {})) for b in clip["bones"].values()):
            continue
        if all(grounded(check(form, clip)) for form in forms):
            return clip
    raise ValueError("No stable fit within support and rotation limits")


MOVES = set("""
    iceshard razorleaf magicalleaf present tailwhip ragepowder powder leafstorm leafage rockthrow
    sandattack watershuriken gust fairywind leechseed seedbomb eggbomb sleeppowder stunspore poisonpowder spore
""".split())


def abrupt(channel):
    keys = list(channel.items())
    return any(max(abs(x-y) for x, y in zip(v, w)) > 100 * FPS * (float(t)-float(u))
               for (u, v), (t, w) in zip(keys, keys[1:]))


def pack(rig, clip):
    # An equivalent Euler solution can end one full turn away from idle.
    # In that case express the short swing as local axis-angle components.
    for bone, tracks in clip["bones"].items():
        rotation = tracks.get("rotation", {})
        if abrupt(rotation):
            rest = rig.still[bone][2]
            inverse = rig.p._euler(rest).inverted()
            for t, delta in rotation.items():
                target = rig.p._euler([a+b for a, b in zip(rest, delta)])
                q = (target @ inverse).to_quaternion()
                rotation[t] = list(q.axis * math.degrees(q.angle)) if any(delta) else [0, 0, 0]
    clip = compact(clip)
    for tracks in clip["bones"].values():
        for kind, channel in tracks.items():
            if kind == "rotation":
                tracks[kind] = {t: [round(x, 1) for x in v] for t, v in thin(channel, .62).items()}
    return clip


def build(row):
    try:
        return bake(row)
    except PROBLEMS as exc:
        print("LEFT OUT", row[0], type(exc).__name__, str(exc), flush=True)
        return None


def save(clips):
    lines = [json.dumps(key) + ":" + json.dumps(clip, separators=(",", ":")) for key, clip in clips.items()]
    data = '{"format_version":"1.8.0","animations":{\n' + ",\n".join(lines) + "\n}}\n"
    if len(data) >= 4_000_000:
        sys.exit("Animation file exceeds 4 MB")
    (ART / "companions_fling.animation.json").write_text(data)
    print(len(clips), "clips,", len(data), "bytes")


if __name__ == "__main__":
    if bpy.app.version != (5, 3, 1):
        sys.exit("Use bpy 5.3.1")
    if sys.argv[1:]:
        rows = {row[0]: row for row in learners(None, None)}
        selected = [rows[name] for name in sys.argv[1:]]
    else:
        selected = learners(MOVES, "special")
    save({"animation.companions_fling." + row[0]: clip for row in selected if (clip := build(row))})
