"""Moltres gathers strength like a curtain of fire while the trainer holds G.

    blender -b --python tools/blender/moltres_hold.py -- /tmp/moltres-preview

The open wings rise in staggered layers, the chest swells, the neck draws back and the tail flames fan out.
`release` folds it all back over 0.35 seconds while Flamethrower begins.
"""
import json
import math
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).parent))
from pokemon import Pokemon, thin

ROOT = Path(__file__).resolve().parents[2]
CLIP = ROOT / "src/main/resources/assets/companions/bedrock/animations/companions_moltres.animation.json"
IN, FULL, OUT = 0.40, 2.0, 0.35
WAIT = 5.6
FPS = 20

# Bone: (Bedrock-space rotation or position, tremble, stagger, channel).
POSES = {
    "torso": ((8, 0, 0), 0.55, 0.00, "turn"),
    "chest": ((5, 0, 0), 0.70, 0.03, "turn"),
    # The long neck pulls back in two beats; the head counter-rotates to keep its target line.
    "neck": ((-13, 0, 0), 0.55, 0.05, "turn"),
    "neck2": ((7, 0, 0), 0.45, 0.10, "turn"),
    "head": ((6, 0, 0), 0.20, 0.12, "turn"),
    "head_fire2": ((-5, 0, 0), 0.70, 0.09, "turn"),
    "head_fire3": ((7, 0, 0), 0.90, 0.14, "turn"),
    "tail_base": ((0, 0, 0), 0.16, 0.08, "turn"),
    "tail": ((0, 0, 0), 0.18, 0.11, "turn"),
    "tail2": ((0, 0, 0), 0.20, 0.15, "turn"),
    "tail3": ((0, 0, 0), 0.22, 0.19, "turn"),
    "tail4": ((0, 0, 0), 0.24, 0.23, "turn"),
    "tail5": ((0, 0, 0), 0.26, 0.27, "turn"),
    "tail6": ((0, 0, 0), 0.28, 0.31, "turn"),
    "tail7": ((0, 0, 0), 0.30, 0.35, "turn"),
    "legs": ((-2, 0, 0), 0.12, 0.05, "turn"),
}

for side, sign in (("left", 1), ("right", -1)):
    # These are the deployed wing bones. Their group is hidden by ground_idle until its scale opens.
    for segment, angle, delay in (
        ("", 22, 0.13), ("2", 13, 0.16), ("3", 10, 0.19),
        ("4", 8, 0.22), ("5", 6, 0.25), ("6", 4, 0.28), ("7", 2, 0.31),
    ):
        bone = f"wing_open_{side}{segment}"
        POSES[bone] = ((0, sign * angle, 0), 0.85 + delay, delay, "turn")
    for suffix, angle, delay in (("", 11, 0.20), ("2", 15, 0.26), ("3", 18, 0.32)):
        POSES[f"feathers_{side}{suffix}"] = ((0, sign * angle, 0), 0.75, delay, "turn")
    POSES[f"tail_fire_puff_{side}2"] = ((0, 0, sign * 16), 1.1, 0.28, "turn")

CHEST_SWELL = {
    "chest": (0.12, 0.10, 0.08),
    "torso": (0.04, 0.04, 0.03),
}
BODY_LIFT = (0, 2.5, 0)


def model(seconds):
    p = Pokemon(ROOT / "local/cobblemon.jar", "0146_moltres", "ground_idle")
    p.seconds = seconds
    return p


def smooth(x):
    x = min(1.0, max(0.0, x))
    return x * x * (3.0 - 2.0 * x)


def hold():
    p = model(WAIT)
    for n, (bone, (pose, tremble, late, channel)) in enumerate(POSES.items()):
        keys = {0.0: (0, 0, 0), 0.12: tuple(-0.08 * v for v in pose), IN: pose}
        t, i = IN + 0.1, 0
        while t < WAIT - late - 0.12:
            grow = smooth((t + late - IN) / (FULL - IN))
            pulse = math.sin(t * (2.25 + n * 0.018) + n * 0.63)
            pulse2 = math.sin(t * (3.1 + n * 0.023) + n * 1.17)
            offset = tremble * grow * (0.28 * pulse + 0.16 * pulse2)
            breath = 1.0 + 0.025 * math.sin(t * 3.0 + n * 0.45)
            keys[round(t, 3)] = tuple(value * breath + offset for value in pose)
            t, i = t + 0.11, i + 1
        # Full strength arrives at 2 s; later motion stays small and out of step.
        arrival = FULL - late
        keys[round(max(0.16, arrival - 0.16), 3)] = tuple(v * 0.84 for v in pose)
        keys[round(max(0.16, arrival - 0.06), 3)] = tuple(v * 0.96 for v in pose)
        keys[round(max(0.16, arrival), 3)] = pose
        keys[round(min(WAIT - 0.13, arrival + 0.12), 3)] = tuple(v * 1.035 for v in pose)
        keys[round(WAIT - 0.12 - late, 3)] = pose
        keys[WAIT] = pose
        p.flow(bone, keys, late, channel)
    p.flow("body", {0.0: BODY_LIFT, WAIT: BODY_LIFT}, what="move")
    return p


def release():
    p = model(OUT)
    for bone, (pose, _, _, channel) in POSES.items():
        p.flow(bone, {0.0: pose, OUT: (0, 0, 0)}, 0, channel)
    p.flow("body", {0.0: BODY_LIFT, OUT: BODY_LIFT}, what="move")
    return p


def wing_amount(t, release_clip=False):
    return 1.0 - smooth(t / OUT) if release_clip else smooth(t / FULL)


def chest_amount(t, release_clip=False):
    if release_clip:
        return 1.0 - smooth(t / OUT)
    if t <= FULL:
        return smooth(t / FULL)
    if t >= WAIT:
        return 1.0
    return 1.0 + 0.018 * math.sin((t - FULL) * 3.2)


def preview_scales(p, t, release_clip=False, baseline=False):
    amount = 0.0 if baseline else wing_amount(t, release_clip)
    p.bones["wings_open"].scale = (amount, amount, amount)
    closed = 1.0 - amount
    p.bones["wings_closed"].scale = (closed, closed, closed)
    chest_amount_value = 0.0 if baseline else chest_amount(t, release_clip)
    for bone, dims in CHEST_SWELL.items():
        p.bones[bone].scale = tuple(1.0 + d * chest_amount_value for d in dims)


def _stamp(frame):
    t = frame / FPS
    return f"{t:g}" if frame % FPS else f"{frame // FPS}.0"


def _inject_scales():
    data = json.loads(CLIP.read_text())
    for clip_name, seconds, releasing in (
        ("animation.companions_moltres.hold", WAIT, False),
        ("animation.companions_moltres.release", OUT, True),
    ):
        bones = data["animations"][clip_name]["bones"]
        frames = round(seconds * FPS)
        opened, closed = {}, {}
        chests = {bone: {} for bone in CHEST_SWELL}
        for frame in range(frames + 1):
            t = frame / FPS
            stamp = _stamp(frame)
            amount = wing_amount(t, releasing)
            opened[stamp] = [round(amount, 4)] * 3
            closed[stamp] = [round(1.0 - amount, 4)] * 3
            swell = chest_amount(t, releasing)
            for bone, dims in CHEST_SWELL.items():
                chests[bone][stamp] = [round(1.0 + d * swell, 4) for d in dims]
        bones.setdefault("wings_open", {})["scale"] = thin(opened, 0.008)
        bones.setdefault("wings_closed", {})["scale"] = thin(closed, 0.008)
        for bone, samples in chests.items():
            bones.setdefault(bone, {})["scale"] = thin(samples, 0.008)
    CLIP.write_text(json.dumps(data, indent=1) + "\n")


def add_floor(p):
    import bpy

    mesh = bpy.data.meshes.new("review ground")
    mesh.from_pydata([(-32, -32, 0), (32, -32, 0), (32, 32, 0), (-32, 32, 0)], [], [(0, 1, 2, 3)])
    floor = bpy.data.objects.new("review ground", mesh)
    p.scene.collection.objects.link(floor)
    mat = bpy.data.materials.new("review ground material")
    mat.diffuse_color = (0.11, 0.14, 0.19, 1)
    floor.data.materials.append(mat)


def lowest_cube(p):
    import bpy
    from mathutils import Vector

    bpy.context.view_layer.update()
    low, source = min(((o.matrix_world @ Vector(c)).z, f"{o.name} ({o.parent.name if o.parent else 'root'})") for o in bpy.context.scene.objects
                      if o.type == "MESH" and o.name != "review ground" for c in o.bound_box)
    return low, source


def lowest_over_clip(p, last_frame, releasing=False):
    lowest, at = float("inf"), 0
    for frame in range(last_frame + 1):
        t = frame / FPS
        p.pose(frame)
        preview_scales(p, t, release_clip=releasing)
        value, source = lowest_cube(p)
        if value < lowest:
            lowest, at, offender = value, frame, source
    return lowest, at, offender


def render_one(out, label, make, frame, camera):
    import bpy

    p = make()
    p.stage(eye=camera[0], look=camera[1], width=420, height=320)
    p.scene.camera.data.lens = 22
    p.scene.cycles.samples = 24
    p.scene.cycles.use_denoising = False
    add_floor(p)
    releasing = label == "release"
    p.pose(frame)
    preview_scales(p, frame / FPS, release_clip=releasing, baseline=label == "before")
    low, low_frame, offender = lowest_over_clip(p, round((OUT if releasing else WAIT) * FPS), releasing)
    p.pose(frame)
    preview_scales(p, frame / FPS, release_clip=releasing, baseline=label == "before")
    p.scene.render.filepath = str(out / f"moltres_{label}.png")
    bpy.ops.render.render(write_still=True)
    print(f"REVIEW {label}: selected_frame={frame} min_cube_world_z={low:.5f}m at frame={low_frame} on {offender}; floor z=0")


def render_review(out):
    from PIL import Image, ImageDraw

    out.mkdir(parents=True, exist_ok=True)
    side_camera = ((-10, 9, 5.4), (0, 0, 3.0))
    high_rear_camera = ((5, -13, 10), (0, 0, 3.4))
    views = (
        ("before", lambda: model(WAIT), 0, side_camera),
        ("half", hold, FPS, side_camera),
        ("full", hold, 2 * FPS, side_camera),
        ("release", release, OUT * FPS / 2, side_camera),
        ("behind-high", hold, 2 * FPS, high_rear_camera),
    )
    for label, make, frame, camera in views:
        render_one(out, label, make, frame, camera)
    sheet = Image.new("RGB", (1260, 680), (20, 24, 30))
    draw = ImageDraw.Draw(sheet)
    for index, (label, _, _, _) in enumerate(views):
        x, y = (index % 3) * 420, (index // 3) * 340
        sheet.paste(Image.open(out / f"moltres_{label}.png").convert("RGB"), (x, y + 20))
        title = "FULL — BEHIND + ABOVE" if label == "behind-high" else label.upper()
        draw.text((x + 10, y + 5), title, fill=(235, 239, 244))
    sheet.save(out / "moltres-hold-review.jpg", quality=82, optimize=True, progressive=True)
    print("SHEET", out / "moltres-hold-review.jpg", "bytes=", (out / "moltres-hold-review.jpg").stat().st_size)


if __name__ == "__main__":
    release().write(CLIP, "animation.companions_moltres.release")
    hold().write(CLIP, "animation.companions_moltres.hold")
    _inject_scales()
    print("Wrote hold & release to", CLIP.relative_to(ROOT))
    if len(sys.argv) > 1:
        render_review(Path(sys.argv[-1]))
