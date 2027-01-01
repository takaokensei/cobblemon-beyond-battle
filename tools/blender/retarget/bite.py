"""One bite, solved on any rig. Run with bpy 5.3.1 to rebuild companions_bite.animation.json.

The curves below are the whole performance. Ticks give the time, body heights give the distance, and x pitches up.
anatomy.Rig finds the trunk, head, tail and feet of each species. The list comes from Cobblemon's own data, so nothing
here is made for one Pokémon.
"""
import json
import math
import re
import subprocess
import sys
import tempfile
import zipfile
from pathlib import Path

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE.parent))
from pokemon import bpy, FPS, Pokemon
from charge_rig import fold, smooth, spin
from cohort import ART, BASE, JAR
from mathutils import Vector
import solve

HIT, END = 21, 42
PARTS = 4
# The same eight as AttackMotion.bites. Their timelines all connect on HIT.
MOVES = set("bite crunch firefang icefang thunderfang poisonfang hyperfang superfang".split())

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


def split_feet(rig):
    """Some rigs hang both legs from one bone, which anatomy.Rig takes for a single foot. Find them side by side."""
    if rig.swims or rig.feet and not any(re.search("leg|feet", k) and not re.search("left|right", k) for k in rig.feet):
        return
    found = {}
    for bone, v, local in rig.points(rig.base):
        chain = [n for n in rig.path(bone) if re.search("leg|foot|paw|toe", n) and re.search("left|right", n)]
        while chain and re.search(r"legs|feet", chain[-1]):
            chain.pop()
        if chain and (chain[-1] not in found or v.z < found[chain[-1]][1].z):
            found[chain[-1]] = bone, v, local
    low = min((v.z for _, v, _ in found.values()), default=0)
    found = {k: f for k, f in found.items() if f[1].z < low+.06*rig.height}
    if len(found) < 2:
        return
    rig.feet = found
    rig.plants = []
    for top, (tip, _, _) in found.items():
        names = rig.path(tip)
        chain = names[1:names.index(top)+1]
        if chain:
            rig.plants.append((tip, chain[::-1], (0, 0, 0), True))
    rig.pairs = [(a, b) for a in rig.roles.values() for b in rig.feet
                 if a != b and a != rig.parent(b) and b != rig.parent(a)]
    rig.rest_overlap = rig.overlap(rig.base)


def face(rig):
    """A head can carry a suffix, or hang from a neck that has no links to it."""
    if "head" not in rig.roles:
        name = next((n for n in rig.still if re.fullmatch(r"head_(ai|top|angle|connection)|face", n) and rig.body in rig.path(n)), None)
        if name:
            rig.roles["head"] = name


def open_mouth(rig):
    """Many models keep an open mouth hidden just behind the face. Find it and how far it has to come forward."""
    if rig.jaws:
        return None
    boxes = {}
    for n, corners in rig.boxes:
        rot, at = rig.base[n]
        axes = list(zip(*(at+rot @ c for c in corners)))
        boxes.setdefault(n, []).append([(min(a), max(a)) for a in axes])
    for name in ("mouth_open_wide", "mouth_open", "mouth_open_angry", "mouth_open_happy", "mouth_big"):
        for (x0, x1), (_, front), (z0, z1) in boxes.get(name, ())[:1]:
            x, z = (x0+x1)/2, (z0+z1)/2
            # Hidden faces of the same mouth and the eyes do not count as the surface.
            ahead = [b[1][1] for n, all_ in boxes.items() for b in all_
                     if b[0][0] <= x <= b[0][1] and b[2][0] <= z <= b[2][1] and abs(b[1][1]-front) < 1/16
                     and not re.search("open|ditto|tongue", n)]
            shift = (max(ahead, default=front)-front)*16+.06
            if 0 < shift < .8:
                return name, round(shift, 3)
    return None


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
    rig.swims = rig.family in ("floating", "serpentine")
    face(rig)
    split_feet(rig)
    front_feet(rig)
    real_feet(rig)
    rig.size = min(rig.height, 2.2)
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
    # Short legs take short steps.
    legs = [sum((rig.base[a][1]-rig.base[b][1]).length for a, b in zip(chain, [*chain[1:], tip]))
            for tip, chain, _, _ in rig.plants]
    rig.stride = min(rig.size, 1.6*min(legs)) if legs else rig.size
    rig.mouth = open_mouth(rig)
    # A body without a neck has to say it all with the trunk.
    rig.trunk = (.8 if len(rig.feet) > 2 else 1) * (1 if {"neck", "torso"} & rig.roles.keys() else 1.8)
    # The nose of a long body would swing too far.
    points = [v for _, v, _ in rig.points(rig.base)]
    rig.trunk *= min(1, 1.1*rig.size/max(.01, max(v.y for v in points)-rig.base[rig.body][1].y))


def steps(rig, t, scale):
    plants = []
    for tip, chain, _, level in rig.stand:
        ahead, up = (LEAD, LEAD_UP) if tip in rig.lead else (TRAIL, TRAIL_UP)
        place = Vector((0, curve(ahead, t), curve(up, t)))*rig.stride*scale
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
    for scale in (1., .88, .76, .62, .48):
        rise = 0.
        for _ in range(3):
            turns, moves = bite(rig, t, scale, rise)
            miss, sink, overlap = faults(rig, rig.solve(turns, moves))
            # Lifting can pull a short leg off its step, so every height competes.
            loss = rig.pride*(1-scale)**2 + .06*(scale-previous)**2 + 4*max(0, miss-.03)**2 + 4*sink**2 + 6*overlap**2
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
    solve.TICKS = END
    solve.action = lambda rig, t, *_args, **_named: bite(rig, t)
    solve.corrected = fitted
    clip, least = solve.bake(rig, 0, True)
    clip = compact(clip)
    if rig.mouth:
        name, shift = rig.mouth
        clip["bones"][name] = {"position": {"0.0": [0, 0, 0], "0.8": [0, 0, 0], "0.825": [0, 0, -shift],
                                            "1.025": [0, 0, -shift], "1.05": [0, 0, 0], "2.1": [0, 0, 0]}}
    return clip, least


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


def learners(wanted=MOVES, clip="physical"):
    """Species that learn one of the moves, can appear in the game and have no clip of that kind of their own.

    Without `wanted` every species counts, and without `clip` the ones with their own clip stay."""
    shapes = {n: f.stem for f in (ART.parents[3]/"data/companions/companions/motion").glob("*.txt")
              for n in f.read_text().split()}
    with zipfile.ZipFile(JAR) as jar:
        files = jar.namelist()
        folders = {}
        for f in files:
            found = re.fullmatch(re.escape(BASE)+r"models/(\d+_\w+)/(\w+)\.geo\.json", f)
            if found:
                folders.setdefault(int(found[1].split("_")[0]), {}).setdefault(found[1], []).append(found[2])
        for f in sorted(files):
            if not re.fullmatch(r"data/cobblemon/species/.*\.json", f):
                continue
            data = json.loads(jar.read(f))
            number = data["nationalPokedexNumber"]
            known = {m.split(":")[-1] for m in data.get("moves", [])}
            moves = sorted(known if wanted is None else wanted & known)
            if not (data.get("implemented") and moves and number in folders):
                continue
            name = re.sub("[^a-z0-9]", "", data["name"].lower())
            posers = "".join(jar.read(x).decode() for x in files if x.startswith(f"{BASE}posers/{number:04d}_"))
            clips = "".join(jar.read(x).decode() for x in files if x.startswith(f"{BASE}animations/{number:04d}_"))
            if clip and (f'"{clip}"' in posers or f'"animation.{name}.{clip}"' in clips):
                continue
            for folder, models in folders[number].items():
                stem = folder.split("_", 1)[1]
                # The common form comes first, and the others play its clip.
                usual = [stem, *(stem+"_"+x for x in ("male", "midday", "amped", "redstripe", "four", "two_segment"))]
                models.sort(key=lambda m: (usual.index(m) if m in usual else len(usual), m))
                yield name, folder, models, shapes.get(name, "biped"), moves
                break


def load(folder, model, family):
    from anatomy import Rig
    stem = folder.split("_", 1)[1]
    with zipfile.ZipFile(JAR) as jar:
        path = f"{BASE}animations/{folder}/{model}.animation.json"
        if path not in jar.namelist():
            path = f"{BASE}animations/{folder}/{stem}.animation.json"
        # The fit does not look at the texture, but the loader needs one.
        images = [f for f in jar.namelist() if re.fullmatch(f"assets/cobblemon/textures/pokemon/{folder}/[^/]+[.]png", f)]
        names = [Path(f).stem for f in images]
        plain = [n for n in names if not re.search("alpha|shiny|female|emissive", n)] or names
        texture = next((n for n in (model, stem) if n in names), plain[0])
        prefix = f"animation.{path.split('/')[-1].split('.')[0]}."
        clips = [k.removeprefix(prefix) for k, v in json.loads(jar.read(path))["animations"].items() if k.startswith(prefix) and v.get("bones")]
    usual = "ground_idle", "water_idle", "air_idle", "battle_idle"
    idle = next((k for k in usual if k in clips), None) or next((k for k in clips if "idle" in k), None) \
        or next((k for k in clips if k.startswith("blink")), None)  # Starts in the rest pose, like a poser without a clip.
    if not idle:
        raise ValueError("no idle clip")
    try:
        actor = Pokemon(JAR, folder, idle=idle, model=model, texture=texture)
    except KeyError:
        actor = Pokemon(JAR, folder, idle=idle, model=model, texture=plain[0])
    return Rig(fold(actor), family)


PROBLEMS = ValueError, KeyError, IndexError, StopIteration, ZeroDivisionError


def passes(found):
    """A foot may go one pixel of the model into the ground."""
    return all(math.isfinite(found[k]) for k in ("miss", "sink", "overlap", "jump")) and found["sink"] <= 1/16 and found["miss"] <= .15


def build(row):
    """The clip of the common model, and how well it sits on the other ones."""
    name, folder, models, family, _ = row
    best = rig = None
    # Ask for the full performance first, and for less only if the feet or the floor say no.
    for pride in (.3, .08, .02, .002):
        try:
            if rig is None or models[1:]:  # Loading a form clears the scene.
                rig = load(folder, models[0], family)
                prepare(rig)
            rig.pride = pride
            clip, least = bake(rig)
            found = dict(check(rig, clip), least=least, pride=pride, family=family, jaws=len(rig.jaws), mouth=bool(rig.mouth),
                         head="head" in rig.roles, feet=len(rig.feet), bones=len(clip["bones"]), others={})
        except PROBLEMS as e:
            return name, None, {"error": f"{type(e).__name__}: {e}"}
        for model in models[1:]:
            try:
                form = load(folder, model, family)
                prepare(form)
                found["others"][model] = dict(check(form, clip), known=sum(n in form.still for n in clip["bones"]))
            except PROBLEMS as e:
                found["others"][model] = {"error": f"{type(e).__name__}: {e}"}
        # Forms share the clip, so their feet count too, but only among clips that suit the common model.
        rank = not passes(found), round(sum(
            max(0, o["sink"]-1/16)+max(0, o["miss"]-.15) for o in found["others"].values() if "error" not in o), 3)
        if best is None or rank < best[0]:
            best = rank, clip, found
        if not any(rank):
            break
    return name, best[1], best[2]


def main():
    if bpy.app.version != (5, 3, 1):
        sys.exit("Expected bpy 5.3.1")
    rows = list(learners())
    if sys.argv[1:2] == ["--part"]:
        part, out = int(sys.argv[2]), Path(sys.argv[3])
        out.write_text(json.dumps([build(row) for row in rows[part::PARTS]]))
        return
    only = set(sys.argv[1:])
    if only:
        done = [build(row) for row in rows if row[0] in only]
    else:
        # Blender keeps global state, so each part gets its own process.
        with tempfile.TemporaryDirectory() as folder:
            outs = [Path(folder)/f"{i}.json" for i in range(PARTS)]
            jobs = [subprocess.Popen([sys.executable, __file__, "--part", str(i), out]) for i, out in enumerate(outs)]
            if any([job.wait() for job in jobs]):
                sys.exit("One part failed")
            done = [x for out in outs for x in json.loads(out.read_text())]
        order = [row[0] for row in rows]
        done.sort(key=lambda x: order.index(x[0]))
    clips, report = {}, {}
    for name, clip, found in done:
        good = clip is not None and passes(found)
        print("" if good else "LEFT OUT", name, found, flush=True)
        report[name] = found
        if good:
            clips["animation.companions_bite."+name] = clip
    if only:
        return
    lines = ",\n".join(json.dumps(k)+":"+json.dumps(v, separators=(",", ":")) for k, v in clips.items())
    text = '{"format_version":"1.8.0","animations":{\n'+lines+"\n}}\n"
    (ART/"companions_bite.animation.json").write_text(text)
    known = {name: " ".join(moves) for name, *_, moves in rows if "animation.companions_bite."+name in clips}
    (ART.parents[6]/"wiki/src/data/bites.json").write_text(json.dumps(known, indent=1)+"\n")
    print(len(clips), "of", len(rows), "species,", len(text)//1024, "KB")
    Path("build").mkdir(exist_ok=True)
    Path("build/bite-report.json").write_text(json.dumps(report, indent=1))


if __name__ == "__main__":
    main()
