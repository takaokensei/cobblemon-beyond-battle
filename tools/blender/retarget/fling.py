"""Bake one lateral throw over an idle pose. Pass the preview models on the command line."""
import json
import re
import sys

from bite import ART, FPS, Vector, bpy, compact, curve, first, learners, load, passes, prepare, solve, spin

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
    rig.elbows = first(rig, r"arm_(left|right)2") if not tail else []
    rig.fans = first(rig, r"(fin|leaf|ear|wing_ground)_(left|right)")
    rig.anchor = bool(rig.feet)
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
    turns = {rig.body: spin((-5 * low, 5 * swing, body * hips), gain)}
    if "torso" in rig.roles:
        turns[rig.roles["torso"]] = spin((-7 * low, -6 * swing, shoulder * swing), gain)
    # Stretch through the chest as the hips brake. Keep the gaze near the target.
    for bone in rig.chest:
        turns[bone] = spin((-6 * low, -8 * swing, 12 * beat(SWING, tick, .65)), gain)
    for role, delay, share in (("neck", .5, .32), ("head", 1, .42)):
        chain = rig.chains[role]
        for i, bone in enumerate(chain):
            s = beat(SWING, tick, delay + .4*i)
            turns[bone] = spin((5 * low, 3 * s, -share * (body + shoulder + 12 * bool(rig.chest)) * s), gain / len(chain))
    for i, bone in enumerate(rig.whip):
        u = i / max(1, len(rig.whip)-1)
        whip = beat(LASH, tick, 1.6 * u - .9)
        turns[bone] = spin((-23 * abs(whip), 12 * whip, 108 * whip), gain / len(rig.whip))
    # A flat blade turns edge-on at the end of a big sweep. Show its broad face.
    for blade in rig.blades:
        turns[blade] = spin((-12 * low, 24 * swing, -42 * swing), gain)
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
            turns[bone] = spin((-8*low, side * 21*low + 12*s, 20*s), gain)
    travel = .025 if rig.anchor else .09
    moves = {rig.body: rig.size * gain * Vector((-travel*swing, -travel*low, -.034*low)) + Vector((0, 0, rise))}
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
    for half in range(2*END+1):
        state = rig.playback(clip["bones"], half / (2*FPS))
        slip, sink, overlap = rig.errors(state)
        worst = [max(a, b) for a, b in zip(worst, (slip*rig.height, sink*rig.height, overlap))]
        head = state[rig.roles.get("head", rig.body)][1]
        if last is not None:
            jump = max(jump, (head-last).length/rig.height)
        last = head
    return dict(zip(("miss", "sink", "overlap"), worst), jump=jump)


def bake(row):
    _, folder, models, family, _ = row
    solve.TICKS, solve.action, solve.corrected = END, action, fit
    for gain in (1., .85, .7, .55, .4):
        rig = load(folder, models[0], family)
        setup(rig)
        clip = compact(solve.bake(rig, gain, True)[0])
        stats = check(rig, clip)
        print(row[0], gain, {k: round(v, 4) for k, v in stats.items()}, flush=True)
        if passes(stats):
            return clip
    raise ValueError("Support limits exceeded")


if __name__ == "__main__":
    if bpy.app.version != (5, 3, 1) or len(sys.argv) < 2:
        sys.exit("Use bpy 5.3.1 and pass the stage-one species")
    rows = {row[0]: row for row in learners(None, None)}
    clips = {"animation.companions_fling." + name: bake(rows[name]) for name in sys.argv[1:]}
    lines = [json.dumps(key) + ":" + json.dumps(clip, separators=(",", ":")) for key, clip in clips.items()]
    (ART / "companions_fling.animation.json").write_text(
        '{"format_version":"1.8.0","animations":{\n' + ",\n".join(lines) + "\n}}\n")
