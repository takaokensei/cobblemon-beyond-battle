"""Luxray Thunder Fang pose blocking. Run with bpy 5.3.1 and a review directory."""
import math
from pathlib import Path
import sys
from typing import NamedTuple

from luxray_hold import model
from charge_rig import Charge, fold, spin
from pokemon import bpy, WORLD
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
                    pitch(leg, -35)
                    pitch(leg + "2", 68)
                else:
                    chain.append(foot)
                    pitch(leg, 15)
                    pitch(leg + "2", -28)
                    pitch(foot, 19)
                rig.plants.append((tip, chain, (0, 0, 0), True))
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


def apply(rig, pose):
    p = rig.p
    solved = solve(rig, pose)
    for name, (rot, pos) in solved.items():
        parent = rig.parent(name)
        frame, origin = solved[parent] if parent else (WORLD.to_3x3(), Vector())
        bone = p.bones[name]
        if name == "jaw":
            bone.scale = (1, 1 + pose.gape / 108, 1 + pose.gape / 75)
        elif name == "snout":
            bone.scale = (1, 1, 1 + pose.gape / 115)
        elif name in ("fang_left", "fang_right"):
            bone.scale = (1, 1 + pose.gape / 33, 1)
        bone.location = frame.inverted() @ (pos - origin) * 16
        bone.rotation_euler = (frame.inverted() @ rot).to_euler()
    bpy.context.view_layer.update()
    bottom = min((o.matrix_world @ v.co).z for o in p.scene.objects
                 if o.type == "MESH" and o.parent for v in o.data.vertices)
    assert bottom >= GROUND, (pose.time, bottom)
    print(f"{pose.time:.2f}s  lowest vertex {bottom:.5f}  bite {solved['locator_jaw_upper'][1]}")


def review(out):
    assert bpy.app.version == (5, 3, 1)
    out.mkdir(parents=True, exist_ok=True)
    p = fold(model(2))
    rig = Charge(p, {})
    p.stage(width=760, height=500)
    p.scene.cycles.samples = 24
    bpy.ops.mesh.primitive_plane_add(size=100, location=(0, 0, GROUND))
    plane = bpy.context.object
    mat = bpy.data.materials.new("Ground")
    mat.diffuse_color = (.58, .7, .81, 1)
    plane.data.materials.append(mat)
    camera = p.scene.camera
    camera.data.type = "ORTHO"
    for view, direction, size in (("side", (8, 1.85, .52), 5.15), ("player", (-6.3, -5, 4.3), 5.35)):
        camera.data.ortho_scale = size
        camera.location = Vector((0, -.61, 1.42)) + Vector(direction)
        camera.rotation_euler = (-Vector(direction)).to_track_quat("-Z", "Y").to_euler()
        for i, pose in enumerate(POSES):
            apply(rig, pose)
            p.scene.render.filepath = str(out / f"{view}_{i:02}.png")
            bpy.ops.render.render(write_still=True)


if __name__ == "__main__":
    review(Path(sys.argv[1]).resolve())
