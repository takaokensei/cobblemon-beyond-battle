"""Bake one mouth discharge across the requested rigs. Requires bpy 5.3.1."""
import argparse
import json
import math
from unittest.mock import patch

from bite import ART, FPS, Vector, bpy, compact, curve, first, learners, links, load, passes, prepare, solve, spin, thin

FIRE = 24
HOLD = 16
RECOVERY = 14

# Each row is a phase of the same performance. Forward and rise use body
# heights. Positive pitch raises the muzzle in the solver's world space.
# phase           hips  chest  neck  aim   gape  forward   rise   spread tail
REST =            (0,    0,     0,    0,    0,    0,        0,     0,      0)
SET =             (-4,  -4,    -3,   -5,    0,   -.025,   -.03,  -.15,    5)
INHALE =          (6,   10,    13,   20,    9,   -.072,    .027, -.58,  -12)
THROW =           (-7, -13,   -13,    7,   44,    .099,   -.035, 1,      19)
KICK =            (1,   -4,    -6,   15,   40,   -.009,   -.012, .83,     6)
BRACE =           (-5,  -8,    -9,    8,   42,    .055,   -.03,  .72,    11)
EXHALE =          (-4,  -5,    -2,   -8,    0,    .01,    -.036, .15,     3)
RETURN =          (1,    1,     1,    3,    0,   -.009,    .004,-.07,    -3)


def performance(hold):
    stop = FIRE + hold
    beats = [(0, REST), (.3*FIRE, SET), (.79*FIRE, INHALE), (FIRE, THROW),
             (FIRE+3, KICK), (FIRE+6, BRACE), (stop, BRACE),
             (stop+5, EXHALE), (stop+10, RETURN), (stop+RECOVERY, REST)]
    return [list(zip([t for t, _ in beats], values)) for values in zip(*(pose for _, pose in beats))]


def action(rig, tick, tracks):
    end = tracks[0][-1][0]

    def read(index, lag=0):
        t = max(0, tick-lag*min(1, (end-tick)/RECOVERY))
        return curve(tracks[index], t)

    def wind(index, peak):
        # Stagger the inhale, then bring every link to full extension on FIRE.
        if tick >= FIRE:
            return read(index)
        phase = tick/FIRE
        t = .79*phase/peak if phase < peak else .79+.21*(phase-peak)/(1-peak)
        return curve(tracks[index], t*FIRE)

    hip, chest, neck = wind(0, .69), wind(1, .73), wind(2, .77)
    aim, gape = wind(3, .81), read(4)
    drive, lift = wind(5, .72), wind(6, .75)
    if rig.coils:
        # Leave the heavy loops on the floor and reach from the neck.
        hip = lift = 0
        chest *= .18
        drive *= .32
        neck *= 1.85
    if not rig.chains["neck"]:
        # A short muzzle needs a wider jaw arc and more travel at the root.
        drive *= 1.35
        gape *= 1.32
    thrust = max(0, tick-FIRE)
    pressure = min(1, thrust/5, max(0, (end-RECOVERY-tick)/3))
    pulse = pressure*math.sin(thrust*1.5)
    hip *= .55 if rig.feet else 1
    turns = {rig.body: spin((hip, 0, 0))}
    if "torso" in rig.roles:
        turns[rig.roles["torso"]] = spin((chest+.65*pulse, 0, 0))
    else:
        chest = 0
    if not rig.chains["neck"]:
        neck = 0
    for role, angle in (("neck", neck), ("head", aim-hip-chest-neck)):
        chain = rig.chains[role]
        for name in chain:
            turns[name] = spin((angle/len(chain), 0, 0))
    for name in rig.jaws:
        turns[name] = spin((-gape-1.2*pulse, 0, 0))
    for name in rig.limbs:
        sign = -1 if "left" in name else 1
        turns[name] = spin((-18, 23*sign, 12*sign), read(7, 2))
    tail = rig.chains["tail"]
    for i, name in enumerate(tail):
        turns[name] = spin((read(8, 2+i*.65), 0, 0), 1/len(tail)**.7)
    for i, name in enumerate(rig.coils):
        turns[name] = spin((0, 0, (-1)**i*6), read(7, 1+i*.45))
    moves = {rig.body: Vector((0, drive-.004*pulse, lift))*rig.size}
    return turns, moves


def step(rig, turns, moves):
    """Brace on the existing contacts and close any remaining reach error at the limb root."""
    rig.reach(turns, moves, 1.)
    state = rig.solve(turns, moves)
    for tip, chain, _, _ in rig.stand:
        moves[chain[0]] = rig.base[tip][1]-state[tip][1]


def fit(rig, tick, tracks):
    turns, moves = action(rig, tick, tracks)
    step(rig, turns, moves)
    sink = rig.errors(rig.solve(turns, moves)).y*rig.height
    if sink > .005:
        moves[rig.body].z += sink
        for _, chain, _, _ in rig.stand:
            moves[chain[0]].z -= sink
    return turns, moves


def bake(rig, hold):
    prepare(rig)
    # Plant the whole paw rather than rolling the paw around a single toe.
    rig.stand = [(chain[-1], chain[:-1], goal, level) if "toe" in tip and "paw" in chain[-1]
                 else (tip, chain, goal, level) for tip, chain, goal, level in rig.stand]
    rig.plants = rig.stand
    if not rig.chains["tail"] and "tail_1" in rig.still:
        rig.roles["tail"] = "tail_1"
        rig.chains["tail"] = links(rig, "tail")
    rig.limbs += first(rig, r"fin_(left|right)")
    if "neck2" in rig.path(rig.roles.get("head", rig.body)) and "neck2" not in rig.chains["neck"]:
        rig.chains["neck"].append("neck2")
    tracks = performance(hold)
    end = FIRE+hold+RECOVERY

    # Scope the shared Blender baker's callbacks to this clip.
    def pose(body, tick, *args, **kwargs):
        return fit(body, tick, tracks)

    with patch.object(solve, "TICKS", end), patch.object(solve, "action", pose):
        raw, _ = solve.bake(rig, 0)
    clip = compact(raw)
    if rig.mouth:
        name, shift = rig.mouth
        reveal = {str(t/FPS): [0, 0, -max(.18, shift)*amount] for t, amount in
                  [(0, 0), (.8*FIRE, 0), (.9*FIRE, 1), (FIRE+hold, 1), (FIRE+hold+4, 0), (end, 0)]}
        clip["bones"][name] = {"position": thin(reveal, .001)}
    return clip


def check(rig, clip):
    end = round(clip["animation_length"]*FPS)
    worst = Vector()
    jump = 0.
    before = None
    for half in range(2*end+1):
        state = rig.playback(clip["bones"], half/(2*FPS))
        errors = rig.errors(state)*rig.height
        worst = Vector(map(max, zip(worst, errors)))
        head = state[rig.roles.get("head", rig.body)][1]
        if before is not None:
            jump = max(jump, (head-before).length)
        before = head
    return dict(miss=worst.x, sink=worst.y, overlap=worst.z, jump=jump)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("species", nargs="+")
    parser.add_argument("--hold", type=int, default=HOLD, help="ticks from discharge to closing")
    args = parser.parse_args()
    if args.hold < 7 or bpy.app.version != (5, 3, 1):
        parser.error("Use bpy 5.3.1 and a hold of at least seven ticks")
    wanted = set(args.species)
    clips = {}
    for name, folder, models, family, _ in learners(None, None):
        if name not in wanted:
            continue
        rig = load(folder, models[0], family)
        clip = bake(rig, args.hold)
        result = check(rig, clip)
        print(name, {k: round(v, 4) for k, v in result.items()}, flush=True)
        if not passes(result):
            raise ValueError(f"Contact failed for {name}")
        clips["animation.companions_breath."+name] = clip
        wanted.remove(name)
        if not wanted:
            break
    if wanted:
        parser.error(f"Unresolved rigs: {sorted(wanted)}")
    text = ",\n".join(json.dumps(k)+":"+json.dumps(v, separators=(",", ":")) for k, v in clips.items())
    (ART/"companions_breath.animation.json").write_text('{"format_version":"1.8.0","animations":{\n'+text+'\n}}\n')


if __name__ == "__main__":
    main()
