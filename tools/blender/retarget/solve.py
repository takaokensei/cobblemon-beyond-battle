"""Body motion only. SurfLiftMixin owns vertical wave travel."""
import json
import math
from pathlib import Path
from tempfile import TemporaryDirectory

from pokemon import FPS, WORLD, sample
from charge_rig import smooth, spin
from mathutils import Vector
from motion import ZERO, vector

TICKS = 40
FIRE = 8


def action(rig, tick, gain=0, scale=1, response=None):
    def effort(t):
        gather = smooth(t/5)*(1-smooth((t-5)/3))
        launch = smooth((t-5)/3)*(1-smooth((t-9)/7))
        return gather-launch

    swim = rig.family in ("floating", "serpentine")
    e = effort(tick)
    roll = math.sin((tick-9)*math.pi/9)*smooth((tick-9)/5)*smooth((40-tick)/9)
    depth = 1 if swim else (.63 if len(rig.feet) >= 3 else .78)
    turns = {rig.body: spin((13*depth*e, 6*depth*roll, 5*roll), scale)}
    # Secondary chains trail the trunk. Spread flex over the connected links.
    for role, weight, lag in (("torso", 5, 0), ("neck", 6, 1), ("head", -5, 1), ("tail", -12, 2)):
        root = rig.roles.get(role)
        if not root:
            continue
        links = [root]
        while len(links) < 7:
            following = [n for n in rig.still if rig.parent(n) == links[-1]
                         and n.startswith(role) and n[len(role):].isdigit()]
            if len(following) != 1:
                break
            links.extend(following)
        lengths = [max(.001, rig.still[n][0].length) for n in links]
        for i,(n,length) in enumerate(zip(links, lengths)):
            share = length/sum(lengths)
            delayed = effort(tick-lag-i*.65)
            # Blend the reference velocity envelope into the first eight ticks
            # of follow-through. Fade both ends so FIRE and recovery are fixed.
            envelope = (response or {}).get(role)
            blend = 0.
            if envelope and FIRE < tick < FIRE+8:
                j = tick-FIRE
                blend = (envelope[j]-.5)*2*math.sin(math.pi*j/8)
            turns[n] = spin((weight*delayed, -3*roll, weight*.55*roll),
                            scale*share*(1+gain*blend))
    slide = .045 if swim else .014
    moves = {rig.body: Vector((0, -slide*e, -.012*abs(e))) * (rig.height*scale)}
    rig.reach(turns, moves, 1.)
    return turns, moves


def references(rig, clips):
    for key, clip in sorted(clips.items()):
        if key.split(".")[-1] not in ("cry", "physical", "special", "ground_idle", "water_idle", "battle_idle"):
            continue
        channels = clip.get("bones", {})
        roles = [role for role, bone in rig.roles.items() if bone in channels]
        duration = min(2., float(clip.get("animation_length", 0)))
        if len(roles) < 2 or duration < .4:
            continue
        # Original tracks are absolute offsets from rest. Remove our idle snapshot.
        frames = []
        for tick in range(round(duration*FPS)+1):
            t = tick/FPS
            adjusted = {}
            for n,c in channels.items():
                if n not in rig.still:
                    continue
                adjusted[n] = {k: [v-b for v,b in zip(vector(c.get(k), t, sample),
                                                     sample(rig.p.idle.get(n, {}).get(k), 0))]
                               for k in ("rotation", "position")}
            frames.append(rig.descriptors(rig.playback(adjusted, 0)))
        yield key, roles, frames


def corrected(rig, tick, gain, previous, response):
    # Search a small trust region. A stable support can trade some displacement
    # for less sliding, but cannot erase the launch.
    candidates = []
    plant = 1-smooth((tick-6)/4)
    for scale in (1., .88, .76):
        turns, moves = action(rig, tick, gain, scale, response)
        state = rig.solve(turns, moves)
        drifts = [state[n][1]+state[n][0] @ x-v for n,v,x in rig.feet.values()]
        if drifts:
            drift = sum(drifts, Vector())/len(drifts)
            delta = Vector((-drift.x, -drift.y, 0))
            if delta.length > .02*rig.height:
                delta.length = .02*rig.height
            moves[rig.body] += delta*plant
        state = rig.solve(turns, moves)
        slip, sink, overlap = rig.errors(state)
        moves[rig.body].z += min(.055, sink)*rig.height
        balance = 0.
        if drifts:
            supports = [v for _,v,_ in rig.feet.values()]
            center = state[rig.body][1]
            balance = max(0., *(max(min(a)-x, x-max(a))/rig.height
                                  for x,a in zip(center.xy, zip(*supports))))
        loss = ((1-scale)**2*.012 + (scale-previous)**2*.035 + (1+5*plant)*slip**2
                + 4*max(0,sink-.055)**2 + 6*overlap**2 + plant*balance**2)
        candidates.append((loss, scale, turns, moves))
    _, scale, turns, moves = min(candidates, key=lambda c:c[0])
    return turns, moves, scale


def bake(rig, gain, correction=False, response=None):
    p = rig.p
    last = {}
    scales = []
    driven = {n for tip, chain, _, _ in rig.plants for n in [tip, *chain]}
    for tick in range(TICKS+1):
        turns, moves = action(rig, tick, gain, response=response)
        if correction and 0 < tick < TICKS:
            turns,moves,scale = corrected(rig, tick, gain, scales[-1], response)
        else:
            scale = 1.
        scales.append(scale)
        state = rig.solve(turns, moves)
        for n in sorted(turns.keys() | moves.keys() | driven):
            parent = rig.parent(n)
            frame = state[parent][0] if parent else WORLD.to_3x3()
            angles = rig.still[n][2]
            initial = p._euler(angles).to_euler()
            rot = (frame.inverted() @ state[n][0]).to_euler("XYZ", last.get(n, initial))
            last[n] = rot
            delta = [math.degrees(a)-b for a,b in zip(rot,angles)]
            d = frame.inverted() @ (moves.get(n, Vector())*16)
            if tick in (0, TICKS):
                delta, d = ZERO, Vector()
            p.key(n, tick/FPS, turn=delta, move=(d.x,-d.y,d.z), ease="LINEAR")
    with TemporaryDirectory() as folder:
        path = Path(folder)/"clip.json"
        p.write(path, "candidate", TICKS/FPS)
        return json.loads(path.read_text())["animations"]["candidate"], min(scales)


def validate(rig, clip, generic=False):
    bones = clip["bones"]
    if not generic and (not bones or bones.keys()-rig.still.keys()):
        raise ValueError("unknown or empty bones")
    if clip["animation_length"] != TICKS/FPS:
        raise ValueError("duration")
    jump = 0.
    for c in bones.values():
        for channel in c.values():
            times = list(map(float,channel))
            if times != sorted(set(times)) or times[0] < 0 or times[-1] > TICKS/FPS:
                raise ValueError("time bounds")
            values = list(channel.values())
            if not all(math.isfinite(v) for row in values for v in row):
                raise ValueError("nonfinite")
            if not generic and any(abs(v)>.01 for row in (values[0],values[-1]) for v in row):
                raise ValueError("nonneutral")
            for a,b in zip(values,values[1:]):
                jump = max(jump, max(abs(x-y) for x,y in zip(a,b)))
    residuals, pitch, frames = [], [], []
    for i in range(2*TICKS+1):
        t = i/(2*FPS)
        state = rig.playback(bones,t)
        frames.append(state[rig.body][1])
        residuals.append(rig.errors(state))
        forward = state[rig.body][0] @ rig.base[rig.body][0].transposed() @ Vector((0,1,0))
        pitch.append(math.degrees(math.atan2(forward.z,forward.y)))
    # Largest pitch excursion after anticipation, sampled independently of the key names.
    idx = max(range(12,29),key=lambda i: abs(pitch[i]-pitch[10]))
    accel = max((a-2*b+c).length for a,b,c in zip(frames,frames[1:],frames[2:]))*(2*FPS)**2
    return dict(launch=idx/2, swing=abs(pitch[10]-pitch[idx]), jump=jump,
                slip=max(r.x for r in residuals[:13]) if rig.feet else None,
                sink=max(r.y for r in residuals), overlap=max(r.z for r in residuals),
                acceleration=accel/rig.height)
