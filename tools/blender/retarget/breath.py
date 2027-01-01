"""Bake one mouth discharge across the requested rigs. Requires bpy 5.3.1."""
import argparse
import copy
import io
import json
import math
import re
import subprocess
import sys
import tempfile
import zipfile
from pathlib import Path
from unittest.mock import patch

from bite import (ART, BASE, FPS, JAR, PROBLEMS, Pokemon, Vector, bpy, compact, curve,
                  first, fold, learners, links, load as load_standard, passes, prepare, solve, spin, thin)


def load(folder, model, family):
    """Recover valid geometry that the standard idle and trunk lookup cannot load."""
    try:
        return load_standard(folder, model, family)
    except (ValueError, KeyError) as error:
        if str(error) not in ("no idle clip", "unresolved trunk", "'root'"):
            raise

    from anatomy import Rig
    stem = folder.split("_", 1)[1]
    geometry = f"{BASE}models/{folder}/{model}.geo.json"
    animation = f"{BASE}animations/{folder}/{model}.animation.json"
    textures = f"assets/cobblemon/textures/pokemon/{folder}/"
    # Present one idle to Pokemon without editing the source JAR. Some forms
    # use the base animation namespace. An empty idle means the bind pose.
    pack = io.BytesIO()
    with zipfile.ZipFile(JAR) as jar, zipfile.ZipFile(pack, "w") as out:
        source = animation if animation in jar.namelist() else f"{BASE}animations/{folder}/{stem}.animation.json"
        animations = json.loads(jar.read(source))["animations"]
        idle = next((v.get("bones", {}) for key in ("ground_idle", "water_idle", "air_idle", "battle_idle")
                     for k, v in animations.items() if k.endswith("."+key)), {})
        texture = next((textures+n+".png" for n in (model, stem) if textures+n+".png" in jar.namelist()), None)
        if not texture:
            texture = next(n for n in jar.namelist() if n.startswith(textures) and n.endswith(".png")
                           and not re.search("shiny|alpha|emissive", n))
        out.writestr(geometry, jar.read(geometry))
        out.writestr(textures+model+".png", jar.read(texture))
        out.writestr(animation, json.dumps({"animations": {f"animation.{model}.rest": {"bones": idle}}}))
    actor = Pokemon(pack, folder, idle="rest", model=model, texture=model)
    if "root" in actor.bones:
        # Free the name reserved by the Blender scene for the actual model bone.
        actor.scene.objects["root"].name = "scene_origin"
        actor.bones["root"].name = "root"
    if "bodies" in actor.bones and "body" not in actor.bones:
        # Normalize the group parent for the solver. Only its children move.
        actor.bones = {("body" if n == "bodies" else n): obj for n, obj in actor.bones.items()}
        actor.bones["body"].name = "body"
        actor.rest["body"] = actor.rest.pop("bodies")
        actor.idle["body"] = actor.idle.pop("bodies", {})
        actor.group = True
    return Rig(fold(actor), family)


MOVES = set("""
    growl flamethrower mysticalfire aurorabeam sing watergun hydropump bubble bubblebeam ember
    dragonbreath dragonrage fireblast firespin flameburst pyroball acid acidspray sludge sludgebomb
    mudbomb poisongas smokescreen powdersnow blizzard sonicboom stringshot supersonic disarmingvoice
    frostbreath icywind icebeam hyperbeam
""".split())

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
    if getattr(rig.p, "group", False):
        # Parallel torsos share the beat, with each head aiming independently.
        turns = {n: spin((chest, 0, 0)) for n in rig.still if n.startswith("torso_")}
        for n in rig.still:
            if re.fullmatch(r"head\d*", n):
                turns[n] = spin((aim-chest, 0, 0))
        return turns, {rig.body: Vector()}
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
    if not rig.chains["head"] and "torso" not in rig.roles:
        hip *= 1.8
    if rig.locked:
        # Keep short legs connected while the upper body delivers the shot.
        drive *= .38
        hip *= .55
        lift *= .55
    hip *= .55 if rig.feet else 1
    if rig.fixed_hips:
        hip = drive = lift = 0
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
    if rig.fixed_hips or getattr(rig.p, "group", False):
        return
    if rig.locked:
        # Single-bone legs and overlapping toe chains cannot bend to reach.
        # Counter-rotate the entire support in its parent's rest frame.
        state = rig.solve(turns, moves)
        for root in rig.supports:
            parent = rig.parent(root)
            turns[root] = rig.base[parent][0] @ state[parent][0].inverted()
            moves[root] = rig.base[root][1]-state[root][1]
        return
    rig.reach(turns, moves, 1.)
    state = rig.solve(turns, moves)
    for tip, chain, _, _ in rig.stand:
        moves[chain[0]] = rig.base[tip][1]-state[tip][1]


def ground_plates(rig):
    """A flat patch of ground modeled under a standing body, wider than its feet, belongs to the floor."""
    if not rig.feet:
        return []
    spans = {}
    for obj in rig.p.scene.objects:
        # Count hidden patches too. Another variant may show them.
        if obj.type == "MESH" and obj.parent.name in rig.base:
            turn, at = rig.base[obj.parent.name]
            spans.setdefault(obj.parent.name, []).extend(at+turn @ Vector(v.co)/16 for v in obj.data.vertices)
    feet = [v for bone, v, _ in rig.points(rig.base) if set(rig.path(bone)) & set(rig.feet)]
    parents = {rig.parent(n) for n in rig.still}
    return [n for n, points in spans.items()
            if n not in parents and rig.body in rig.path(n)[1:]
            and max(v.z for v in points) < rig.floor+1/4
            and all(min(v[i] for v in points) < min(v[i] for v in feet) and
                    max(v[i] for v in points) > max(v[i] for v in feet) for i in (0, 1))]


def rest_plates(rig, turns, moves):
    """Cancel everything that the parents pass on to the ground."""
    if not rig.ground:
        return
    for name in rig.ground:
        turns.pop(name, None)
        moves.pop(name, None)
    state = rig.solve(turns, moves)
    for name in rig.ground:
        parent = rig.parent(name)
        turns[name] = rig.base[parent][0] @ state[parent][0].inverted()
        moves[name] = rig.base[name][1]-state[name][1]


def fit(rig, tick, tracks):
    turns, moves = action(rig, tick, tracks)
    step(rig, turns, moves)
    rest_plates(rig, turns, moves)
    sink = rig.errors(rig.solve(turns, moves)).y*rig.height
    if sink > .005 and not rig.fixed_hips and not getattr(rig.p, "group", False):
        moves[rig.body].z += sink
        for root in rig.supports:
            moves[root].z -= sink
        rest_plates(rig, turns, moves)
    return turns, moves


def setup(rig):
    rig.ground = ground_plates(rig)
    # A quadruped may have four actual legs and empty arm locators.
    arms = first(rig, r"arm_(left|right)")
    visible = {n for bone, _ in rig.boxes for n in rig.path(bone)}
    if rig.family == "quadruped" and set(arms)-visible:
        with patch.object(rig, "family", "biped"):
            prepare(rig)
    else:
        prepare(rig)
    # Plant the whole paw rather than rolling the paw around a single toe.
    rig.stand = [(chain[-1], chain[:-1], goal, level) if len(chain) > 1 and "toe" in tip and "paw" in chain[-1]
                 else (tip, chain, goal, level) for tip, chain, goal, level in rig.stand]
    rig.plants = rig.stand
    if not rig.chains["tail"] and "tail_1" in rig.still:
        rig.roles["tail"] = "tail_1"
        rig.chains["tail"] = links(rig, "tail")
    rig.limbs += first(rig, r"fin_(left|right)")
    if "neck2" in rig.path(rig.roles.get("head", rig.body)) and "neck2" not in rig.chains["neck"]:
        rig.chains["neck"].append("neck2")


def bake(rig, hold, locked=False, precise=False, fixed_hips=False):
    rig.fixed_hips = fixed_hips
    # The exporter visits every keyed control, including those from a failed fit.
    rig.p.keys.clear()
    rig.locked = locked
    if fixed_hips or getattr(rig.p, "group", False):
        rig.plants = []
    elif locked:
        roots = {n for n in rig.feet if rig.body in rig.path(n)[1:]}
        rig.supports = {n for n in roots if not roots.intersection(rig.path(n)[1:])}
        rig.plants = []
    else:
        rig.supports = {chain[0] for _, chain, _, _ in rig.stand}
    tracks = performance(hold)
    end = FIRE+hold+RECOVERY

    # Scope the shared Blender baker's callbacks to this clip.
    def pose(body, tick, *args, **kwargs):
        return fit(body, tick, tracks)

    with patch.object(solve, "TICKS", end), patch.object(solve, "action", pose):
        raw, _ = solve.bake(rig, 0)
    # A rest angle outside Blender's principal range can otherwise unwind
    # through a full turn between the final two keys.
    for tracks in raw["bones"].values():
        for angles in tracks.get("rotation", {}).values():
            for i, angle in enumerate(angles):
                if abs(angle) > 180:
                    angles[i] = math.remainder(angle, 360)
    clip = compact(raw)
    if rig.mouth:
        name, shift = rig.mouth
        reveal = {str(t/FPS): [0, 0, -max(.18, shift)*amount] for t, amount in
                  [(0, 0), (.8*FIRE, 0), (.9*FIRE, 1), (FIRE+hold, 1), (FIRE+hold+4, 0), (end, 0)]}
        clip["bones"][name] = {"position": thin(reveal, .001)}
    # At a singular rest orientation a small wing flare can become a half
    # turn in Euler space. Let that limb follow the chest without a flare.
    for name in rig.limbs:
        if extreme(clip["bones"].get(name, {})):
            clip["bones"].pop(name)
    # The edge of a wide patch of ground magnifies every rounding error in its parents.
    return clip if precise or rig.ground else shrink(clip)


def extreme(tracks):
    return any(abs(x) > 85 for v in tracks.get("rotation", {}).values() for x in v)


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


def shrink(clip):
    """Keep the pack small. Check the resulting linear interpolation on the rig."""
    def rounded(value, digits):
        number = round(float(value), digits)
        return int(number) if number.is_integer() else number

    bones = {}
    for name, tracks in clip["bones"].items():
        small = {}
        for kind, channel in tracks.items():
            rotation = kind == "rotation"
            slack = 1.35 if rotation else (.001 if "mouth" in name else .13)
            keys = thin(channel, slack)
            if len(keys) > 2:
                small[kind] = {t: [rounded(x, 1 if rotation else 2) for x in v] for t, v in keys.items()}
        if small:
            bones[name] = small
    return dict(clip, bones=bones)


def shared_stance(base, forms, clip):
    """Fit mismatched leg chains without transferring one form's foot IK to another."""
    rigs = [base, *forms.values()]
    legs = {bone for rig in rigs for root in rig.feet for bone in rig.still if root in rig.path(bone)}
    # If torso rotation drives a long tail or hanging tongue into the floor,
    # transfer the forward impulse to the chest or muzzle instead.
    attempts = [(x, x, False) for x in (1., .75, .5, .3)]
    attempts += [(back, forward, True) for forward in (.75, .5, .25, .1)
                 for back in (.5, .25, .1) if back <= forward]
    for effort, forward, reach in attempts:
        candidate = copy.deepcopy(clip)
        bones = candidate["bones"]
        for bone in legs | {base.body}:
            bones.pop(bone, None)
        if reach:
            for limb in base.limbs:
                bones.pop(limb, None)
        for bone, tracks in bones.items():
            scale = effort
            if bone in base.jaws:
                scale = .5 if reach else 1.
            elif "mouth" in bone or (reach and bone != base.roles.get("torso")):
                scale = 1.
            for channel in tracks.values():
                for t, v in channel.items():
                    # Preserve the forward pitch when only the backswing is constrained.
                    gain = forward if reach and bone == base.roles.get("torso") and v[0] > 0 else scale
                    channel[t] = [round(x*gain, 2) for x in v]
        if reach:
            # Never carry a planted foot along with a translating chest.
            joint = next((base.roles[k] for k in ("torso", "neck", "head") if k in base.roles
                          and all(base.roles[k] in r.still and all(base.roles[k] not in r.path(root)
                                  for root in r.feet) for r in rigs)), None)
            if not joint or not clip["bones"].get(base.body, {}).get("position"):
                continue
            frame = base.base[base.parent(joint)][0].inverted()
            travel = {}
            for stamp, vector in clip["bones"][base.body]["position"].items():
                parent = base.parent(base.body)
                delta = base.base[parent][0] @ Vector((vector[0], -vector[1], vector[2]))
                local = frame @ Vector((0, .65*delta.y, .55*abs(delta.y)))
                travel[stamp] = [round(local.x, 3), round(-local.y, 3), round(local.z, 3)]
            bones.setdefault(joint, {})["position"] = travel
        if not any(r.feet for r in rigs):
            # The lowest link in a coil can change with the segment count.
            bounds = {}
            for tick in range(round(clip["animation_length"]*FPS)+1):
                time = tick/FPS
                rise = max(r.errors(r.playback(bones, time)).y*r.height for r in rigs)
                parent = base.parent(base.body)
                offset = base.base[parent][0].inverted() @ Vector((0, 0, 16*rise))
                bounds[str(time)] = [offset.x, -offset.y, offset.z]
            bones[base.body] = {"position": thin(bounds, .02)}
        if bones and all(passes(check(r, candidate)) for r in rigs):
            return candidate, {"back": effort, "forward": forward, "reach": reach}
    return None, None


def fit_forms(row, clip, result):
    """Use the largest shared motion that passes on the base and loadable forms."""
    name, folder, models, family, _ = row
    if len(models) == 1:
        return name, clip, result
    forms, skipped = {}, {}
    for model in models[1:]:
        try:
            rig = load(folder, model, family)
            setup(rig)
            # Loading the next model clears the Blender scene. Cache its hierarchy.
            rig.parent = {bone: rig.parent(bone) for bone in rig.still}.__getitem__
            forms[model] = rig
        except PROBLEMS as error:
            skipped[model] = str(error)
    result["skipped"] = skipped
    issues = [model for model, form in forms.items() if not passes(check(form, clip))]
    result["contact"] = issues
    if not issues:
        return name, clip, result
    # Keep the jaw, hidden mouth and head articulation at full strength.
    # Avoid flattening the common model's performance for a different skeleton.
    base = load(folder, models[0], family)
    setup(base)
    face = set(base.jaws + base.chains["head"])
    if base.mouth:
        face.add(base.mouth[0])
    for gain in (.85, .7, .55):
        candidate = copy.deepcopy(clip)
        for bone, tracks in candidate["bones"].items():
            if bone in face:
                continue
            for keys in tracks.values():
                for t, value in keys.items():
                    keys[t] = [round(x*gain, 2) if x else 0 for x in value]
        metrics = check(base, candidate)
        if passes(metrics) and all(passes(check(form, candidate)) for form in forms.values()):
            return name, candidate, dict(result, **metrics, contact=[], gain=gain)
    candidate, effort = shared_stance(base, forms, clip)
    if candidate:
        return name, candidate, dict(result, **check(base, candidate), contact=[], stance=effort)
    return name, clip, result


def build(task):
    row, hold = task
    name, folder, models, family, _ = row
    try:
        rig = load(folder, models[0], family)
        setup(rig)
        # Long tails amplify small quantization errors. Keep more keys if necessary.
        for locked, precise, fixed in ((False, False, False), (True, False, False),
                                       (True, True, False), (True, True, True)):
            clip = bake(rig, hold, locked, precise, fixed)
            result = check(rig, clip)
            stable = not any(extreme(t) for t in clip["bones"].values())
            result.update(locked=locked, precise=precise, stable=stable, fixed_hips=fixed)
            if passes(result) and stable and result["jump"] < .35*rig.height and clip["bones"]:
                return fit_forms(row, clip, result)
        return name, None, result
    except PROBLEMS as error:
        return name, None, {"error": f"{type(error).__name__}: {error}"}


def generate(rows, hold, jobs):
    """Run each Blender worker in a clean interpreter with its own scene."""
    if jobs == 1:
        return [build((row, hold)) for row in rows]
    with tempfile.TemporaryDirectory() as folder:
        parts = [Path(folder)/f"{i}.json" for i in range(min(jobs, len(rows)))]
        for i, path in enumerate(parts):
            path.write_text(json.dumps(rows[i::len(parts)]))
        workers = [subprocess.Popen([sys.executable, __file__, "--part", path, "--hold", str(hold)])
                   for path in parts]
        statuses = [worker.wait() for worker in workers]
        if any(statuses):
            raise RuntimeError("A Blender worker failed")
        results = {item[0]: item for path in parts for item in json.loads(path.with_suffix(".out").read_text())}
        return [results[row[0]] for row in rows]


def main():
    if sys.argv[1:2] == ["--preview"]:
        import preview
        with patch.object(preview, "load", load), patch.object(sys, "argv", [sys.argv[0], *sys.argv[2:]]):
            preview.main()
        return
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("species", nargs="*", help="preview a subset in build/ without replacing the pack")
    parser.add_argument("--hold", type=int, default=HOLD, help="ticks from discharge to closing")
    parser.add_argument("--jobs", type=int, default=4)
    parser.add_argument("--part", type=Path, help=argparse.SUPPRESS)
    args = parser.parse_args()
    if args.hold < 7 or args.jobs < 1 or bpy.app.version != (5, 3, 1):
        parser.error("Use bpy 5.3.1, a positive job count and a hold of at least seven ticks")
    if args.part:
        rows = json.loads(args.part.read_text())
        results = []
        for row in rows:
            results.append(build((row, args.hold)))
            print(row[0], flush=True)
        args.part.with_suffix(".out").write_text(json.dumps(results))
        return
    wanted = set(args.species)
    rows = [r for r in learners(MOVES, "special") if not wanted or r[0] in wanted]
    missing = wanted.difference(r[0] for r in rows)
    if not rows or missing:
        parser.error(f"Unresolved rigs: {sorted(missing)}")
    clips, report = {}, {}
    for name, clip, result in generate(rows, args.hold, args.jobs):
        report[name] = result
        print("OK" if clip else "LEFT OUT", name, result, flush=True)
        if clip:
            clips["animation.companions_breath."+name] = clip
    out = Path("build")
    out.mkdir(exist_ok=True)
    (out/"breath-report.json").write_text(json.dumps(report, indent=1))
    lines = ",\n".join(json.dumps(k)+":"+json.dumps(v, separators=(",", ":"), allow_nan=False) for k, v in clips.items())
    text = '{"format_version":"1.8.0","animations":{\n'+lines+'\n}}\n'
    if not clips or len(text) >= 4_000_000:
        raise ValueError(f"Invalid pack size: {len(clips)} clips in {len(text)} bytes")
    target = out if wanted or args.hold != HOLD else ART
    (target/"companions_breath.animation.json").write_text(text)
    print(len(clips), "of", len(rows), "species,", len(text), "bytes")


if __name__ == "__main__":
    main()
