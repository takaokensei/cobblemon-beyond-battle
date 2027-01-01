"""Bake one asymmetric strike on physical learners with bpy 5.3.1."""
import json
import re
import sys
import zipfile
from io import BytesIO
from pathlib import Path
from unittest.mock import patch

from bite import (ART, BASE, FPS, JAR, PROBLEMS, Pokemon, Vector, bpy, compact, curve, fold,
                  learners, load, passes, prepare, solve, spin)
from mathutils import Quaternion

MOVES = set("firepunch icepunch thunderpunch scratch dragonclaw shadowclaw drainpunch pound bulletpunch closecombat".split())
HIT = 24
END = HIT + 20


def pulse(t, start, peak, release, end):
    return curve(((0, 0), (start, 0), (peak, 1), (release, 1), (end, 0)), t)


def setup(rig):
    prepare(rig)
    # Some foot paths include the model root above the leg assembly.
    rig.stand = [(tip, [n for n in chain if rig.parent(n)], delta, level)
                 for tip, chain, delta, level in rig.stand]
    # Prefer arms to decorative wings and ignore claws on hind feet.
    rig.weapons = []
    for pattern in (r'arm(1|_upper|_top)?_right1?|right_(upper_)?arm1?|mandible_arm_right',
                    r'leg_front_right|front_leg_right',
                    r'wing(_ground|_air|_upper|_closed|_open)?_right(1|_main|_open|_closed)?|right_wing',
                    r'pincer_right|hand_right1?|right_hand|claws?_right|arm'):
        roots = {n for n in rig.still if re.fullmatch(pattern, n)
                 and not any('back_leg' in a or 'foot' in a for a in rig.path(n))}
        rig.weapons = [n for n in rig.still if n in roots and not roots.intersection(rig.path(n)[1:])]
        if rig.weapons:
            break
    # Prefer a separate arm or pincer over a walking leg. A front toe
    # on a bird is still part of the foot, so keep it planted.
    paw = next((chain[0] for tip, chain, _, _ in rig.stand if chain and 'right' in tip
                and ('front' in chain[0] or chain[0].startswith('arm'))), None)
    rig.paw = None
    if paw and (not rig.weapons or paw in rig.weapons or 'wing' in rig.weapons[0]):
        rig.paw = paw
        rig.weapons = [paw]
    rig.stand = [p for p in rig.stand if not any(n in p[1] for n in rig.weapons)]
    rig.plants = rig.stand

    # Hand locators define reach without depending on a particular elbow count.
    rig.strikers = {}
    for shoulder in rig.weapons:
        tip = next((n for n in rig.still if shoulder in rig.path(n) and
                    re.fullmatch(r'locator_hand_primary[0-9]*|front_paw_right', n)), None)
        if not tip:
            # Prefer a wrist or paw to an arbitrary finger when the locator is missing.
            ends = [n for n in rig.still if shoulder in rig.path(n)[1:] and
                    re.search('hand|paw|foot|arm|elbow|wing|leg_front', n)]
            tip = max(ends, key=lambda n: (rig.base[n][1]-rig.base[shoulder][1]).length, default=None)
        if tip:
            path = rig.path(tip)
            rig.strikers[shoulder] = path[:path.index(shoulder)+1][::-1]
    if rig.coils and 'head' in rig.roles:
        rig.chains['neck'] = [n for n in reversed(rig.path(rig.roles['head'])) if n.startswith('neck')]


def extend(rig, turns, moves, shoulder, amount):
    """Straighten the striking chain in world space after the torso has rotated."""
    chain = rig.strikers.get(shoulder, [])
    # Key even the quiet ticks. Otherwise Blender holds the first and last
    # elbow rotations outside the extension window.
    for joint in chain[:-1]:
        turns.setdefault(joint, spin((0, 0, 0)))
    if amount <= 0:
        return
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
    punch = pulse(t, h-(5 if rig.stance == 'tight' else 2.5), h, h, h+8)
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
    if rig.stance != 'normal':
        # Short legs need the shoulders to do more of the work.
        moves[rig.body] *= .25 if rig.stance == 'tight' else .45
        twist_gain = .25 if rig.stance == 'tight' else .5
        turns[rig.body] = Quaternion().slerp(turns[rig.body].to_quaternion(), twist_gain).to_matrix()
    rig.plants = step(rig, t, scale)
    rig.reach(turns, moves, 1.)
    return turns, moves


def fit(rig, t, scale, **_):
    turns, moves = action(rig, t, scale)
    _, sink, _ = rig.errors(rig.solve(turns, moves))
    if sink > 1e-6:
        moves[rig.body].z += sink*rig.height
        rig.reach(turns, moves, 1.)
        if rig.stance != 'normal':
            _, residual, _ = rig.errors(rig.solve(turns, moves))
            moves[rig.body].z += max(0., residual*rig.height-.035)
    # Leave clearance between sampled poses as a long floating limb uncoils.
    if rig.stance == 'tight' and not rig.stand:
        moves[rig.body].z += .04*pulse(t, HIT-7, HIT-4, HIT, HIT+6)
    return turns, moves


def unwind(rig, clip):
    """Keep equivalent XYZ Euler keys close to both idle endpoints."""
    for name, tracks in clip['bones'].items():
        keys = list(tracks.get('rotation', {}).values())
        rest_y = rig.still[name][2][1]

        def alternate(key, previous):
            x, y, z = key
            other = (x+180, 180-2*rest_y-y, z+180)
            choices = [[round(b+(a-b+180)%360-180, 2) for a, b in zip(v, previous)]
                       for v in (key, other)]
            return min(choices, key=lambda v: sum((a-b)**2 for a, b in zip(v, previous)))

        for last, key in zip(keys, keys[1:]):
            if any(abs(a-b) > 130 for a, b in zip(key, last)):
                key[:] = alternate(key, last)
        if keys and any(keys[-1]):
            # The forward path crossed a pole. Trace back from idle and
            # switch representations where the angular change is smallest.
            back = [[0., 0., 0.]]
            for key in reversed(keys[1:-1]):
                back.append(alternate(key, back[-1]))
            back.reverse()
            split = min(range(len(back)), key=lambda i: max(abs(a-b) for a, b in zip(keys[i], back[i])))
            for key, value in zip(keys[split+1:], back[split:]):
                key[:] = value
    return clip


def check(rig, clip, scale):
    worst = dict.fromkeys(('miss', 'sink', 'overlap', 'jump'), 0.)
    # Prefer the grounded hand when the model contains both wing poses.
    tip = next((path[-1] for root, path in rig.strikers.items() if '_air' not in root),
               next(iter(rig.weapons), rig.roles.get('head', rig.body)))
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
    worst['turn'] = max_turn(clip)
    worst['rest'] = all(not any(keys['0.0'] + keys[str(END/FPS)])
                        for tracks in clip['bones'].values() for keys in tracks.values())
    return worst


def max_turn(clip):
    # Reject a spin across an Euler pole even if the limb returns to rest.
    largest = 0.
    for tracks in clip['bones'].values():
        keys = list(tracks.get('rotation', {}).items())
        for (a, u), (b, v) in zip(keys, keys[1:]):
            angle = max(abs(x-y) for x, y in zip(u, v))
            largest = max(largest, angle / ((float(b)-float(a))*FPS))
    return largest


def accepted(found):
    return passes(found) and found['peak'] == HIT and found['rest'] and found['turn'] <= 130


def bake(rig):
    setup(rig)
    with patch.object(solve, 'TICKS', END), patch.object(solve, 'action', fit):
        for rig.stance, scale in (('normal', 1.), ('normal', .85), ('normal', .7), ('normal', .55),
                                  ('braced', .7), ('braced', .55), ('tight', .7), ('tight', .55)):
            clip = compact(unwind(rig, solve.bake(rig, scale)[0]))
            found = check(rig, clip, scale)
            found.update(scale=scale, stance=rig.stance, weapons=rig.weapons)
            if accepted(found):
                break
    return clip, found


def load_form(folder, model, family):
    """Read explicit empty idles and model files keyed by the base species."""
    try:
        return load(folder, model, family)
    except ValueError as exc:
        if str(exc) != 'no idle clip':
            raise

    # Keep the original geometry, texture and idle data. Normalize only
    # the two keys expected by Pokemon, in memory and before folding.
    from anatomy import Rig
    stem = folder.split('_', 1)[1]
    source = f'{BASE}animations/{folder}/{model}.animation.json'
    geo = f'{BASE}models/{folder}/{model}.geo.json'
    textures = f'assets/cobblemon/textures/pokemon/{folder}/'
    data = BytesIO()
    with zipfile.ZipFile(JAR) as jar, zipfile.ZipFile(data, 'w') as pack:
        clips = json.loads(jar.read(source))['animations']
        idle = next((clips[f'animation.{prefix}.ground_idle'] for prefix in (model, stem)
                     if f'animation.{prefix}.ground_idle' in clips), None)
        if idle is None:
            raise ValueError('no ground idle')
        key = f'animation.{model}.ground_idle'
        pack.writestr(source, json.dumps({'animations': {key: {'bones': idle.get('bones', {})}}}))
        pack.writestr(geo, jar.read(geo))
        texture = next(t for t in (model, stem) if textures+t+'.png' in jar.namelist())
        pack.writestr(textures+texture+'.png', jar.read(textures+texture+'.png'))
    return Rig(fold(Pokemon(data, folder, model=model, texture=texture)), family)


def snapshot(folder, model, family):
    rig = load_form(folder, model, family)
    setup(rig)
    # Loading the next Blender scene destroys the previous parent objects.
    rig.parent = {n: rig.parent(n) for n in rig.still}.__getitem__
    return rig


def shared_poses(clip, rigs):
    """Try the same weapon on the joints that exist in every model."""
    source = rigs[0]
    common = set.intersection(*(set(r.still) for r in rigs))
    bones = {n: tracks for n, tracks in clip['bones'].items() if n in common}
    for root in source.weapons:
        if root in common:
            continue
        # A wrist can be the first shared joint on a shorter arm.
        joint = next((n for n in source.strikers.get(root, [])
                      if n in common and 'hand' in n and not n.startswith('locator')), None)
        if not joint:
            return
        bones[joint] = clip['bones'][root]

    limbs = {n for n in bones if any(w in source.path(n) for w in source.weapons)}
    if any(r.weapons and not any(w in r.path(n) for w in r.weapons for n in limbs) for r in rigs):
        return
    if bones != clip['bones']:
        yield dict(clip, bones=bones), 1.

    # A long object held in a wing can sweep below the floor during wind-up.
    high = dict(bones)
    for wing in source.weapons:
        if 'wing' in wing and wing in bones:
            rotation = {}
            for t, (x, y, z) in bones[wing]['rotation'].items():
                cock = pulse(float(t)*FPS, 3, HIT-7, HIT-3, HIT)
                rotation[t] = [round(x+90*cock, 3), y, z]
            high[wing] = dict(bones[wing], rotation=rotation)
    if high != bones:
        yield dict(clip, bones=high), 1.

    # A longer hand can overshoot a tick early. Keep the shoulder drive
    # and reduce wrist rotation before trying a shorter step.
    wrists = {n for n in limbs if 'hand' in n and n not in source.weapons}
    for gain, wrist in ((1., .55), (.85, 1.), (.7, 1.), (.55, 1.), (.4, 1.)):
        if wrist != 1. and not wrists:
            continue
        pose = {}
        for name, tracks in bones.items():
            weight = 1. if name in limbs else gain
            if name in wrists:
                weight = wrist
            pose[name] = {kind: {t: [round(x*weight, 3) for x in key] for t, key in channel.items()}
                          for kind, channel in tracks.items()}
        yield dict(clip, bones=pose), gain


def fit_forms(folder, models, family, clip, found):
    """Keep one species key. Never trade a passing model for a different one."""
    rigs, errors = {}, {}
    for model in models:
        try:
            rigs[model] = snapshot(folder, model, family)
        except PROBLEMS as exc:
            errors[model] = dict(ok=False, error=str(exc))
    scale = found['scale']

    def measure(candidate, gain):
        results = dict(errors)
        for model, rig in rigs.items():
            metrics = check(rig, candidate, scale*gain)
            metrics['missing'] = sorted(candidate['bones'].keys()-rig.still.keys())
            metrics['ok'] = accepted(metrics) and not metrics['missing']
            results[model] = metrics
        return results

    results = measure(clip, 1.)
    if not errors and not all(v['ok'] for v in results.values()):
        for candidate, gain in shared_poses(clip, list(rigs.values())):
            trial = measure(candidate, gain)
            if all(v['ok'] for v in trial.values()):
                clip, results = candidate, trial
                found = dict(found, **results[models[0]], step_gain=gain)
                break
    return clip, dict(found, forms=results)


def build(row):
    _, folder, models, family, _ = row
    rig = load(folder, models[0], family)
    clip, found = bake(rig)
    if len(models) > 1 and accepted(found):
        return fit_forms(folder, models, family, clip, found)
    return clip, found


def main(names):
    if bpy.app.version != (5, 3, 1):
        sys.exit('Use bpy 5.3.1')
    rows = learners(MOVES, 'physical') if not names else learners(None, None)
    clips, report = {}, {}
    for row in rows:
        name = row[0]
        if names and name not in names:
            continue
        try:
            clip, found = build(row)
            if accepted(found):
                clips['animation.companions_strike.'+name] = clip
        except PROBLEMS as exc:
            found = dict(error=str(exc))
        report[name] = found
        print(name, found, flush=True)
    if names and len(clips) != len(set(names)):
        sys.exit('Incomplete selection')
    write(clips, report)


def write(clips, report):
    text = json.dumps(dict(format_version='1.8.0', animations=clips), separators=(',', ':'), allow_nan=False)+'\n'
    if len(text.encode()) >= 4_000_000:
        sys.exit('Strike clips exceed size budget')
    Path('build').mkdir(exist_ok=True)
    Path('build/strike-report.json').write_text(json.dumps(report, indent=2))
    (ART/'companions_strike.animation.json').write_text(text)
    print(len(clips), 'of', len(report), 'species')


if __name__ == '__main__':
    main(sys.argv[1:])
