"""Luxray Thunder Fang body clip. Run with bpy 5.3.1 and an optional preview directory."""
import json
import math
from pathlib import Path
import sys
from typing import NamedTuple

from luxray_hold import CLIP, model
from charge_rig import Charge, fold, spin
from pokemon import bpy, FPS, WORLD
from mathutils import Vector


# The unmodified ground idle extends 0.0016 blocks below the model origin.
GROUND = -.002


class Pose(NamedTuple):
    time: float
    forward: float
    lift: float
    hip: float
    chest: float
    neck: float
    head: float
    gape: float
    mane: float
    tail: tuple = ()
    front: tuple = ()
    rear: tuple = ()


# Angles are absolute deviations from idle except for the jaw and mane.
# Tail angles describe the silhouette from base to star. Paw angles are
# upper leg, lower leg and paw pitches relative to their idle parents.
POSES = (
    Pose(0, 0, 0, 0, 0, 0, 0, 0, 0),
    Pose(.35, -.158, -.065, -4, -16, -24, -7, 0, 10, (63, 41, 8, -21, -33, -13)),
    Pose(.65, -.211, -.116, -6, -21, -31, -11, 0, 15, (68, 45, 13, -15, -12, 14)),
    Pose(.75, -.07, -.066, 3, 10, 4, -7, 5, 18, (24, 23, 13, 6, 1, 23), (12, 55, -53)),
    Pose(.85, .015, .087, 9, 14, 0, -9, 30, 14, (-4, 5, -4, 4, 26, 35), (42, 23, -40), (-33, -5, 18)),
    Pose(.95, .035, .137, 8, 12, -8, 13, 60, 3, (26, 29, 8, -15, -28, -9), (-28, 10, -15), (15, 6, -20)),
    Pose(1.05, .145, .074, 5, 8, -33, -12, 0, 11, (-8, -14, -10, 2, 13, 31), (19, 13, -32), (-17, 5, 7)),
    Pose(1.25, -.073, -.042, -5, -22, -35, -20, 0, -15, (83, 98, 119, 144, 160, 188), (), (-40, -5, 28)),
    Pose(1.50, -.018, -.072, -4, -9, -9, -2, 0, 9, (35, 32, 24, 21, 1, -19)),
    Pose(2, 0, 0, 0, 0, 0, 0, 0, 0),
)


def solve(rig, pose):
    turns = {}
    moves = {"body": Vector((0, pose.forward, pose.lift))}

    def pitch(name, angle):
        turns[name] = spin((angle, 0, 0))

    pitch("hips", pose.hip)
    bend = pose.chest - pose.hip
    for prefix in ("", "f"):
        for i in (2, 3):
            pitch(f"{prefix}torso{i}", bend / 2)
    pitch("neck", pose.neck - pose.chest)
    pitch("head", pose.head - pose.neck)
    pitch("snout", pose.gape * .32)
    pitch("jaw", -pose.gape * .92)
    pitch("head_fluff_center", pose.mane)
    pitch("head_fluff_center2", pose.mane * .36)
    if pose.gape:
        moves["jaw"] = Vector((0, .00041 * pose.gape, -.0011 * pose.gape))

    previous = pose.hip
    for i, angle in enumerate(pose.tail):
        name = "tail" if i == 0 else f"tail{i+1}"
        segment = rig.base[f"tail{i+2}"][1] - rig.base[name][1]
        rest = math.degrees(math.atan2(segment.z, -segment.y))
        delta = rest - angle
        pitch(name, delta - previous)
        previous = delta

    if pose.tail:
        # The star is a flat plane. Twist it after compensating the chain pitch.
        turns["tail7"] = spin((-previous - 15, 0, 0)) @ spin((0, 0, -38))

    rig.plants = []
    flex = min(1, math.sqrt(max(0, -pose.lift / .04)))
    for side, sign in (("left", 1), ("right", -1)):
        turns["head_fluff_top_" + side] = spin((pose.mane, sign * pose.mane * .5, 0))
        pitch("head_fluff_bottom_" + side, pose.mane * .7)
        for end, angles in (("front", pose.front), ("back", pose.rear)):
            leg = f"leg_{end}_{side}"
            foot = f"foot_{end}_{side}"
            tip = foot if end == "front" else foot + "2"
            if angles:
                a, b, c = angles
                pitch(leg, a + sign * 5)
                pitch(leg + "2", b - sign * 3)
                pitch(tip, c)
            elif pose.time not in (0, 2):
                chain = [leg, leg + "2"]
                if end == "front":
                    pitch(leg, -35 * flex)
                    pitch(leg + "2", 68 * flex)
                else:
                    chain.append(foot)
                    pitch(leg, 15 * flex)
                    pitch(leg + "2", -28 * flex)
                    pitch(foot, 19 * flex)
                rig.plants.append((tip, chain, (0, 0, 0), True))
    for _ in range(4):
        rig.reach(turns, moves, 1)
    solved = rig.solve(turns, moves)
    for tip, chain, _, _ in rig.plants:
        miss = rig.base[tip][1] - solved[tip][1]
        # Close the solver's residual at the limb root, keeping the paw level.
        assert miss.length < .004, (pose.time, tip, miss.length)
        moves[chain[0]] = miss
    solved = rig.solve(turns, moves)
    for tip, _, _, _ in rig.plants:
        assert (rig.base[tip][1] - solved[tip][1]).length < 1e-5
    return solved


def between(a, b, t):
    """Let the hips lead, then the chest, head, mane and the tip of the tail."""
    u = (t - a.time) / (b.time - a.time)
    ease = u * u * (3 - 2 * u)

    def mix(x, y, lag):
        return x + (y - x) * (ease - lag * u * (1 - u))

    tail = ()
    if a.tail and b.tail:
        tail = tuple(mix(x, y, .38 + .1 * i) for i, (x, y) in enumerate(zip(a.tail, b.tail)))

    # The jaw stays wide until the final tick. Airborne legs interpolate
    # between their own keys. Only loaded limbs need a fresh solve each tick.
    air = (0, 0, 0)
    return Pose(t, mix(a.forward, b.forward, -.32), mix(a.lift, b.lift, -.32),
                mix(a.hip, b.hip, -.55), mix(a.chest, b.chest, -.15),
                mix(a.neck, b.neck, 0), mix(a.head, b.head, .18),
                mix(a.gape, b.gape, 1.4 if b.time == 1.05 else .1),
                mix(a.mane, b.mane, .4), tail,
                air if a.front or b.front else (), air if (a.rear or b.rear) and t < 1.40 else ())


def animate(rig):
    p = rig.p
    rig.memory = {}
    last = {}
    for f in range(round(p.seconds * FPS) + 1):
        t = f / FPS
        i = next(i for i, pose in enumerate(POSES) if pose.time >= t)
        key = POSES[i].time == t
        pose = POSES[i] if key else between(POSES[i - 1], POSES[i], t)
        solved = solve(rig, pose)
        for name, (rot, pos) in solved.items():
            if name not in ("body", "jaw", "hips", "neck", "head", "snout") and not name.startswith(
                    ("leg_", "foot_", "torso", "ftorso", "head_fluff", "tail", "fang_")):
                continue
            # Clear the ground as the trailing hocks fold under the hips.
            if name in ("leg_back_left", "leg_back_right") and t in (1.30, 1.35):
                parent = solved[rig.parent(name)][0]
                d = parent.inverted() @ Vector((0, 0, .55))
                p.key(name, t, move=(d.x, -d.y, d.z))
                continue
            if not key and ((name.startswith("tail") and not pose.tail) or
                            ("_front_" in name and pose.front) or
                            ("_back_" in name and pose.rear)):
                continue
            place, _, start, _ = rig.still[name]
            parent = rig.parent(name)
            frame, origin = solved[parent] if parent else (WORLD.to_3x3(), Vector())
            local = frame.inverted()
            euler = (local @ rot).to_euler("XYZ", last.get(name) or p._euler(start).to_euler())
            last[name] = euler
            angles = rig.follow(name, [math.degrees(v) - s for v, s in zip(euler, start)])
            d = local @ (pos - origin) * 16 - place
            scale = None
            if name == "jaw":
                scale = (1, 1 + pose.gape / 108, 1 + pose.gape / 75)
            elif name == "snout":
                scale = (1, 1, 1 + pose.gape / 115)
            elif name in ("fang_left", "fang_right"):
                scale = (1, 1 + pose.gape / 33, 1)
            p.key(name, t, turn=angles, move=(d.x, -d.y, d.z), scale=scale)
    for f in range(round(p.seconds * FPS) + 1):
        p.pose(f)
        bottom = min((o.matrix_world @ v.co).z for o in p.scene.objects
                     if o.type == "MESH" and o.parent for v in o.data.vertices)
        assert bottom >= GROUND, (f, bottom)
    return p


def export(p):
    clip = "animation.companions_luxray.thunderfang"
    p.write(CLIP, clip)
    # The exporter's usual per-channel tolerance compounds along planted
    # limbs. Keep the solver's tick samples on their full parent chains.
    data = json.loads(CLIP.read_text())
    bones = data["animations"][clip]["bones"]
    for f in range(round(p.seconds * FPS) + 1):
        p.scene.frame_set(f)
        stamp = str(f / FPS)
        for name, channels in bones.items():
            if name not in ("body", "hips") and not name.startswith(("torso", "ftorso", "leg_", "foot_")):
                continue
            control = p.keys[name]
            if "rotation" in channels:
                channels["rotation"][stamp] = [round(math.degrees(v), 3) for v in control.rotation_euler]
            if "position" in channels:
                channels["position"][stamp] = [round(v, 4) for v in control.location]
    for channels in bones.values():
        for kind, keys in channels.items():
            channels[kind] = dict(sorted(keys.items(), key=lambda pair: float(pair[0])))
    CLIP.write_text(json.dumps(data, indent=1) + "\n")


def review(p, out):
    out.mkdir(parents=True, exist_ok=True)
    p.stage(width=760, height=500)
    p.scene.cycles.samples = 8
    bpy.ops.mesh.primitive_plane_add(size=100, location=(0, 0, GROUND))
    plane = bpy.context.object
    mat = bpy.data.materials.new("Ground")
    mat.diffuse_color = (.58, .7, .81, 1)
    plane.data.materials.append(mat)
    camera = p.scene.camera
    camera.data.type = "ORTHO"
    for view, direction, size in (("side", (8, 1.85, .52), 5.55), ("player", (-6.3, -5, 4.3), 5.65)):
        camera.data.ortho_scale = size
        camera.location = Vector((0, -.61, 1.62)) + Vector(direction)
        camera.rotation_euler = (-Vector(direction)).to_track_quat("-Z", "Y").to_euler()
        for i in range(round(p.seconds * FPS) + 1):
            p.pose(i)
            p.scene.render.filepath = str(out / f"{view}_{i:02}.png")
            bpy.ops.render.render(write_still=True)


if __name__ == "__main__":
    assert bpy.app.version == (5, 3, 1)
    pokemon = animate(Charge(fold(model(2)), {}))
    export(pokemon)
    if len(sys.argv) > 1:
        review(pokemon, Path(sys.argv[1]).resolve())
