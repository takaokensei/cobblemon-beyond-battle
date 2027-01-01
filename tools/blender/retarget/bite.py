"""One bite, solved on any rig. Run with bpy 5.3.1 to rebuild companions_bite.animation.json.

The curves below are the whole performance. Ticks give the time, body heights give the distance, and x pitches up.
anatomy.Rig finds the trunk, head, tail and feet of each species, so nothing here names a Pokémon except the list.
"""
import json
import math
import re
import sys
from pathlib import Path

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE.parent))
from pokemon import bpy, FPS
from charge_rig import smooth, spin
from cohort import ART
from mathutils import Vector
import solve

HIT, END = 21, 42
SPECIES = {"mightyena": "0262", "arcanine": "0059", "feraligatr": "0160",
           "aerodactyl": "0142", "seviper": "0336", "sharpedo": "0319"}

# Gather, hold the tension, spring with the jaws open, snap shut on HIT, tear, recover.
PITCH = (0, 0), (7, -7), (14, -10), (18, 12), (HIT, -11), (24, -9), (28, 3), (34, -2), (END, 0)
DRIVE = (0, 0), (7, -.07), (15, -.13), (18, .08), (HIT, .36), (25, .33), (34, .03), (END, 0)
LIFT = (0, 0), (8, -.08), (15, -.11), (18, .07), (HIT, -.05), (25, -.06), (32, .01), (END, 0)
NECK = (0, 0), (8, -8), (15, -4), (18, 20), (HIT, -12), (25, -9), (31, 5), (END, 0)
HEAD = (0, 0), (8, 8), (15, 10), (18, 18), (HIT, 2), (25, 0), (31, 4), (END, 0)
JAW = (0, 0), (14, 0), (18, -38), (19.5, -40), (HIT, 2), (END, 0)
TAIL = (0, 0), (8, 10), (15, 16), (19, -14), (23, 22), (29, -8), (35, 3), (END, 0)
TEAR = (0, 0), (HIT, 0), (23, 11), (25, -10), (27, 6), (30, -2), (33, 0), (END, 0)
FLARE = (0, 0), (8, .5), (15, 1), (19, .9), (22, -.8), (28, .3), (35, 0), (END, 0)
# The leading feet leave the ground with the spring and land on the snap. The others follow.
LEAD = (0, 0), (16, 0), (HIT, .32), (30, .32), (36, 0), (END, 0)
LEAD_UP = (0, 0), (16, 0), (18.5, .12), (HIT, 0), (30, 0), (33, .05), (36, 0), (END, 0)
TRAIL = (0, 0), (18, 0), (23, .14), (32, .14), (38, 0), (END, 0)
TRAIL_UP = (0, 0), (18, 0), (20.5, .05), (23, 0), (32, 0), (35, .04), (38, 0), (END, 0)


def curve(keys, t):
    for (a, x), (b, y) in zip(keys, keys[1:]):
        if t <= b:
            return x + (y-x)*smooth((t-a)/(b-a))
    return keys[-1][1]


def late(t, lag):
    """Delay the middle of a curve but keep both of its ends on time."""
    return max(0, t-lag)*END/(END-lag)


def links(rig, role):
    chain = [rig.roles[role]] if role in rig.roles else []
    while chain and len(chain) < 9:
        following = [n for n in rig.still if rig.parent(n) == chain[-1] and re.fullmatch(role+r"_?\d+", n)]
        if len(following) != 1:
            break
        chain += following
    return chain


def first(rig, pattern):
    """Bones that match, without the ones that hang from another match."""
    found = [n for n in rig.still if re.fullmatch(pattern, n)]
    return [n for n in found if not set(rig.path(n)[1:]) & set(found)]


def front_feet(rig):
    """Some four-legged rigs call their front legs arms, which anatomy.Rig does not count as support."""
    if rig.family != "quadruped":
        return
    for top in first(rig, r"arm_(left|right)"):
        low = min(((n, v, local) for n, v, local in rig.points(rig.base) if top in rig.path(n)), key=lambda p: p[1].z)
        names = rig.path(low[0])
        chain = names[1:names.index(top)+1]
        if chain and low[1].z < rig.floor+.06*rig.height:
            rig.feet[top] = low
            rig.plants.append((low[0], chain[::-1], (0, 0, 0), True))


def real_feet(rig):
    """Long fur can reach the ground before the foot does. Stand on the foot."""
    for i, (tip, chain, goal, level) in enumerate(rig.plants):
        if not re.search("fluff|fur", tip):
            continue
        top = chain[0]
        low = [(n, v, local) for n, v, local in rig.points(rig.base)
               if top in rig.path(n)[1:] and re.search("foot|paw", n) and not re.search("fluff|fur", n)]
        if low:
            foot = min(low, key=lambda p: p[1].z)
            names = rig.path(foot[0])
            rig.feet[top] = foot
            rig.plants[i] = foot[0], names[1:names.index(top)+1][::-1], goal, level


def prepare(rig):
    """What the bite moves on this body, found once per rig."""
    front_feet(rig)
    real_feet(rig)
    rig.size = min(rig.height, 2.2)
    rig.swims = rig.family in ("floating", "serpentine")
    rig.chains = {role: links(rig, role) for role in ("neck", "head", "tail")}
    rig.jaws = first(rig, r"jaw(_?lower|_?bottom|1)?|(lower|bottom)_?jaw|mouth_?(lower|bottom)")
    rig.limbs = first(rig, r"(wing|arm)(_air|_upper|_open)?_(left|right)1?")
    used = {n for c in rig.chains.values() for n in c} | {n for _, c, _, _ in rig.plants for n in c}
    rig.limbs = [n for n in rig.limbs if n not in used]
    rig.coils = [n for n in rig.still if re.fullmatch(r"(segment|body|tail)_?\d+", n) and n not in used] \
        if rig.family == "serpentine" else []
    # Front feet lead on four legs. On two, the left one steps.
    spots = {tip: rig.base[tip][1] for tip, _, _, _ in rig.plants}
    middle = sum(v.y for v in spots.values())/len(spots) if spots else 0
    rig.lead = {t for t, v in spots.items() if (v.y > middle if len(spots) > 2 else v.x < 0)}
    rig.stand = list(rig.plants)
    # A body without a neck has to say it all with the trunk.
    rig.trunk = (.8 if len(rig.feet) > 2 else 1) * (1 if {"neck", "torso"} & rig.roles.keys() else 1.8)


def steps(rig, t, scale):
    plants = []
    for tip, chain, _, level in rig.stand:
        ahead, up = (LEAD, LEAD_UP) if tip in rig.lead else (TRAIL, TRAIL_UP)
        place = Vector((0, curve(ahead, t), curve(up, t)))*rig.size*scale
        plants.append((tip, chain, place, level))
    return plants


def bite(rig, t, scale=1., rise=0.):
    turns = {rig.body: spin((curve(PITCH, t)*rig.trunk, 0, curve(TEAR, t)*.3), scale)}
    if "torso" in rig.roles:
        turns[rig.roles["torso"]] = spin((curve(PITCH, t)*.5, 0, 0), scale)
    for role, keys, lag, each, yaw in (("neck", NECK, 0, .5, .5), ("head", HEAD, 0, .5, 1), ("tail", TAIL, 1, 1, 1.4)):
        chain = rig.chains[role]
        for i, n in enumerate(chain):
            at = late(t, lag+i*each)
            turns[n] = spin((curve(keys, at), 0, yaw*curve(TEAR, at)), scale/len(chain)**.7)
    for i, n in enumerate(rig.coils):
        turns[n] = spin((0, 0, (-1)**i*13*curve(FLARE, late(t, i*.7))), scale)
    for n in rig.jaws:
        turns[n] = spin((curve(JAW, t), 0, 0), scale)
    flare = curve(FLARE, t)
    for n in rig.limbs:
        side = -1 if "left" in n else 1
        turns[n] = spin((-8*flare, side*30*flare, side*10*flare) if "wing" in n
                        else (-32*flare, side*16*flare, side*10*flare), scale)
    far = 1.35 if rig.swims or rig.family == "flying" else 1
    moves = {rig.body: Vector((0, curve(DRIVE, t)*far, curve(LIFT, t)*(.6 if rig.swims else 1)))*rig.size*scale
             + Vector((0, 0, rise))}
    rig.plants = steps(rig, t, scale)
    rig.reach(turns, moves, 1.)
    return turns, moves


def faults(rig, state):
    """How far each foot is from its step, how deep the body goes and how much parts cross, in heights."""
    miss = max(((state[tip][1]-rig.base[tip][1]-place).length for tip, _, place, _ in rig.plants), default=0.)
    _, sink, overlap = rig.errors(state)
    return miss/rig.height, sink, overlap


def fitted(rig, t, _gain, previous, _response):
    """Variant D of the Surf study: lift the body out of the ground, and ask for less only where parts would cross."""
    best = None
    for scale in (1., .88, .76):
        rise = 0.
        for _ in range(3):
            turns, moves = bite(rig, t, scale, rise)
            miss, sink, overlap = faults(rig, rig.solve(turns, moves))
            # Lifting can pull a short leg off its step, so every height competes.
            loss = .02*(1-scale)**2 + .06*(scale-previous)**2 + 4*max(0, miss-.03)**2 + 4*sink**2 + 6*overlap**2
            if best is None or loss < best[0]:
                best = loss, turns, moves, scale
            if sink < .01:
                break
            rise += sink*rig.height
    return best[1:]


def thin(channel, slack):
    """Drop the keys that a straight line already passes through."""
    keys = [(float(t), v) for t, v in channel.items()]
    keep = {0, len(keys)-1}
    def split(a, b):
        (t0, u), (t1, v) = keys[a], keys[b]
        off, i = max(((max(abs(w-x-(y-x)*(t-t0)/(t1-t0)) for w, x, y in zip(at, u, v)), i)
                      for i, (t, at) in enumerate(keys[a+1:b], a+1)), default=(0, 0))
        if off > slack:
            keep.add(i)
            split(a, i)
            split(i, b)
    split(0, len(keys)-1)
    return {str(round(keys[i][0], 4)): [round(x, 3) for x in keys[i][1]] for i in sorted(keep)}


def compact(clip):
    bones = {}
    for name, tracks in clip["bones"].items():
        small = {}
        for kind, channel in tracks.items():
            if max(abs(x) for v in channel.values() for x in v) > .02:
                small[kind] = thin(channel, .25 if kind == "rotation" else .03)
        if small:
            bones[name] = small
    return dict(clip, bones=bones)


def bake(rig):
    prepare(rig)
    solve.TICKS = END
    solve.action = lambda rig, t, *_args, **_named: bite(rig, t)
    solve.corrected = fitted
    clip, least = solve.bake(rig, 0, True)
    return compact(clip), least


def check(rig, clip):
    """Read the exported clip back, between the keys too."""
    worst = [0., 0., 0.]
    jump, before = 0., None
    for i in range(2*END+1):
        rig.plants = steps(rig, i/2, 1.)
        state = rig.playback(clip["bones"], i/2/FPS)
        worst = [max(a, b) for a, b in zip(worst, faults(rig, state))]
        head = state[rig.roles.get("head", rig.body)][1].copy()
        if before is not None:
            jump = max(jump, (head-before).length/rig.height)
        before = head
    return dict(zip(("miss", "sink", "overlap"), (round(x, 3) for x in worst)), jump=round(jump, 3))


def build(name, family):
    from anatomy import load
    rig, _ = load(dict(folder=f"{SPECIES[name]}_{name}", family=family))
    clip, least = bake(rig)
    found = check(rig, clip)
    print(name, family, len(clip["bones"]), "bones", found, "least", least, flush=True)
    return rig, clip, found


def families():
    path = ART.parents[3]/"data/companions/companions/motion"
    shapes = {n: f.stem for f in path.glob("*.txt") for n in f.read_text().split()}
    return {n: shapes.get(n, "biped") for n in SPECIES}


if __name__ == "__main__":
    if bpy.app.version != (5, 3, 1):
        sys.exit("Expected bpy 5.3.1")
    clips = {}
    for name, family in families().items():
        _, clip, found = build(name, family)
        if not all(math.isfinite(x) for x in found.values()) or found["sink"] > .05:
            sys.exit(f"{name} goes through the ground")
        clips["animation.companions_bite."+name] = clip
    text = json.dumps({"format_version": "1.8.0", "animations": clips}, separators=(",", ":"))+"\n"
    (ART/"companions_bite.animation.json").write_text(text)
    print(len(text)//1024, "KB")
