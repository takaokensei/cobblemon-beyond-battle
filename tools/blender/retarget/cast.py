"""Bake one gathering and opening gesture on the requested bodies with bpy 5.3.1."""
import json
import sys

from bite import ART, FPS, Vector, bpy, compact, curve, first, learners, links, load, passes, prepare, solve, spin

HIT = 24
END = HIT + 22

# Time before release is a fraction of the wind-up. Recovery always takes the same time.
# Let the sternum rise under the tucked chin before the crown leads the opening.
LIFT = (0, 0), (.15, -.06), (.53, .74), (.84, .91), (1, 1), (1.25, .67), (1.66, -.08), (2, 0)
CHEST = (0, 0), (.16, -3), (.48, 6), (.81, -6), (1, 12), (1.25, 8), (1.68, -1), (2, 0)
BOW = (0, 0), (.18, 3), (.55, -17), (.86, -24), (1, 16), (1.25, 9), (1.7, -3), (2, 0)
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
    lift = curve(LIFT, phase(t))
    chest = curve(CHEST, phase(t))
    grounded = bool(rig.stand)
    if not rig.coils:
        turns[rig.body] = spin((chest*(.15 if grounded else .95), 0, 0), gain)
        moves[rig.body] = Vector((0, 0, lift*rig.size*(.012 if grounded else .12)))*gain
        if "torso" in rig.roles:
            turns[rig.roles["torso"]] = spin((.7*curve(CHEST, phase(t, .35)), 0, 0), gain)

    for role, weight, delay in (("neck", .46, .3), ("head", .54, 0), ("tail", -.7, 2)):
        chain = rig.chains[role]
        for i, bone in enumerate(chain):
            at = phase(t, delay + .6*i)
            bend = weight*curve(BOW, at)
            if role == "tail":
                bend -= chest*.65
            if rig.coils and role == "neck":
                bend = 12*curve(LIFT, at) + .62*curve(BOW, at)
            turns[bone] = spin((bend/len(chain), 0, 0), gain)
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
    prepare(rig)
    rig.limbs += first(rig, r"(fin|wing_ground)_(left|right)")
    rig.limbs = [n for n in rig.limbs if all(any(rig.p.bones[b].scale) for b in rig.path(n))]
    if not rig.chains["tail"] and "tail_1" in rig.still:
        rig.roles["tail"] = "tail_1"
        rig.chains["tail"] = links(rig, "tail")


def bake(rig, gain):
    solve.TICKS = END
    solve.action = action
    clip, _ = solve.bake(rig, gain)
    return compact(clip)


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


def main(names):
    if bpy.app.version != (5, 3, 1) or len(names) != 6 or len(set(names)) != 6:
        sys.exit("Use bpy 5.3.1 and supply the six stage-one bodies")
    clips = {}
    for name, folder, models, family, _ in learners(None, None):
        if name not in names:
            continue
        rig = load(folder, models[0], family)
        fit(rig)
        clip = bake(rig, 1.)
        found = check(rig, clip)
        print(name, passes(found), {k: round(v, 4) for k, v in found.items()}, flush=True)
        if not passes(found):
            sys.exit(f"Rejected {name}")
        clips["animation.companions_cast."+name] = clip
        if len(clips) == len(names):
            break
    if len(clips) != len(names):
        sys.exit("Incomplete cast")
    rows = [json.dumps(k)+":"+json.dumps(v, separators=(",", ":")) for k, v in clips.items()]
    (ART/"companions_cast.animation.json").write_text('{"format_version":"1.8.0","animations":{\n'+",\n".join(rows)+"\n}}\n")


if __name__ == "__main__":
    main(sys.argv[1:])
