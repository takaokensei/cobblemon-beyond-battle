"""Umbreon crouches and gathers strength while the trainer holds G.

    blender -b --python tools/blender/umbreon_hold.py -- /tmp/umbreon-preview

`hold` reaches full strength at two seconds, stays alive through the five second charge limit,
and retains its final pose at 5.6 seconds. `release` unwinds that exact pose in 0.35 seconds.
"""
import math
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).parent))
from pokemon import Pokemon

ROOT = Path(__file__).resolve().parents[2]
CLIP = ROOT / "src/main/resources/assets/companions/bedrock/animations/companions_umbreon.animation.json"
WAIT, FULL, OUT = 5.6, 2.0, 0.35
FPS = 20

# Pose values are Bedrock model-space degrees or pixels. The spine segments lift in sequence to
# keep the head's target line and neck connection while the lower body descends.
POSES = {
    "body": ((0, -5.90, 0), 0.12, 0.30, "move"),
    # Three staggered spine lifts keep the target line and neck connection while the haunches lower.
    "torso": ((0, 2.00, 0), 0.15, 0.03, "move"),
    "torso2": ((0, 2.00, 0), 0.15, 0.07, "move"),
    "torso3": ((0, 2.00, 0), 0.15, 0.11, "move"),
    "front_legs": ((0, 7.00, 0), 0.38, 0.14, "move"),
    "back_legs": ((0, 6.50, 0), 0.25, 0.08, "move"),
    "tail": ((10, 0, 0), 1.15, 0.16, "turn"),
    "tail2": ((18, 0, 0), 1.25, 0.21, "turn"),
    "tail3": ((24, 0, 0), 1.40, 0.26, "turn"),
    "tail4": ((32, 0, 0), 1.50, 0.30, "turn"),
}
for side, sign in (("left", 1), ("right", -1)):
    POSES[f"front_leg_{side}"] = ((-4, 0, 0), 0.18, 0.20, "turn")
    POSES[f"elbow_{side}"] = ((6, 0, 0), 0.14, 0.27, "turn")
    POSES[f"frontpaw_{side}"] = ((0, 2.00, 0), 0.12, 0.33, "move")
    POSES[f"back_leg_{side}"] = ((-9, 0, 0), 0.24, 0.18, "turn")
    POSES[f"knee_{side}"] = ((15, 0, 0), 0.18, 0.25, "turn")
    POSES[f"ankle_{side}"] = ((-5, 0, 0), 0.14, 0.30, "turn")
    POSES[f"foot_{side}"] = ((0, 1.50, 0), 0.10, 0.36, "move")
    for segment, amount in ((1, 25), (2, 32), (3, 40)):
        bone = f"ear_{side}" if segment == 1 else f"ear_{side}{segment}"
        POSES[bone] = ((-amount, 0, -sign * amount * 0.55), 0.75, 0.18 + amount / 260, "turn")


def model(seconds):
    # The third argument is intentional: pose against the model's real ground_idle clip.
    p = Pokemon(ROOT / "local/cobblemon.jar", "0197_umbreon", "ground_idle")
    p.seconds = seconds
    return p


def progress(t):
    x = min(1.0, max(0.0, t / FULL))
    return x * x * (3 - 2 * x)


def hold():
    p = model(WAIT)
    for n, (bone, (pose, tremble, late, what)) in enumerate(POSES.items()):
        prepose = tuple(v * 0.08 for v in pose) if what == "move" else tuple(-v * 0.08 for v in pose)
        if bone == "body":
            prepose = (0, 0, 0)
        keys = {0.0: (0, 0, 0), 0.14: prepose}
        if bone == "body":
            keys[0.0] = (0, 0.10, 0)
            keys[0.14] = (0, 0.10, 0)
        if bone.startswith(("frontpaw_", "foot_")):
            # Lift the toes a fraction as the shoulder starts to rise; this keeps the support cubes above y=0.
            keys[0.0] = (0, 1.60, 0)
            keys[0.14] = (0, 1.60, 0)
        t, i = 0.22, 0
        while t < WAIT - late - 0.12:
            grow = progress(t + late)
            pulse = math.sin(t * (2.15 + n * 0.035) + n * 0.71)
            pulse2 = math.sin(t * (3.1 + n * 0.021) + n * 1.31)
            values = []
            for axis, value in enumerate(pose):
                alive = tremble * grow * (0.34 * pulse + 0.16 * pulse2)
                breath = value * (0.035 * math.sin(t * 3.0 + n * 0.42))
                values.append(value * grow + alive + breath)
            keys[round(t, 3)] = tuple(values)
            t, i = t + 0.11, i + 1
        # Key an unmistakable arrival at exactly 2.0 s, then let the live hold breathe past it.
        arrival = FULL - late
        keys[round(max(0.16, arrival - 0.20), 3)] = tuple(v * 0.78 for v in pose)
        keys[round(max(0.16, arrival - 0.08), 3)] = tuple(v * 0.92 for v in pose)
        keys[round(max(0.16, arrival), 3)] = pose
        keys[round(min(WAIT - 0.13, arrival + 0.12), 3)] = tuple(v * 1.04 for v in pose)
        keys[round(WAIT - 0.12 - late, 3)] = pose
        keys[WAIT] = pose
        p.flow(bone, keys, late, what)
    return p


def release():
    p = model(OUT)
    for bone, (pose, _, _, what) in POSES.items():
        rest = (0, 0.10, 0) if bone.startswith(("frontpaw_", "foot_")) else (0, 0, 0)
        p.flow(bone, {0.0: pose, OUT: rest}, 0, what)
    return p


def add_floor(p):
    import bpy
    mesh = bpy.data.meshes.new("review ground")
    mesh.from_pydata([(-3, -3, 0), (3, -3, 0), (3, 3, 0), (-3, 3, 0)], [], [(0, 1, 2, 3)])
    floor = bpy.data.objects.new("review ground", mesh)
    p.scene.collection.objects.link(floor)
    mat = bpy.data.materials.new("review ground material")
    mat.diffuse_color = (0.12, 0.15, 0.20, 1)
    floor.data.materials.append(mat)
    # Ground is the explicit y=0 support plane. Mesh extents are also measured per tick below.
    p.scene.render.film_transparent = False


def lowest_cube(p):
    import bpy
    from mathutils import Vector

    bpy.context.view_layer.update()
    candidates = (
        ((o.matrix_world @ Vector(c)).z, o.name, o.parent.name if o.parent else "root")
        for o in bpy.context.scene.objects if o.type == "MESH" and o.name != "review ground"
        for c in o.bound_box
    )
    return min(candidates)


def lowest_over_clip(p, last_frame):
    lowest, at = (float("inf"), "", ""), 0
    for frame in range(last_frame + 1):
        p.pose(frame)
        value = lowest_cube(p)
        if value[0] < lowest[0]:
            lowest, at = value, frame
    return lowest, at


def render_review(out):
    import bpy

    out.mkdir(parents=True, exist_ok=True)
    shots = []
    # Baseline ground_idle; 1 s half charge; 2 s full; halfway through the unwind.
    for label, make, frame in (
        ("before", lambda: model(WAIT), 0),
        ("half", hold, 20),
        ("full", hold, 40),
        ("release", release, 3.5),
    ):
        p = make()
        p.stage(eye=(-5.5, -4.0, 2.5), look=(0, 0.0, 1.0), width=480, height=400)
        add_floor(p)
        if label == "before":
            p.pose(frame)
        else:
            p.pose(frame)
        last_frame = 112 if label in ("before", "half", "full") else 7
        low, low_frame = lowest_over_clip(p, last_frame)
        p.pose(frame)
        shots.append((label, p, frame, low[0]))
        path = out / f"umbreon_{label}.png"
        p.scene.render.filepath = str(path)
        bpy.ops.render.render(write_still=True)
        print(f"REVIEW {label}: selected_frame={frame} min_cube_world_z={low[0]:.4f}m at frame={low_frame} bone={low[2]} mesh={low[1]}; floor z=0")

    # Assemble the four rendered frames into one review sheet with labels.
    from PIL import Image, ImageDraw
    sheet = Image.new("RGB", (960, 850), (21, 25, 31))
    draw = ImageDraw.Draw(sheet)
    for i, (label, _, _, low) in enumerate(shots):
        x, y = (i % 2) * 480, (i // 2) * 425
        sheet.paste(Image.open(out / f"umbreon_{label}.png").convert("RGB"), (x, y + 24))
        draw.text((x + 12, y + 6), f"{label.upper()}   lowest cube z={low:.3f}m", fill=(230, 234, 240))
    sheet.save(out / "umbreon-hold-review.png")


if __name__ == "__main__":
    release().write(CLIP, "animation.companions_umbreon.release")
    hold().write(CLIP, "animation.companions_umbreon.hold")
    print("Wrote hold & release to", CLIP.relative_to(ROOT))
    if len(sys.argv) > 1:
        render_review(Path(sys.argv[-1]))
