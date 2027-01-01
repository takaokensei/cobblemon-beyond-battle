"""Bake one asymmetric strike on the supplied pilot rigs with bpy 5.3.1."""
import json
import re
import sys
from unittest.mock import patch

from bite import ART, FPS, Vector, bpy, compact, curve, learners, load, passes, prepare, solve, spin
from mathutils import Quaternion

HIT = 24
END = HIT + 20


def pulse(t, start, peak, release, end):
    return curve(((0, 0), (start, 0), (peak, 1), (release, 1), (end, 0)), t)


def setup(rig):
    prepare(rig)
    # The leading paw leaves the support polygon until the return.
    rig.paw = next((chain[0] for tip, chain, _, _ in rig.stand
                    if 'right' in tip and 'front' in tip), None)
    rig.stand = [p for p in rig.stand if rig.paw not in p[1]]
    rig.plants = rig.stand
    rig.weapons = [n for n in rig.still if re.fullmatch(
        r'(arm|wing|claw|pincer)(_ground|_air|_upper)?_right', n)]
    if rig.paw and rig.paw not in rig.weapons:
        rig.weapons.append(rig.paw)

    # Hand locators define reach without depending on a particular elbow count.
    rig.strikers = {}
    for shoulder in rig.weapons:
        tip = next((n for n in rig.still if shoulder in rig.path(n) and
                    re.fullmatch(r'locator_hand_primary[0-9]*|front_paw_right', n)), None)
        if tip:
            path = rig.path(tip)
            rig.strikers[shoulder] = path[:path.index(shoulder)+1][::-1]
    if rig.coils:
        rig.chains['neck'] = [n for n in reversed(rig.path(rig.roles['head'])) if n.startswith('neck')]


def extend(rig, turns, moves, shoulder, amount):
    """Straighten the striking chain in world space after the torso has rotated."""
    if amount <= 0:
        return
    chain = rig.strikers.get(shoulder, [])
    # Keep the blow below long snouts and rotate the paw out of its support pose.
    slope = -.18 if any(n.startswith('hand_') for n in chain) else 0.
    aim = Vector((.09, 1, slope))
    for joint, end in zip(chain, chain[1:]):
        state = rig.solve(turns, moves)
        v = state[end][1]-state[joint][1]
        if v.length < .01:
            continue
        q = Quaternion().slerp(v.rotation_difference(aim), amount)
        parent = rig.parent(joint)
        basis = state[parent][0] @ rig.base[parent][0].inverted()
        turns[joint] = basis.inverted() @ q.to_matrix() @ basis @ turns.get(joint, spin((0, 0, 0)))


def step(rig, t, scale):
    # Shift the opposite foot first, then bring it back under the recovering chest.
    plants = []
    for tip, chain, _, level in rig.stand:
        stride = rig.stride * scale * (.14 if tip in rig.lead else 0)
        advance = pulse(t, HIT-8, HIT-2, HIT+6, END-3)
        lift = pulse(t, HIT-8, HIT-5, HIT-5, HIT-2) + pulse(t, HIT+6, HIT+11, HIT+11, END-3)
        plants.append((tip, chain, Vector((0, advance, .42*lift))*stride, level))
    return plants


def action(rig, t, scale):
    h = HIT
    wind = pulse(t, 1, h-9, h-6, h-1)
    hip = pulse(t, h-7, h-3, h-1, h+8)
    chest = pulse(t, h-5, h-1, h+1, h+11)
    punch = pulse(t, h-2.5, h, h, h+8)
    contact = pulse(t, h-2, h, h, h+4)
    cock = pulse(t, 3, h-7, h-3, h)
    recoil = pulse(t, h+1, h+6, h+7, END-1)
    twist = chest - wind - .23*recoil
    free = not rig.weapons
    turns = {rig.body: spin((4*wind-6*hip, 0, (21 if free else 8)*(hip-wind)), scale)}
    if rig.coils:
        turns[rig.body] = spin((0, 0, 3*(hip-wind)), scale)
        for i, n in enumerate(rig.coils):
            turns[n] = spin((0, 0, (-1)**i*8*(pulse(t, h-5+i, h+i, h+i, END)-wind)), scale)
    if 'torso' in rig.roles:
        turns[rig.roles['torso']] = spin((6*wind-10*chest, -4*twist, 21*twist), scale)
    for role, lag in [('neck', 1), ('head', 2), ('tail', 4)]:
        chain = rig.chains[role]
        for i, bone in enumerate(chain):
            delay = lag + i
            wave = pulse(t, h-5+delay, h-2+delay, h+delay, h+11+delay)
            yaw = (14*(punch-wind) if free else -11*twist) if role != 'tail' else 35*(wind-wave)
            pitch = (8*wave-4*wind) if role != 'tail' else 12*wave
            turns[bone] = spin((pitch, 0, yaw), scale/len(chain))
    if free:
        # Sweep across the target with the head. The fins and coils trail the turn.
        for side, sign in [('right', 1), ('left', -1)]:
            fin = 'fin_'+side
            if fin in rig.still:
                turns[fin] = spin((0, sign*24*(wind-recoil), -28*twist), scale)
    for n in rig.weapons:
        if 'wing' in n:
            turn = (0, -30*cock-23*punch, -27*cock+20*punch)
            if n+'2' in rig.still:
                sweep = pulse(t, h-2, h, h+2, h+10)
                turns[n+'2'] = spin((9*sweep, -6*cock, -18*cock+7*sweep), scale)
        elif n == rig.paw:
            turn = (56*cock+82*punch+25*recoil, -26*cock, 11*punch)
        else:
            turn = (42*punch-31*cock, -29*cock, 15*punch-21*cock)
        turns[n] = spin(turn, scale)
        other = n.replace('right', 'left')
        if other in rig.still and not rig.paw:
            turns[other] = spin((16*wind-16*punch, 6*wind, -9*wind), scale)
    drive = 1.4*rig.size if free else rig.stride
    moves = {rig.body: Vector((0, drive*(.21*chest-.09*wind), -.04*drive*wind))*scale}
    if free:
        moves[rig.body].x = rig.size*.12*(wind-punch)*scale
        moves[rig.body].y += .11*rig.size*contact*scale
    # Slide the shoulder blade forward as the chest finishes turning.
    for n in rig.weapons:
        moves[n] = Vector((0, .075*contact, 0))*rig.size*scale
        if 'wing' not in n:
            extend(rig, turns, moves, n, punch*scale)
    rig.plants = step(rig, t, scale)
    rig.reach(turns, moves, 1.)
    return turns, moves


def fit(rig, t, scale, **_):
    turns, moves = action(rig, t, scale)
    _, sink, _ = rig.errors(rig.solve(turns, moves))
    if sink > 1e-6:
        moves[rig.body].z += sink*rig.height
        rig.reach(turns, moves, 1.)
    return turns, moves


def check(rig, clip, scale):
    worst = dict.fromkeys(('miss', 'sink', 'overlap', 'jump'), 0.)
    # Prefer the grounded hand when the model contains both wing poses.
    tip = next((path[-1] for root, path in rig.strikers.items() if '_air' not in root),
               rig.roles.get('head', rig.body))
    reach = []
    before = None
    for i in range(2*END+1):
        state = rig.playback(clip['bones'], i/2/FPS)
        if i % 2 == 0:
            reach.append(state[tip][1].y)
        for foot, _, delta, _ in step(rig, i/2, scale):
            worst['miss'] = max(worst['miss'], (state[foot][1]-rig.base[foot][1]-delta).length)
        _, sink, overlap = rig.errors(state)
        worst['sink'] = max(worst['sink'], sink*rig.height)
        worst['overlap'] = max(worst['overlap'], overlap)
        head = state[rig.roles.get('head', rig.body)][1]
        if before is not None:
            worst['jump'] = max(worst['jump'], (head-before).length)
        before = head
    worst['peak'] = reach.index(max(reach))
    return worst


def bake(rig):
    setup(rig)
    with patch.object(solve, 'TICKS', END), patch.object(solve, 'action', fit):
        for scale in (1., .85, .7, .55):
            clip = compact(solve.bake(rig, scale)[0])
            found = check(rig, clip, scale)
            print(rig.weapons, scale, {k: round(v, 4) for k, v in found.items()}, flush=True)
            if passes(found) and found['peak'] == HIT:
                return clip
    raise ValueError('No safe fit')


def main(names):
    if bpy.app.version != (5, 3, 1) or len(names) != 6 or len(set(names)) != 6:
        sys.exit('Use bpy 5.3.1 and the six pilot names')
    rows = {name: (folder, models[0], family) for name, folder, models, family, _ in learners(None, None)}
    clips = {}
    for name in names:
        print(name, flush=True)
        clips['animation.companions_strike.'+name] = bake(load(*rows[name]))
    text = json.dumps(dict(format_version='1.8.0', animations=clips), separators=(',', ':'))
    (ART/'companions_strike.animation.json').write_text(text+'\n')


if __name__ == '__main__':
    main(sys.argv[1:])
