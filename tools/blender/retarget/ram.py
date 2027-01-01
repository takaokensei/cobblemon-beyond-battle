"""One ram, solved on any rig. Run with bpy 5.3.1 to rebuild companions_ram.animation.json.

The whole body is the weapon: gather low with weight back on the hind legs, drive explosively forward into a head,
shoulder or chest impact on HIT (tick 24 / 1.2 s), recoil off the blow and settle cleanly to rest.
Change HIT to re-bake other impact times; every curve before HIT scales with it.
"""
import json
import subprocess
import sys
import tempfile
from pathlib import Path

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))
sys.path.insert(0, str(HERE.parent))

from bite import (
    ART,
    FPS,
    PARTS,
    PROBLEMS,
    Vector,
    bpy,
    compact,
    curve,
    learners,
    load,
    passes,
    prepare,
    solve,
    spin,
)

# Impact tick (24 = 1.20 s at 20 FPS). Pre-hit keys scale with HIT so other timings can be re-baked cleanly.
HIT = 24
END = HIT + 22
MOVES = set(
    "suckerpunch pursuit frustration horndrill tackle flamecharge flamewheel "
    "aerialace quickattack playrough return hornattack".split()
)
STAGE1 = ("mightyena", "feraligatr", "aerodactyl", "seviper", "sharpedo", "snorlax")


def _pre(u):
    return u * HIT


def _post(d):
    return HIT + d


# Whole-body translation (in body heights): deep gather back and low, explosive drive to HIT, brief crunch, recoil, settle.
DRIVE = (
    (0, 0.0),
    (_pre(0.32), -0.10),
    (_pre(0.68), -0.22),
    (_pre(0.84), 0.14),
    (HIT, 0.44),
    (_post(2.5), 0.40),
    (_post(7.0), 0.06),
    (_post(13.0), -0.03),
    (END, 0.0),
)
LIFT = (
    (0, 0.0),
    (_pre(0.34), -0.08),
    (_pre(0.68), -0.14),
    (_pre(0.84), -0.05),
    (HIT, -0.08),
    (_post(2.5), -0.10),
    (_post(7.0), 0.03),
    (_post(13.0), -0.02),
    (END, 0.0),
)

# Trunk pitch (+x pitches up, -x pitches forward/down into the ram).
PITCH = (
    (0, 0.0),
    (_pre(0.34), 6.0),
    (_pre(0.68), 11.0),
    (_pre(0.84), -14.0),
    (HIT, -24.0),
    (_post(2.5), -20.0),
    (_post(7.5), 14.0),
    (_post(14.0), -3.0),
    (END, 0.0),
)
# Extra torso pitch to arch back in gather and fold hard into the blow.
TORSO_PITCH = (
    (0, 0.0),
    (_pre(0.35), 5.0),
    (_pre(0.68), 10.0),
    (_pre(0.85), -10.0),
    (HIT, -18.0),
    (_post(2.5), -15.0),
    (_post(7.5), 12.0),
    (_post(14.0), -2.0),
    (END, 0.0),
)
# Shoulder/chest yaw for upright/biped chargers (+z winds left shoulder back, -z drives left shoulder forward).
SHOULDER = (
    (0, 0.0),
    (_pre(0.34), 10.0),
    (_pre(0.68), 22.0),
    (_pre(0.85), -12.0),
    (HIT, -28.0),
    (_post(2.5), -24.0),
    (_post(8.0), 10.0),
    (_post(14.0), -2.0),
    (END, 0.0),
)
# Subtle body roll into the charging shoulder or torpedo surge.
ROLL = (
    (0, 0.0),
    (_pre(0.68), 7.0),
    (_pre(0.85), -6.0),
    (HIT, -12.0),
    (_post(2.5), -10.0),
    (_post(8.0), 6.0),
    (END, 0.0),
)

# Neck and head: draw back in gather, lower into a battering ram on HIT, kick back on recoil.
NECK = (
    (0, 0.0),
    (_pre(0.35), 8.0),
    (_pre(0.68), 14.0),
    (_pre(0.85), -10.0),
    (HIT, -22.0),
    (_post(2.5), -16.0),
    (_post(7.5), 15.0),
    (_post(14.0), -3.0),
    (END, 0.0),
)
HEAD = (
    (0, 0.0),
    (_pre(0.35), -6.0),
    (_pre(0.68), -14.0),
    (_pre(0.85), -10.0),
    (HIT, -16.0),
    (_post(2.5), -6.0),
    (_post(7.5), 18.0),
    (_post(14.0), -4.0),
    (END, 0.0),
)
TAIL = (
    (0, 0.0),
    (_pre(0.35), -12.0),
    (_pre(0.68), -20.0),
    (_pre(0.85), 16.0),
    (HIT, 28.0),
    (_post(3.0), 22.0),
    (_post(8.5), -16.0),
    (_post(15.0), 4.0),
    (END, 0.0),
)

# Limbs (arms/wings): load wide back in gather, tuck/sweep sharp back during charge, flare forward to brake on recoil.
LIMB = (
    (0, 0.0),
    (_pre(0.35), 0.55),
    (_pre(0.68), 1.0),
    (_pre(0.85), -0.6),
    (HIT, -1.0),
    (_post(2.5), -0.85),
    (_post(7.5), 0.7),
    (_post(14.0), -0.15),
    (END, 0.0),
)
# Serpentine S-coil factor: tight coil in gather, straighten like a spear into HIT, recoil ripple.
COIL = (
    (0, 0.0),
    (_pre(0.35), 0.6),
    (_pre(0.68), 1.25),
    (_pre(0.86), 0.15),
    (HIT, -0.25),
    (_post(3.0), 0.45),
    (_post(9.0), -0.35),
    (_post(15.0), 0.12),
    (END, 0.0),
)

# Footwork: leading feet step forward to catch the charge on HIT; hind/trailing feet stay anchored to push off,
# then follow slightly behind and reset cleanly during recoil.
LEAD = (
    (0, 0.0),
    (_pre(0.72), 0.0),
    (HIT, 0.36),
    (_post(5.0), 0.34),
    (_post(13.0), 0.0),
    (END, 0.0),
)
LEAD_UP = (
    (0, 0.0),
    (_pre(0.72), 0.0),
    (_pre(0.86), 0.13),
    (HIT, 0.0),
    (_post(5.0), 0.0),
    (_post(9.0), 0.07),
    (_post(13.0), 0.0),
    (END, 0.0),
)
TRAIL = (
    (0, 0.0),
    (_pre(0.82), 0.0),
    (_post(2.0), 0.16),
    (_post(7.0), 0.16),
    (_post(15.0), 0.0),
    (END, 0.0),
)
TRAIL_UP = (
    (0, 0.0),
    (_pre(0.82), 0.0),
    (_pre(0.95), 0.06),
    (_post(2.0), 0.0),
    (_post(7.0), 0.0),
    (_post(11.0), 0.05),
    (_post(15.0), 0.0),
    (END, 0.0),
)


def late(t, lag):
    """Delay the middle of a curve while keeping start and end anchored at rest."""
    return max(0.0, t - lag) * END / (END - lag)


def prepare_ram(rig):
    """Derive generic body traits from rig anatomy without naming any species."""
    prepare(rig)
    rig.has_wings = any("wing" in n for n in rig.limbs)
    rig.is_quad = len(rig.stand) > 2
    rig.is_flyer = rig.family == "flying" or rig.has_wings
    rig.is_biped = len(rig.stand) == 2 and not rig.is_flyer
    rig.is_serpent = rig.family == "serpentine" and bool(rig.coils)
    rig.is_floater = rig.swims and not rig.is_serpent


def steps(rig, t, scale):
    plants = []
    # Flyers and quadrupeds drive strongly; short-legged bipeds stay within stride.
    step_gain = 1.0 if rig.is_quad else 0.9
    for tip, chain, _, level in rig.stand:
        ahead, up = (LEAD, LEAD_UP) if tip in rig.lead else (TRAIL, TRAIL_UP)
        place = Vector((0, curve(ahead, t) * step_gain, curve(up, t))) * rig.stride * scale
        plants.append((tip, chain, place, level))
    return plants


def ram(rig, t, scale=1.0, rise=0.0):
    pitch = curve(PITCH, t)
    torso_pitch = curve(TORSO_PITCH, t)
    shoulder = curve(SHOULDER, t)
    roll = curve(ROLL, t)

    # Bipeds lead with a shoulder/chest ram; quadrupeds, flyers and floaters drive straighter with head/chest.
    yaw_body = shoulder * (0.55 if rig.is_biped else 0.0)
    roll_body = roll * (0.75 if rig.is_biped else (0.65 if rig.is_floater else 0.25))
    pitch_gain = rig.trunk * (0.85 if rig.is_quad else 1.0)
    turns = {rig.body: spin((pitch * pitch_gain, roll_body, yaw_body), scale)}

    if "torso" in rig.roles:
        torso_yaw = shoulder * (0.75 if rig.is_biped else 0.0)
        torso_roll = roll * (0.45 if rig.is_biped else 0.15)
        turns[rig.roles["torso"]] = spin((torso_pitch * 0.75, torso_roll, torso_yaw), scale)

    # Head counter-yaws slightly on a shoulder ram so the Pokémon keeps eyes on target while leading with its shoulder.
    head_counter = -shoulder * 0.45 if rig.is_biped else 0.0
    for role, keys, lag, each, yaw_val in (
        ("neck", NECK, 0.5, 0.5, head_counter * 0.35),
        ("head", HEAD, 0.8, 0.4, head_counter * 0.65),
        ("tail", TAIL, 1.5, 1.0, -yaw_body * 0.6),
    ):
        chain = rig.chains[role]
        for i, n in enumerate(chain):
            at = late(t, lag + i * each)
            # Quadrupeds drop neck/head lower into a charging battering-ram line.
            role_gain = 1.15 if (rig.is_quad and role in ("neck", "head")) else 1.0
            turns[n] = spin(
                (curve(keys, at) * role_gain, 0.0, yaw_val * (1.0 if role != "tail" else 1.2)),
                scale / len(chain) ** 0.7,
            )

    # Serpentine bodies coil into an S-spring during gather and snap straight like a spear into HIT.
    for i, n in enumerate(rig.coils):
        at = late(t, i * 0.45)
        amp = 22.0 * (1.0 - 0.35 * (i / max(1, len(rig.coils))))
        turns[n] = spin((curve(PITCH, at) * 0.18, 0.0, (-1) ** i * amp * curve(COIL, at)), scale)

    # Wings sweep hard back like a diving falcon on charge; arms draw back to expose chest/shoulder and flare on recoil.
    limb_v = curve(LIMB, t)
    for n in rig.limbs:
        side = -1 if "left" in n else 1
        if "wing" in n:
            turns[n] = spin((-14.0 * limb_v, side * 38.0 * limb_v, side * 24.0 * limb_v), scale)
        else:
            # Leading arm tucks tightly across/back on impact; trailing arm sweeps back for momentum.
            lead_arm = -1 if "left" in n else 1
            turns[n] = spin((32.0 * limb_v, side * 22.0 * limb_v, (side * 18.0 + lead_arm * 8.0) * limb_v), scale)

    # Swimmers, serpents and flyers have no ground stride limit and travel further on the charge.
    far = 1.45 if (rig.swims or rig.is_flyer) else (1.15 if rig.is_quad else 0.92)
    lift_gain = 0.65 if rig.swims else 1.0
    # Short-legged bipeds translate proportionally to stride so feet stay planted without extreme lean.
    travel = rig.size if (rig.swims or rig.is_flyer) else min(rig.size, max(rig.stride * 1.45, 0.55 * rig.size))
    moves = {
        rig.body: Vector((0.0, curve(DRIVE, t) * far * travel, curve(LIFT, t) * lift_gain * rig.size)) * scale
        + Vector((0.0, 0.0, rise))
    }

    rig.plants = steps(rig, t, scale)
    rig.reach(turns, moves, 1.0)
    return turns, moves


def faults(rig, state):
    """How far each foot is from its planned step, floor penetration, and part overlap, in body heights."""
    miss = max(((state[tip][1] - rig.base[tip][1] - place).length for tip, _, place, _ in rig.plants), default=0.0)
    _, sink, overlap = rig.errors(state)
    return miss / rig.height, sink, overlap


def fitted(rig, t, _gain, previous, _response):
    """Keep feet on their steps and body above the floor, reducing scale only where geometry demands it."""
    best = None
    for scale in (1.0, 0.88, 0.76, 0.62, 0.48):
        rise = 0.0
        for _ in range(3):
            turns, moves = ram(rig, t, scale, rise)
            miss, sink, overlap = faults(rig, rig.solve(turns, moves))
            loss = (
                rig.pride * (1.0 - scale) ** 2
                + 0.06 * (scale - previous) ** 2
                + 4.0 * max(0.0, miss - 0.03) ** 2
                + 4.0 * sink ** 2
                + 6.0 * overlap ** 2
            )
            if best is None or loss < best[0]:
                best = loss, turns, moves, scale
            if sink < 0.01:
                break
            rise += sink * rig.height
    return best[1:]


def bake(rig):
    solve.TICKS = END
    solve.action = lambda r, t, *_args, **_named: ram(r, t)
    solve.corrected = fitted
    clip, least = solve.bake(rig, 0, True)
    return compact(clip), least


def check(rig, clip):
    """Read the exported clip back, including half-ticks between keys."""
    worst = [0.0, 0.0, 0.0]
    jump, before = 0.0, None
    for i in range(2 * END + 1):
        rig.plants = steps(rig, i / 2, 1.0)
        state = rig.playback(clip["bones"], i / 2 / FPS)
        worst = [max(a, b) for a, b in zip(worst, faults(rig, state))]
        head = state[rig.roles.get("head", rig.body)][1].copy()
        if before is not None:
            jump = max(jump, (head - before).length / rig.height)
        before = head
    return dict(zip(("miss", "sink", "overlap"), (round(x, 3) for x in worst)), jump=round(jump, 3))


def build(row):
    """Bake the common model clip and evaluate any alternate forms."""
    name, folder, models, family, _ = row
    best = rig = None
    for pride in (0.3, 0.08, 0.02, 0.002):
        try:
            if rig is None or models[1:]:
                rig = load(folder, models[0], family)
                prepare_ram(rig)
            rig.pride = pride
            clip, least = bake(rig)
            found = dict(
                check(rig, clip),
                least=round(least, 2),
                pride=pride,
                family=family,
                head="head" in rig.roles,
                feet=len(rig.stand),
                bones=len(clip["bones"]),
                others={},
            )
        except PROBLEMS as e:
            return name, None, {"error": f"{type(e).__name__}: {e}"}
        for model in models[1:]:
            try:
                form = load(folder, model, family)
                prepare_ram(form)
                found["others"][model] = dict(check(form, clip), known=sum(n in form.still for n in clip["bones"]))
            except PROBLEMS as e:
                found["others"][model] = {"error": f"{type(e).__name__}: {e}"}
        rank = (
            not passes(found),
            round(
                sum(
                    max(0.0, o["sink"] - 1 / 16) + max(0.0, o["miss"] - 0.15)
                    for o in found["others"].values()
                    if "error" not in o
                ),
                3,
            ),
        )
        if best is None or rank < best[0]:
            best = rank, clip, found
        if not any(rank):
            break
    return name, best[1], best[2]


def write_clips(clips, report):
    lines = ",\n".join(json.dumps(k) + ":" + json.dumps(v, separators=(",", ":")) for k, v in clips.items())
    text = '{"format_version":"1.8.0","animations":{\n' + lines + "\n}}\n"
    (ART / "companions_ram.animation.json").write_text(text)
    Path("build").mkdir(exist_ok=True)
    Path("build/ram-report.json").write_text(json.dumps(report, indent=1))
    return len(text)


def main():
    if bpy.app.version != (5, 3, 1):
        sys.exit("Expected bpy 5.3.1")
    args = sys.argv[1:]
    if args[:1] == ["--part"]:
        rows = list(learners(MOVES, "physical"))
        part, out = int(args[1]), Path(args[2])
        out.write_text(json.dumps([build(row) for row in rows[part::PARTS]]))
        return

    if args[:1] == ["--stage1"]:
        by_name = {row[0]: row for row in learners(None, None)}
        rows = [by_name[name] for name in STAGE1]
        done = [build(row) for row in rows]
        should_write = True
    elif args:
        should_write = "--write" in args
        only = [a for a in args if a != "--write"]
        by_name = {row[0]: row for row in learners(None, None)}
        rows = [by_name[name] for name in only]
        done = [build(row) for row in rows]
    else:
        rows = list(learners(MOVES, "physical"))
        with tempfile.TemporaryDirectory() as folder:
            outs = [Path(folder) / f"{i}.json" for i in range(PARTS)]
            jobs = [subprocess.Popen([sys.executable, __file__, "--part", str(i), out]) for i, out in enumerate(outs)]
            if any(job.wait() for job in jobs):
                sys.exit("One part failed")
            done = [x for out in outs for x in json.loads(out.read_text())]
        order = [row[0] for row in rows]
        done.sort(key=lambda x: order.index(x[0]))
        should_write = True

    clips, report = {}, {}
    for name, clip, found in done:
        good = clip is not None and passes(found)
        print("" if good else "LEFT OUT", name, found, flush=True)
        report[name] = found
        if good:
            clips["animation.companions_ram." + name] = clip

    if not should_write:
        return
    size = write_clips(clips, report)
    print(len(clips), "of", len(rows), "species,", size // 1024, "KB")


if __name__ == "__main__":
    main()
