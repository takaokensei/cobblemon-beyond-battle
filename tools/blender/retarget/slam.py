"""Shared vertical slam pilot. Pass six model identifiers on the command line."""
import argparse
import json
from unittest.mock import patch

from bite import ART, FPS, Vector, compact, curve, faults, learners, load, passes, prepare, solve, spin

HIT = 24
END = HIT + 20


def phase(t, delay=0):
    # Stretch only the approach. Follow-through keeps the same duration at any contact time.
    t = max(0., t - delay) * END / (END - delay)
    return min(t / HIT, 1.), max(0., t - HIT)


def pulse(t, delay=0):
    u, after = phase(t, delay)
    if after:
        return curve(((0, -.6), (2, -1), (7, .23), (12, -.08), (20, 0)), after)
    return curve(((0, 0), (.28, -.46), (.62, 1), (.78, .95), (1, -.6)), u)


def flight(t):
    u, _ = phase(t)
    if u < .36 or u >= 1:
        return 0.
    if u < .67:
        return 1 - ((.67 - u) / .31)**2
    # A short apex followed by accelerating descent, with no easing into contact.
    return 1 - (max(0., u - .76) / .24)**2


def step(rig, t):
    height = rig.size * .44 * flight(t)
    plants = []
    for tip, chain, _, level in rig.stand:
        tuck = .17 if tip in rig.lead else .07
        offset = Vector((0, 0, height + tuck * rig.stride * flight(t)**2))
        plants.append((tip, chain, offset, level))
    return plants


def action(rig, t, gain=0, scale=1., response=None, rise=0.):
    free = not rig.stand and (rig.swims or rig.family == "flying")
    turns = {rig.body: spin((16 * rig.trunk * pulse(t), 0, 0), scale)}
    torso = rig.roles.get("torso")
    if torso and torso != rig.body:
        turns[torso] = spin((10 * pulse(t, .6), 0, 0), scale)
    for role, angle, lag in (("neck", 14, 1), ("head", -10, 1.6), ("tail", -32, 2.5)):
        chain = rig.chains[role]
        for i, bone in enumerate(chain):
            beat = pulse(t, lag + 4 * i / len(chain))
            turns[bone] = spin((angle * beat, 0, 0), scale / len(chain)**.75)
    for i, bone in enumerate(rig.coils):
        turns[bone] = spin((0, 0, (-1)**i * 14 * pulse(t, 3 + 4*i/len(rig.coils))), scale)
    for bone in rig.limbs:
        side = -1 if "left" in bone else 1
        u, after = phase(t, 1.6 + side * .45)
        beat = (curve(((0, 0), (.28, -.23), (.73, 1), (1, .38)), u) if not after else
                curve(((0, .38), (2, -.17), (7, .15), (20, 0)), after))
        angles = (32, side * 50, side * 16) if "wing" in bone else (96, side * 18, side * 8)
        turns[bone] = spin(angles, scale * beat)

    u, after = phase(t)
    compression = (curve(((0, 0), (.3, -.13), (.38, 0), (1, 0)), u) if not after else
                   curve(((0, 0), (2, -.18), (7, .025), (12, -.01), (20, 0)), after))
    z = .44 * rig.size * flight(t) + scale * rig.stride * compression
    if free:
        # Brake above the idle level, then drift back down.
        z += rig.size * curve(((0, 0), (.34 * HIT, .13), (HIT, .19), (END, 0)), t)
    moves = {rig.body: Vector((0, 0, z + rise))}
    rig.plants = step(rig, t)
    rig.reach(turns, moves, 1.)
    if free and 0 < t < END:
        bottom = min(v.z for _, v, _ in rig.points(rig.solve(turns, moves)))
        clearance = .09 * rig.size * curve(((0, 0), (.4*HIT, 1), (HIT+4, 1), (END, 0)), t)
        moves[rig.body].z += max(0., rig.floor + clearance - bottom)
    return turns, moves


def fit(rig, t, gain, previous, response):
    best = None
    for scale in (1., .85, .65, .45):
        rise = 0.
        for _ in range(3):
            turns, moves = action(rig, t, scale=scale, rise=rise)
            miss, sink, overlap = faults(rig, rig.solve(turns, moves))
            loss = .04*(1-scale)**2 + .08*(previous-scale)**2 + 5*miss**2 + 8*sink**2 + 4*overlap**2
            if best is None or loss < best[0]:
                best = loss, turns, moves, scale
            if sink < .001:
                break
            rise += sink * rig.height
    return best[1:]


def bake(rig):
    with patch.multiple(solve, TICKS=END, action=action, corrected=fit):
        clip, _ = solve.bake(rig, 0, True)
    return compact(clip)


def check(rig, clip):
    worst = [0.] * 3
    previous = None
    jump = 0.
    for i in range(2 * END + 1):
        rig.plants = step(rig, i / 2)
        state = rig.playback(clip["bones"], i / (2 * FPS))
        worst = list(map(max, worst, faults(rig, state)))
        center = state[rig.body][1].copy()
        if previous is not None:
            jump = max(jump, (center - previous).length / rig.height)
        previous = center
    return dict(zip(("miss", "sink", "overlap"), worst), jump=jump)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("models", nargs=6)
    names = parser.parse_args().models
    rows = {row[0]: row for row in learners(None, None)}
    if len(set(names)) != 6 or set(names) - rows.keys():
        parser.error("Expected six distinct known models")
    clips = {}
    for name in names:
        _, folder, models, family, _ = rows[name]
        rig = load(folder, models[0], family)
        prepare(rig)
        clip = bake(rig)
        report = check(rig, clip)
        print(name, report)
        if not passes(report):
            raise ValueError(f"{name} exceeds the ground or foot limits")
        clips["animation.companions_slam." + name] = clip
    output = ART / "companions_slam.animation.json"
    output.write_text(json.dumps({"format_version": "1.8.0", "animations": clips}, separators=(",", ":")) + "\n")


if __name__ == "__main__":
    main()
