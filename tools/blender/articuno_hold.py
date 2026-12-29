"""Articuno charging Ice Beam with a wide, steadily opening wing spread.

The wings swap between Cobblemon's closed and open model groups while its feet stay planted.

    python tools/blender/articuno_hold.py [folder for preview pictures]
"""
import json
import math
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).parent))
import bpy
from mathutils import Vector
from charge_rig import FULL, OUT, WAIT, fold, hold, release
from pokemon import Pokemon

ROOT = Path(__file__).resolve().parents[2]
JAR = ROOT / "local/cobblemon.jar"
CLIP = ROOT / "src/main/resources/assets/companions/bedrock/animations/companions_articuno.animation.json"
TURNS = {
    "body": ((0, 0, 0), 0.0, (0, 0, 0)),
    "torso": ((0, 0, 0), 0.0, (0, 0, 0)),
    "chest": ((0, 0, 0), 0.08, (0, 0, 0)),
    "neck": ((3, 0, 0), 0.12, (0.5, 0, 0)),
    "head": ((-24, 0, 0), 0.16, (0.7, 0, 0)),
    "jaw": ((25, 0, 0), 0.25, (0.6, 0, 0)),
    "wings_open": ((35, 0, 0), 0.04, (0.45, 0, 0)),
    "wing_open_left": ((14, 12, -10), 0.10, (0.5, 2.0, -1.0)),
    "wing_open_right": ((14, -12, 10), 0.10, (0.5, -2.0, 1.0)),
    "wing_open_left2": ((0, 8, -5), 0.18, (0, 1.5, -0.7)),
    "wing_open_right2": ((0, -8, 5), 0.18, (0, -1.5, 0.7)),
    "wing_open_left3": ((0, 14, 0), 0.26, (0, 1.5, 0)),
    "wing_open_right3": ((0, -14, 0), 0.26, (0, -1.5, 0)),
    "wing_open_left4": ((0, 5, 0), 0.32, (0, 1.0, 0)),
    "wing_open_right4": ((0, -5, 0), 0.32, (0, -1.0, 0)),
    "wing_open_left5": ((0, 3, 0), 0.38, (0, 0.7, 0)),
    "wing_open_right5": ((0, -3, 0), 0.38, (0, -0.7, 0)),
}
# A late, low wave travels down the long tail after the body rises.
for i, (angle, late, sway) in enumerate(((2, 0.34, 0.7), (4, 0.40, 1.5), (7, 0.46, 2.3),
                                         (11, 0.52, 3.1), (15, 0.58, 4.0)), start=14):
    TURNS[f"tail{i}"] = ((angle, 0, 0), late, (sway, 0, 0))
MOVES = {"body": ((0, 0, 0.10), 0.0)}
PLANTS = (
    ("toe_middle_left3", ("leg_left", "leg_left2", "leg_left3", "knee_left", "foot_left", "toe_middle_left", "toe_middle_left2"), (0, 0, 0.08), True),
    ("toe_middle_right3", ("leg_right", "leg_right2", "leg_right3", "knee_right", "foot_right", "toe_middle_right", "toe_middle_right2"), (0, 0, 0.08), True),
)
VIEWS = {
    "side": ((11.5, 7.5, 4.5), (0, 0, 1.45)),
    "behind": ((-8.0, -10.5, 8.0), (0, 0, 1.45)),
}


def make():
    return Pokemon(JAR, "0144_articuno", "ground_idle")


def wing_blend(t, releasing=False):
    if releasing:
        u = max(0.0, min(1.0, t / OUT))
        opened = 1 - u * u * (3 - 2 * u)
    else:
        u = max(0.0, min(1.0, t / FULL))
        opened = u * u * (3 - 2 * u)
        if t > FULL:
            opened = 1.0 + 0.012 * math.sin((t - FULL) / (WAIT - FULL) * math.tau)
    return max(0.0, min(1.0, opened))


def apply_wings(p, t, releasing=False):
    opened = wing_blend(t, releasing)
    p.bones["wings_open"].scale = (opened, opened, opened)
    closed = 1.0 - opened
    p.bones["wings_closed"].scale = (closed, closed, closed)
    # The model's ground idle tail sits a fraction below y=0; a 0.05-block body clearance
    # keeps the rendered charge and its return clear while the feet are solved to the floor.
    p.bones["body"].location.y -= 0.8
    bpy.context.view_layer.update()


def lowest_visible(p):
    bpy.context.view_layer.update()
    return min(((obj.matrix_world @ vertex.co).z, obj.parent.name)
               for obj in p.scene.objects if obj.type == "MESH" and all(abs(s) > 1e-4 for s in obj.matrix_world.to_scale())
               for vertex in obj.data.vertices)


def shoot(p, frame, path, releasing=False):
    p.pose(frame)
    apply_wings(p, frame / 20.0, releasing)
    p.scene.render.filepath = str(path)
    bpy.ops.render.render(write_still=True)


def inject_wing_scales():
    data = json.loads(CLIP.read_text(encoding="utf8"))
    for clip_name, length, releasing in (("animation.companions_articuno.hold", WAIT, False),
                                          ("animation.companions_articuno.release", OUT, True)):
        bones = data["animations"][clip_name]["bones"]
        frames = round(length * 20)
        for bone in ("wings_open", "wings_closed"):
            samples = {}
            for f in range(frames + 1):
                t = f / 20
                opened = wing_blend(t, releasing)
                scale = opened if bone == "wings_open" else 1.0 - opened
                stamp = f"{t:g}" if f % 20 else f"{f // 20}.0"
                samples[stamp] = [round(scale, 4)] * 3
            bones.setdefault(bone, {})["scale"] = samples
        body_position = bones.setdefault("body", {}).setdefault("position", {})
        for stamp, position in body_position.items():
            position[1] = round(position[1] - 0.8, 3)
    CLIP.write_text(json.dumps(data, indent=1) + "\n", encoding="utf8")


def render_hold(p, out):
    p.stage(width=400, height=400)
    p.scene.cycles.samples = 8
    camera = p.scene.camera
    for view, (eye, look) in VIEWS.items():
        camera.location = eye
        camera.rotation_euler = (Vector(look) - Vector(eye)).to_track_quat("-Z", "Y").to_euler()
        for label, frame in (("before", 0), ("half", 20), ("full", 40), ("later", 100)):
            shoot(p, frame, out / f"articuno_{view}_{label}.png")


if __name__ == "__main__":
    out = Path(sys.argv[1]) if len(sys.argv) > 1 else None
    p = fold(make())
    hold(p, TURNS, MOVES, PLANTS).write(CLIP, "animation.companions_articuno.hold")
    if out:
        out.mkdir(parents=True, exist_ok=True)
        render_hold(p, out)
    hold_floor = []
    for f in range(round(WAIT * 20) + 1):
        p.pose(f)
        apply_wings(p, f / 20)
        hold_floor.append(lowest_visible(p))
    print("Hold minimum floor", f"{min(hold_floor)[0]:.4f} {min(hold_floor)[1]}")

    q = fold(make())
    release(q, TURNS, MOVES, PLANTS).write(CLIP, "animation.companions_articuno.release")
    release_floor = []
    for f in range(round(OUT * 20) + 1):
        q.pose(f)
        apply_wings(q, f / 20, True)
        release_floor.append(lowest_visible(q))
    print("Release minimum floor", f"{min(release_floor)[0]:.4f} {min(release_floor)[1]}")
    if out:
        q.stage(width=400, height=400)
        q.scene.cycles.samples = 8
        camera = q.scene.camera
        eye, look = VIEWS["side"]
        camera.location = eye
        camera.rotation_euler = (Vector(look) - Vector(eye)).to_track_quat("-Z", "Y").to_euler()
        shoot(q, 3, out / "articuno_release.png", True)
    inject_wing_scales()
