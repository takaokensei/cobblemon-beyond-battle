"""Mimikyu's rag disguise collapses, stretches too tall and flops its fake head during Shadow Ball charge."""
import json
import math
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).parent))
from charge_rig import FULL, OUT, WAIT, fold, hold, release, smooth
from pokemon import FPS, Pokemon, thin

ROOT = Path(__file__).resolve().parents[2]
JAR = ROOT / "local/cobblemon.jar"
CLIP = ROOT / "src/main/resources/assets/companions/bedrock/animations/companions_mimikyu.animation.json"
PEAK_SCALE = (0.94, 1.35, 0.94)
SCALE_BONE = "torso_top"
GROUND_CLEARANCE_PIXELS = 0.04

TURNS = {
    "torso_top": ((12, -5, 12), 0.08, (4.2, -2.0, 3.6)),
    "head": ((-12, 34, -40), 0.16, (6.0, 4.5, 9.0)),
    "front_torso": ((5, 0, 0), 0.18, (3.2, 0, 0)),
    "back_torso": ((-3, 0, 0), 0.22, (-2.8, 0, 0)),
    "left_torso": ((0, 0, 8), 0.20, (0, 0, 3.0)),
    "right_torso": ((0, 0, -7), 0.24, (0, 0, -2.8)),
    "tail1": ((-18, 0, 12), 0.30, (1.0, 0, 7.0)),
    "tail_bend": ((24, 0, -18), 0.38, (4.0, 0, -6.0)),
}
for side, sign in (("left", -1), ("right", 1)):
    TURNS[f"ear_{side}1"] = ((-10, sign * 12, sign * 14), 0.18, (4.0, sign * 3.0, sign * 7.0))
    TURNS[f"ear_{side}2"] = ((-22, sign * 9, sign * 8), 0.25, (8.0, sign * 4.0, sign * 4.0))
    TURNS[f"ear_{side}3"] = ((-18, sign * 5, -sign * 8), 0.32, (6.0, sign * 3.0, -sign * 5.0))
MOVES = {}
PLANTS = ()
VIEWS = {
    "side": ((4.5, 4.0, 2.6), (0, 0, 0.8)),
    "behind": ((5.5, -5.5, 5.0), (0, 0, 0.8)),
}


def model():
    p = Pokemon(JAR, "0778_mimikyu", "ground_idle")
    missing = sorted(set(TURNS) - set(p.bones))
    if missing:
        raise KeyError(f"Mimikyu model is missing expected bones: {missing}")
    return fold(p)


def lift_from_floor(p, seconds):
    for frame in range(round(seconds * FPS) + 1):
        p.key("mimikyu", frame / FPS, move=(0, GROUND_CLEARANCE_PIXELS, 0))


def scale_at(t, unwind=False):
    if unwind:
        amount = smooth(t / OUT)
        return tuple(peak + (base - peak) * amount for peak, base in zip(PEAK_SCALE, (1.0, 1.0, 1.0)))
    if t <= 0.5:
        amount = smooth(t / 0.5)
        return tuple(1.0 + (small - 1.0) * amount for small in (0.86, 0.76, 0.86))
    if t <= 1.0:
        amount = smooth((t - 0.5) / 0.5)
        return tuple(small + (half - small) * amount for small, half in zip((0.86, 0.76, 0.86), (0.82, 0.72, 0.82)))
    if t <= FULL:
        amount = smooth((t - 1.0) / (FULL - 1.0))
        return tuple(half + (peak - half) * amount for half, peak in zip((0.82, 0.72, 0.82), PEAK_SCALE))
    breath = 0.035 * math.sin(2 * math.pi * 0.72 * (t - FULL)) * smooth((WAIT - t) / 0.45)
    return PEAK_SCALE[0], PEAK_SCALE[1] * (1.0 + breath), PEAK_SCALE[2]


def pose(clip_type, frame):
    p = model()
    if clip_type == "hold":
        hold(p, TURNS, MOVES, PLANTS)
    else:
        release(p, TURNS, MOVES, PLANTS)
    lift_from_floor(p, WAIT if clip_type == "hold" else OUT)
    t = frame / FPS
    p.pose(frame)
    p.bones["body"].scale = scale_at(t, clip_type == "release")
    p.scene.view_layers[0].update()
    return p


def write_clip(clip_name, seconds, unwind=False):
    data = json.loads(CLIP.read_text())
    bones = data["animations"][clip_name]["bones"]
    count = round(seconds * FPS)
    samples = {}
    for frame in range(count + 1):
        t = frame / FPS
        stamp = f"{t:g}" if frame % FPS else f"{frame // FPS}.0"
        samples[stamp] = [round(x, 3) for x in scale_at(t, unwind)]
    samples["0.0"] = [round(x, 3) for x in scale_at(0, unwind)]
    if not unwind:
        samples["2.0"] = [round(x, 3) for x in PEAK_SCALE]
        samples["5.6"] = [round(x, 3) for x in PEAK_SCALE]
    reduced = thin(samples, 0.003)
    if not unwind:
        reduced["2.0"] = [round(x, 3) for x in PEAK_SCALE]
        reduced["5.6"] = [round(x, 3) for x in PEAK_SCALE]
    bones.setdefault(SCALE_BONE, {})["scale"] = dict(sorted(reduced.items(), key=lambda item: float(item[0])))
    CLIP.write_text(json.dumps(data, indent=1) + "\n")


def lowest(p):
    return min((obj.matrix_world @ vertex.co).z for obj in p.scene.objects if obj.type == "MESH"
               for vertex in obj.data.vertices)


def check_floor(kind):
    count = round((WAIT if kind == "hold" else OUT) * FPS)
    p = model()
    if kind == "hold":
        hold(p, TURNS, MOVES, PLANTS)
    else:
        release(p, TURNS, MOVES, PLANTS)
    lift_from_floor(p, WAIT if kind == "hold" else OUT)
    lowest_value, lowest_frame = float("inf"), 0
    for frame in range(count + 1):
        p.pose(frame)
        p.bones[SCALE_BONE].scale = scale_at(frame / FPS, kind == "release")
        p.scene.view_layers[0].update()
        z = lowest(p)
        if z < lowest_value:
            lowest_value, lowest_frame = z, frame
    if lowest_value < -1e-5:
        raise ValueError(f"Mimikyu sinks below y=0: {lowest_value:.5f} at {lowest_frame / FPS:.2f}s ({kind})")
    print(f"{kind} floor: min={lowest_value:.5f} at {lowest_frame / FPS:.2f}s")


def add_ground(p):
    import bpy
    bpy.ops.mesh.primitive_plane_add(size=80, location=(0, 0, 0))
    plane = bpy.context.object
    plane.name = "flat ground at y=0"
    mat = bpy.data.materials.new("review ground")
    mat.diffuse_color = (0.30, 0.34, 0.39, 1)
    plane.data.materials.append(mat)


def render_sheet(out):
    import subprocess
    out.mkdir(parents=True, exist_ok=True)
    shots = [("Before", "hold", 0, "side"), ("Half 1 s", "hold", 20, "side"),
             ("Full 2 s", "hold", 40, "side"), ("Late 4.3 s", "hold", 86, "side"),
             ("Release 0.18 s", "release", 3.5, "side"), ("Full rear-above", "hold", 40, "behind")]
    cell_w, cell_h = 480, 390
    montage = ["montage", "-background", "#171b21", "-font", "DejaVu-Sans", "-pointsize", "15"]
    for index, (label, kind, frame, view) in enumerate(shots):
        p = pose(kind, frame)
        eye, look = VIEWS[view]
        p.stage(eye=eye, look=look, width=cell_w, height=cell_h)
        p.scene.camera.data.lens = 58
        add_ground(p)
        path = out / f"mimikyu_{view}_{label.lower().replace(' ', '_')}.png"
        p.scene.render.filepath = str(path)
        import bpy
        bpy.ops.render.render(write_still=True)
        montage.extend(["-label", label, str(path)])
    montage.extend(["-tile", "3x2", "-geometry", f"{cell_w}x{cell_h}+4+4", "-quality", "78",
                    str(out / "hold-review.jpg")])
    subprocess.run(montage, check=True)
    print("review sheet bytes", (out / "hold-review.jpg").stat().st_size)


if __name__ == "__main__":
    p = model()
    hold(p, TURNS, MOVES, PLANTS)
    lift_from_floor(p, WAIT)
    p.write(CLIP, "animation.companions_mimikyu.hold", WAIT)
    p = model()
    release(p, TURNS, MOVES, PLANTS)
    lift_from_floor(p, OUT)
    p.write(CLIP, "animation.companions_mimikyu.release", OUT)
    write_clip("animation.companions_mimikyu.hold", WAIT)
    write_clip("animation.companions_mimikyu.release", OUT, True)
    check_floor("hold")
    check_floor("release")
    if len(sys.argv) > 1:
        render_sheet(Path(sys.argv[1]))
