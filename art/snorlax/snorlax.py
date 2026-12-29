"""Run in fresh bpy 5.3.1 with -- /tmp/previews. Only the three clips leave Blender."""
import json
import math
from pathlib import Path
import sys

import bpy
from mathutils import Vector

root = Path(__file__).resolve().parents[2]
sys.path.insert(0, str(root / "tools/blender"))
from pokemon import Pokemon

jar = root / "local/cobblemon.jar"
out = root / "src/main/resources/assets/companions/bedrock/animations/companions_snorlax.animation.json"
preview = Path(sys.argv[-1]) if "--" in sys.argv else None


def body():
    p = Pokemon(jar, "0143_snorlax", "ground_idle")
    # The loader previews hidden cosmetics too. Honor Snorlax's zero-scale idle hat.
    for mesh in p.bones["coolhat"].children:
        mesh.hide_render = True
    return p


def pose(p, t, pitch, reach, lift, squat, lean, spread, chin, lag, bulk=1):
    def rotate(bone, x, z, late):
        p.key(bone, (t + late * lag) / 20, turn=(x, 0, z))

    p.key("body", t / 20, turn=(pitch, 0, 0), move=(0, lift, -reach))
    p.key("torso", t / 20, turn=(squat * 1.7, 0, lean), move=(0, -squat, 0))
    torso = p.keys["torso"]
    torso.scale = (bulk, 1 - (bulk - 1) * 1.18, bulk)
    torso.keyframe_insert("scale", frame=t)
    rotate("head", chin, -lean * .6, .9)
    rotate("belly", -squat * .8, 0, .4)
    for sign, side, delay in ((1, "left", .6), (-1, "right", 1.1)):
        rotate("arm_" + side, -spread * .55, -sign * spread, delay)
        rotate("arm_" + side + "2", -spread * .18, -sign * spread * .32, delay + .7)
        rotate("ear_" + side, chin * .35, sign * lean * .5, delay + 1)
        rotate("leg_" + side, -pitch * .15, 0, delay + .25)
        rotate("foot_" + side, pitch * .22, 0, delay + .8)


def sample(p, frame):
    p.pose(frame)
    p.bones["torso"].scale = p.keys["torso"].scale
    bpy.context.view_layer.update()
    # Include the zero-thickness planes, which have no volume but can still clip the floor.
    return min((o.matrix_world @ v.co).z * 16 for o in p.scene.objects
               if o.type == "MESH" for v in o.data.vertices)


def finish(p, name, last, poses):
    # Bake a vertical correction relative to the actual lowest corner, preserving the arc in the air.
    heights = []
    torso = []
    for t in range(last + 1):
        low = sample(p, t)
        if name != "bodyslam":
            # Keep planted feet fixed while the belly swells over them.
            y = p.keys["torso"].location.y
            torso.append((0, y + max(0, -low) + min(.45, -y * .28), 0))
            continue
        pos = list(p.keys["body"].location)
        target = max(0, pos[1])
        pos[1] += target - low + (.55 if 0 < t < last else 0)
        heights.append(pos)
    for t, point in enumerate(torso):
        p.key("torso", t / 20, move=point, ease="LINEAR")
    for t, point in enumerate(heights):
        p.key("body", t / 20, move=point, ease="LINEAR")
    clip = "animation.companions_snorlax." + name
    p.write(out, clip, last / 20)
    data = json.loads(out.read_text())
    scale = {}
    for t in range(last + 1):
        low = sample(p, t)
        assert low >= -.001, (name, t, low)
        scale[str(t / 20)] = [round(x, 4) for x in p.keys["torso"].scale]
    bones = data["animations"][clip]["bones"]
    bones["torso"]["scale"] = scale
    if name == "hold":
        # Key reduction can shave a fraction of a degree off the peak. Preserve the full brace.
        for bone in bones.values():
            for keys in bone.values():
                keys["2.0"] = keys["5.6"]
                ordered = sorted(keys.items(), key=lambda kv: float(kv[0]))
                keys.clear()
                keys.update(ordered)
    out.write_text(json.dumps(data, indent=1) + "\n")
    if not preview:
        return
    preview.mkdir(parents=True, exist_ok=True)
    p.stage(width=360, height=280)
    camera = p.scene.camera
    camera.data.type = "ORTHO"
    camera.data.ortho_scale = 6.8
    for view, eye in (("side", (-8, 2, 2.6)), ("front", (-2, 9, 3.5))):
        camera.location = eye
        camera.rotation_euler = (Vector((0, .6, 2)) - Vector(eye)).to_track_quat("-Z", "Y").to_euler()
        for frame in poses:
            sample(p, frame)
            p.scene.render.filepath = str(preview / f"{name}_{view}_{frame:03d}.png")
            bpy.ops.render.render(write_still=True)


# Tick, pitch, travel, airborne clearance, crouch, sway, arms, chin, follow-through, girth.
p = body()
rest = (0, 0, 0, 0, 0, 0, 0, 0, 1)
for key in ((0, *rest), (4, 0, 0, 0, 1, 7, 6, -6, 1, 1),
            (8, 0, 0, 0, 2, -8, 13, 4, 1, 1.02),
            (12, 0, 1, 0, 4, 2, 7, 14, .8, 1.06),
            (15, 8, 3, 3, 1, 0, 18, -10, 1, 1),
            (18, 30, 7, 15, 0, 0, 37, -17, 1, 1),
            (21, 61, 12, 10, 0, 0, 43, -12, .7, 1),
            (24, 89, 16, 0, 0, 0, 40, -10, .5, 1.06),
            (28, 78, 17, 5, 0, 0, 29, -19, .8, 1),
            (32, 88, 18, 0, 0, 0, 36, -9, .5, 1.02),
            (38, 86, 18, 0, 0, 0, 32, -38, .8, 1),
            (46, 60, 12, 0, 1, 2, 21, -30, 1, 1),
            (53, 0, 0, 0, 3, -3, 10, 7, .8, 1.02), (60, *rest)):
    pose(p, *key)
finish(p, "bodyslam", 60, [0, 4, 8, 12, 15, 18, 21, 24, 28, 32, 38, 46, 53, 60])


def charge(p, tick, power, breath=0, sway=0):
    pose(p, tick, 0, 0, 0, 3.1 * power + breath * .45, sway, 67 * power ** 1.85 + breath * 10,
         -30 * power - breath * 6, 0, 1 + .095 * power + .01 * breath)


p = body()
charge(p, 0, 0)
charge(p, 10, .2, 0, 4)
charge(p, 20, .43, 0, -5)
charge(p, 30, .72, 0, 3)
charge(p, 40, 1)
for t in range(44, 112, 4):
    charge(p, t, 1, .55 * math.sin((t - 40) * .32), 2.7 * math.sin((t - 40) * .21))
charge(p, 112, 1)
finish(p, "hold", 112, [0, 10, 20, 30, 40, 56, 72, 92, 112])
p = body()
charge(p, 0, 1)
charge(p, 3, .62)
charge(p, 7, 0)
finish(p, "release", 7, [0, 3, 7])
