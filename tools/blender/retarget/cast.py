"""Bake one gathering and opening gesture on the requested bodies with bpy 5.3.1."""
import io
import json
import re
import subprocess
import sys
import tempfile
import zipfile
from pathlib import Path

from bite import (ART, BASE, FPS, JAR, PROBLEMS, Pokemon, Vector, bpy, compact, curve, first,
                  fold, learners, links, load, passes, prepare, solve, spin, thin)
from anatomy import Rig

HIT = 24
END = HIT + 22
CLEAR = .16  # Share of the body height that the outline travels on release.
MOVES = set("""amnesia nastyplot shadowball cottonguard swordsdance kinesis protect doubleteam haze infestation
mist waterpulse thundershock scaryface lightscreen reflect psybeam thunder solarbeam hypnosis thunderwave toxic
dracometeor thunderbolt absorb confusion gigadrain hiddenpower megadrain psychic nightshade willowisp leer""".split())

# Time before release is a fraction of the wind-up. Recovery always takes the same time.
# Let the sternum rise under the tucked chin before the crown leads the opening.
LIFT = (0, 0), (.15, -.06), (.53, .74), (.84, .91), (1, 1), (1.25, .67), (1.66, -.08), (2, 0)
CHEST = (0, 0), (.16, 3), (.48, -7), (.84, -14), (1, 17), (1.25, 12), (1.68, -2), (2, 0)
BOW = (0, 0), (.16, 5), (.55, -27), (.86, -38), (1, 32), (1.25, 22), (1.7, -5), (2, 0)
# Legs fold while the power builds and straighten on release.
CROUCH = (0, 0), (.16, .01), (.53, -.055), (.86, -.085), (1, .012), (1.25, .006), (1.66, -.018), (2, 0)
# A smaller arc for bodies whose chin, belly or wings have no room for the full one.
CALM_CHEST = (0, 0), (.16, -3), (.48, 6), (.81, -6), (1, 12), (1.25, 8), (1.68, -1), (2, 0)
CALM_BOW = (0, 0), (.18, 3), (.55, -17), (.86, -24), (1, 16), (1.25, 9), (1.7, -3), (2, 0)
SPREAD = (0, 0), (.18, .08), (.53, -.84), (.86, -1), (1, 1), (1.26, .8), (1.75, -.06), (2, 0)


def phase(t, lag=0):
    # Carry the delay through release, then let even the tip settle by END.
    peak = HIT + lag
    if t <= peak:
        return max(0, t-lag)/HIT
    return 1 + (t-peak)/(END-peak)


def step(rig, turns, moves):
    """Keep the idle stance. Level the soles after bending the legs."""
    rig.reach(turns, moves, 1.)
    state = rig.solve(turns, moves)
    for tip, _, _, _ in rig.stand:
        moves[tip] = rig.base[tip][1] - state[tip][1]


def action(rig, t, gain, response=None):
    turns, moves = {}, {}
    chest_keys, bow_keys = (CALM_CHEST, CALM_BOW) if rig.calm else (CHEST, BOW)
    lift = curve(LIFT, phase(t))
    chest = curve(chest_keys, phase(t))
    if rig.group:
        # One planted stance per trunk. The same bow ripples through the formation.
        for i, torso in enumerate(rig.group):
            at = phase(t, .55*i)
            turns[torso] = spin((curve(chest_keys, at) + .46*curve(bow_keys, at), 0, 0), gain)
            for n in rig.still:
                if rig.parent(n) == torso and re.fullmatch(r"head\d*", n):
                    turns[n] = spin((.54*curve(bow_keys, at), 0, 0), gain)
        return turns, moves
    grounded = bool(rig.stand)
    if not rig.coils:
        turns[rig.body] = spin((chest*(.4*rig.give if grounded and rig.chains["head"] else .95), 0, 0), gain)
        moves[rig.body] = Vector((0, 0, curve(CROUCH, phase(t))*rig.stride*rig.give if grounded else .12*lift*rig.size))*gain
        if "torso" in rig.roles:
            turns[rig.roles["torso"]] = spin((.7*curve(chest_keys, phase(t, .35)), 0, 0), gain)

    for role, weight, delay in (("neck", .46, .3), ("head", .54, 0), ("tail", -.9, 2)):
        chain = rig.chains[role]
        for i, bone in enumerate(chain):
            at = phase(t, delay + .6*i)
            bend = weight*curve(bow_keys, at)
            if role == "head" and not rig.chains["neck"] and grounded:
                bend *= 1.55
            if role == "tail":
                bend -= chest*.65
            if rig.coils and role == "neck":
                bend = 12*curve(LIFT, at) + .62*curve(bow_keys, at)
            turns[bone] = spin((bend/len(chain), 0, 0), gain)
    for i, head in enumerate(rig.separate_heads):
        turns[head] = spin((.85*curve(bow_keys, phase(t, .35*i)), 0, 0), gain)
    for i, bone in enumerate(rig.coils):
        turns[bone] = spin((0, 0, (-1)**i*5*curve(SPREAD, phase(t, 1+i*.45))), gain)

    for bone in rig.limbs:
        side = -1 if "left" in bone else 1
        open_ = curve(SPREAD, phase(t, 1))
        close = max(0, -open_)
        if bone.startswith("arm"):
            angles = (42*close, -side*(68*max(0, open_)-6*close), side*(61*close + 18*max(0, open_)))
        elif bone.startswith("wing"):
            angles = (0, -side*(55*max(0, open_) + 9*close), -side*42*close)
        else:
            angles = (0, -side*19*open_, side*18*close)
        turns[bone] = spin(angles, gain)
        elbow = bone+"2"
        if elbow in rig.still and rig.parent(elbow) == bone:
            follow = curve(SPREAD, phase(t, 2.3))
            turns[elbow] = spin((0, -side*12*max(0, follow), -side*16*follow), gain)
    step(rig, turns, moves)
    return turns, moves


def fit(rig):
    # Empty arm pivots cannot support the forequarters. Let prepare use real feet only.
    family = rig.family
    if family == "quadruped":
        arms = first(rig, r"arm_(left|right)")
        if any(not any(arm in rig.path(n) for n, _ in rig.boxes) for arm in arms):
            rig.family = "biped"
    prepare(rig)
    rig.family = family
    rig.calm = False
    rig.give = 1.  # How much the hips take part. Stiff or short legs allow less.
    trunks = [n for n in rig.still if n.startswith("torso")
              and re.fullmatch(r"(body|baby)_?\d+", rig.parent(n) or "")]
    rig.group = trunks if len(trunks) > 1 else []
    heads = first(rig, r"head\d*")
    rig.separate_heads = heads if len(heads) > 1 else []
    # A root whose name contains "paw" is not a hip joint and has no parent frame.
    rig.plants = rig.stand = [plant for plant in rig.stand if rig.parent(plant[1][0])]
    rig.limbs += first(rig, r"(fin|wing_ground)_(left|right)")
    rig.limbs = [n for n in rig.limbs if all(any(rig.p.bones[b].scale) for b in rig.path(n))]
    if not rig.chains["tail"] and "tail_1" in rig.still:
        rig.roles["tail"] = "tail_1"
        rig.chains["tail"] = links(rig, "tail")


def bake(rig, gain):
    solve.TICKS = END
    solve.action = action
    clip, _ = solve.bake(rig, gain)
    clip = compact(clip)
    for tracks in clip["bones"].values():
        for kind, channel in tracks.items():
            keys = thin(channel, .65 if kind == "rotation" else .045)
            tracks[kind] = {t: [int(x) if x == int(x) else x for x in v] for t, v in keys.items()}
    return clip


def check(rig, clip):
    """Measure the exported soles and floor in blocks, including half ticks."""
    worst = dict(miss=0., sink=0., overlap=0., jump=0.)
    previous = None
    for i in range(2*END+1):
        state = rig.playback(clip["bones"], i/(2*FPS))
        for key, value in zip(("miss", "sink", "overlap"), rig.errors(state)):
            worst[key] = max(worst[key], value*rig.height)
        head = state[rig.roles.get("head", rig.body)][1]
        if previous is not None:
            worst["jump"] = max(worst["jump"], (head-previous).length)
        previous = head
    return worst


def reduce_pose(clip, gain, shallow=False):
    def scale(t, xyz):
        weight = gain
        if shallow:
            weight = .25 + .75*curve(((.88, 0), (1, 1)), phase(float(t)*FPS))
        return [round(v*weight, 3) if v else 0 for v in xyz]

    return dict(clip, bones={
        bone: {kind: {t: scale(t, xyz) for t, xyz in keys.items()} for kind, keys in tracks.items()}
        for bone, tracks in clip["bones"].items()})


def unstable(tracks):
    """Some idle Euler bases wrap by half a turn as soon as the bone moves."""
    keys = list(tracks.get("rotation", {}).values())
    return any(abs(x-y) > 90 for a, b in zip(keys, keys[1:]) for x, y in zip(a, b))


def safe_tracks(rig, clip):
    bones = clip["bones"]
    bad = {n for n, tracks in bones.items() if unstable(tracks)}
    if not bad:
        return clip
    # Keep both sides of a pair together. An unstable leg invalidates the hip correction too.
    support = {n for tip, chain, _, _ in rig.stand for n in [tip, *chain]}
    if support & bad:
        bad.update(support | {rig.body})
    bad.update(n.replace("right", "left") if "right" in n
               else n.replace("left", "right") for n in list(bad))
    return dict(clip, bones={n: tracks for n, tracks in bones.items() if n not in bad})


def anchored(rig, clip):
    """A long tail or low hands can pin the hips. Let the upper body lead instead."""
    fixed = {rig.body, *rig.chains["tail"]}
    for tip, chain, _, _ in rig.stand:
        fixed.update([tip, *chain])
    fixed.update(n for foot in rig.feet for n in rig.path(foot))
    return dict(clip, bones={n: v for n, v in clip["bones"].items() if n not in fixed})


def visible(clip):
    # A face plate can turn inside a round body without changing its outline.
    return any(abs(x) >= 6 for bone, tracks in clip["bones"].items() if bone != "face"
               for xyz in tracks.get("rotation", {}).values() for x in xyz)


def buoyant(rig, clip):
    """Support a swimming body at its lowest moving point without a large vertical leap."""
    from pokemon import WORLD, sample
    from motion import vector
    tracks = clip["bones"].get(rig.body, {})
    parent = rig.parent(rig.body)
    frame = rig.base[parent][0] if parent else WORLD.to_3x3()
    up = frame.inverted() @ Vector((0, 0, 16))
    keys = {}
    for tick in range(END+1):
        t = tick/FPS
        state = rig.playback(clip["bones"], t)
        depth = rig.floor - min(v.z for _, v, _ in rig.points(state))
        delta = min(.13*rig.size, max(0, depth)) if 0 < tick < END else 0
        local = rig.p._point(vector(tracks.get("position"), t, sample)) + up*delta
        keys[str(t)] = [local.x, -local.y, local.z]
    body = dict(tracks, position=thin(keys, .04))
    return dict(clip, bones={**clip["bones"], rig.body: body})


def upper_chain(rig):
    return set(rig.chains["head"] + rig.chains["neck"] + rig.separate_heads) - {"face"}


def variants(rig, original):
    """Prefer a full opening, then a fixed stance, before reducing the gesture."""
    original = safe_tracks(rig, original)
    candidates = [original]
    if rig.feet or rig.chains["tail"]:
        candidates.append(anchored(rig, original))
    for gain in (1., .78, .56, .4, .28):
        for index, candidate in enumerate(candidates):
            yield candidate, dict(gain=gain, anchored=bool(index))

    # Low appendages can pin the hips. First try the upper chain on its own,
    # then keep the planted chest and remove the sweeping appendages.
    upper = upper_chain(rig) or {rig.roles.get("torso", rig.body)}
    bow = dict(original, bones={n: v for n, v in original["bones"].items() if n in upper})
    core = {rig.body, rig.roles.get("torso"), *upper}
    core.update(n for tip, chain, _, _ in rig.stand for n in [tip, *chain])
    trunk = dict(original, bones={n: v for n, v in original["bones"].items() if n in core})
    for gain in (1., .78, .56):
        yield bow, dict(gain=gain, anchored=True, bow=True)
    for gain in (1., .78, .56):
        yield trunk, dict(gain=gain, trunk=True)

    # A low jaw may have room to rise but almost none to bow.
    for candidate in (bow, trunk):
        yield candidate, dict(gain=1., shallow=True)


def reading(rig, clip):
    """How much the outline changes from the gather to the release, as a share of the height."""
    gather, release = ([v for _, v, _ in rig.points(rig.playback(clip["bones"], t/FPS))] for t in (.85*HIT, HIT+1))
    return sum((a-b).length for a, b in zip(gather, release))/len(gather)/rig.height


def choose(rig, original):
    """Take the full performance if it fits. Otherwise take the fit that shows the most, not the first one."""
    best = None
    for candidate, settings in variants(rig, original):
        gain = settings["gain"]
        shallow = settings.get("shallow", False)
        clip = reduce_pose(candidate, gain, shallow) if gain != 1 or shallow else candidate
        if not visible(clip):
            continue
        found = check(rig, clip)
        if not rig.feet and found["sink"] > 1/16:
            clip = buoyant(rig, clip)
            found = check(rig, clip)
        if passes(found):
            seen = reading(rig, clip)
            if best is None or seen > best[0]:
                best = seen, clip, dict(found, reading=seen, **settings)
            if seen >= CLEAR:
                break
    if best:
        return best[1:]
    raise ValueError("no readable pose within floor and foot limits")


def load_cast(folder, model, family):
    """Use the common loader first. Keep the model's own rest pose when no idle exists."""
    try:
        return load(folder, model, family)
    except KeyError as exc:
        if exc.args == ("root",):
            # A real bone called root can shadow the Blender scene parent in Charge.parent.
            actor = Pokemon(JAR, folder, model=model, texture=model)
            actor.bones[next(iter(actor.bones))].parent.name = "scene_origin"
            actor.bones["root"].name = "root"
            return Rig(fold(actor), family)
        if ".animation.json" not in str(exc):
            raise
    except ValueError as exc:
        if str(exc) == "unresolved trunk":
            actor = Pokemon(JAR, folder, model=model, texture=folder.split("_", 1)[1])
            if "bodies" not in actor.bones:
                raise
            # Rig needs a singular trunk to resolve the hierarchy. This helper
            # pivot stays fixed and is never exported as an animation target.
            actor.bones["bodies"].name = "body"
            actor.bones = {("body" if n == "bodies" else n): bone for n, bone in actor.bones.items()}
            actor.rest["body"] = actor.rest.pop("bodies")
            actor.idle["body"] = actor.idle.pop("bodies", {})
            return Rig(fold(actor), family)
        if str(exc) != "no idle clip":
            raise

    # Pokemon expects an animation file even for an unposed rig. Supply an empty
    # channel map in memory, leaving the pinned archive and shared loader alone.
    rest = io.BytesIO()
    with zipfile.ZipFile(JAR) as source, zipfile.ZipFile(rest, "w") as pack:
        for key in (f"{BASE}models/{folder}/{model}.geo.json",
                    f"assets/cobblemon/textures/pokemon/{folder}/{model}.png"):
            pack.writestr(key, source.read(key))
        idle = {f"animation.{model}.ground_idle": {"bones": {}}}
        pack.writestr(f"{BASE}animations/{folder}/{model}.animation.json", json.dumps({"animations": idle}))
    return Rig(fold(Pokemon(rest, folder, model=model, texture=model)), family)


def build(row, calm=False):
    _, folder, models, family, _ = row
    rig = load_cast(folder, models[0], family)
    fit(rig)
    # Ask less of the hips before giving up on them.
    for give in (() if calm else (1., .5, .2) if rig.stand else (1.,)):
        rig.p.keys.clear()
        rig.give = give
        clip = safe_tracks(rig, bake(rig, 1.))
        found = check(rig, clip)
        seen = reading(rig, clip)
        if passes(found) and seen >= CLEAR:
            return rig, clip, dict(found, reading=seen, gain=1., give=give)
    options = []
    for smaller in (True,) if calm else (False, True):
        if smaller:
            rig.p.keys.clear()
            rig.calm = True
            clip = bake(rig, 1.)
        try:
            clip, report = choose(rig, clip)
        except ValueError as exc:
            problem = exc
            continue
        options.append((report["reading"], clip, dict(report, give=rig.give, calm=smaller)))
        if report["reading"] >= .5*CLEAR:
            break
    if not options:
        raise problem
    _, clip, report = max(options, key=lambda o: o[0])
    return rig, clip, report


def form_check(rig, clip):
    known = {n: tracks for n, tracks in clip["bones"].items() if n in rig.still}
    if not visible(dict(clip, bones=known)):
        return None
    result = check(rig, clip)
    return result if passes(result) else None


def share(row, clip, report):
    """Every form plays the common keys. Keep the strongest fit all can use."""
    name, folder, models, family, _ = row
    report["forms"] = {}
    for model in models[1:]:
        form = load_cast(folder, model, family)
        fit(form)
        result = form_check(form, clip)
        if result is None:
            break
        report["forms"][model] = result
    else:
        return name, clip, report

    # Try smaller arcs, then keep only the shared upper chain. Loading a model
    # clears Blender's scene, so test the remaining options together per form.
    rig = load_cast(folder, models[0], family)
    fit(rig)
    upper = upper_chain(rig)
    bow = dict(clip, bones={n: v for n, v in clip["bones"].items() if n in upper})
    options = [(reduce_pose(base, gain), {}) for base in (clip, bow) for gain in (1., .78, .56, .4, .28)]
    for model in models:
        if model != models[0]:
            rig = load_cast(folder, model, family)
            fit(rig)
        kept = []
        for test, scores in options:
            result = form_check(rig, test)
            if result is not None:
                scores[model] = result
                kept.append((test, scores))
        if not kept:
            raise ValueError(f"no shared pose within limits for {model}")
        options = kept
    best, scores = options[0]
    main = scores.pop(models[0])
    rig = load_cast(folder, models[0], family)
    fit(rig)
    return name, best, dict(main, reading=reading(rig, best), forms=scores, refitted=True)


def evaluate(row):
    try:
        _, clip, report = build(row)
        try:
            return share(row, clip, report)
        except ValueError:
            # Some forms only have room for the smaller arc.
            _, clip, report = build(row, calm=True)
            return share(row, clip, report)
    except PROBLEMS as exc:
        return row[0], None, {"error": f"{type(exc).__name__}: {exc}"}


def batch(rows):
    # Isolate Blender state in four processes. Send the learner list only once.
    with tempfile.TemporaryDirectory() as tmp:
        parts = [Path(tmp)/str(i) for i in range(4)]
        for i, path in enumerate(parts):
            path.write_text(json.dumps(rows[i::len(parts)]))
        jobs = [subprocess.Popen([sys.executable, __file__, "--part", path]) for path in parts]
        if any([job.wait() for job in jobs]):
            sys.exit("A cast worker failed")
        results = {n: (clip, report) for path in parts for n, clip, report in json.loads(path.read_text())}
        return [(row[0], *results[row[0]]) for row in rows]


def export(results, output):
    lines, reports = [], {}
    for name, clip, report in results:
        reports[name] = report
        if clip is None:
            print("LEFT OUT", name, report["error"])
            continue
        lines.append(json.dumps("animation.companions_cast."+name)+":"+json.dumps(clip, separators=(",", ":"), allow_nan=False))
    data = '{"format_version":"1.8.0","animations":{\n'+",\n".join(lines)+"\n}}\n"
    if not lines or len(data.encode()) >= 4_000_000:
        sys.exit("Empty or oversized cast library")
    output.parent.mkdir(parents=True, exist_ok=True)
    output.write_text(data)
    print(len(lines), "of", len(results), "species,", len(data.encode()), "bytes")
    return reports


def main(args):
    if bpy.app.version != (5, 3, 1):
        sys.exit("Use bpy 5.3.1")
    if args[:1] == ["--part"]:
        path = Path(args[1])
        results = []
        for row in json.loads(path.read_text()):
            results.append(evaluate(row))
        path.write_text(json.dumps(results))
        return
    if args:
        rows = [r for r in learners(None, None) if r[0] in args]
        if len(rows) != len(args):
            sys.exit("Unknown or repeated preview body")
        reports = export(batch(rows), Path("build/companions_cast.animation.json"))
        Path("build/cast-sample.json").write_text(json.dumps(reports, indent=1)+"\n")
        return
    results = batch(list(learners(MOVES, "special")))
    reports = export(results, ART/"companions_cast.animation.json")
    Path("build").mkdir(exist_ok=True)
    Path("build/cast-report.json").write_text(json.dumps(reports, indent=1)+"\n")


if __name__ == "__main__":
    main(sys.argv[1:])
