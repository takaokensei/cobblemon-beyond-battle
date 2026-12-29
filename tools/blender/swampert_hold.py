"""Swampert braces low on both fists as it charges Hydro Pump.

`hold` plays while the trainer holds the order. `release` returns to ground idle as Hydro Pump starts.

    python tools/blender/swampert_hold.py [preview folder]
"""
import math
import json
import sys
from pathlib import Path
import bpy
sys.path.insert(0, str(Path(__file__).parent))
from pokemon import Pokemon

ROOT = Path(__file__).resolve().parents[2]
CLIP = ROOT / "src/main/resources/assets/companions/bedrock/animations/companions_swampert.animation.json"
IN, FULL, OUT = 0.38, 2.0, 0.35
WAIT = 5.6

# Keep the body compact and planted while the fists take the load. Swampert's
# two arm chains spread the shoulder motion into the broad hands on the ground.
POSES = {
    "body": ((8, 0, 0), 0.45, 0.0, "turn"),
    "torso": ((-13, 0, 0), 0.7, 0.0, "turn"),
    "chest": ((-7, 0, 0), 0.75, 0.02, "turn"),
    "chest2": ((-5, 0, 0), 0.65, 0.04, "turn"),
    "neck": ((-8, 0, 0), 0.65, 0.03, "turn"),
    "head": ((-18, 0, 0), 0.8, 0.05, "turn"),
    "tail_base": ((12, 0, 0), 0.55, 0.03, "turn"),
    "tail": ((18, 0, 0), 0.7, 0.07, "turn"),
    "tail_base2": ((8, 0, 0), 0.5, 0.08, "turn"),
}
for side, sign in (("left", -1), ("right", 1)):
    POSES[f"arm_{side}"] = ((-42, 14 * sign, 0), 0.75, 0.03, "turn")
    POSES[f"arm_{side}2"] = ((-28, 8 * sign, 0), 0.8, 0.05, "turn")
    POSES[f"arm_{side}3"] = ((-20, 0, 0), 0.75, 0.07, "turn")
    POSES[f"wrist_{side}"] = ((-14, 0, 0), 0.8, 0.08, "turn")
    POSES[f"hand_{side}"] = ((-12, 0, 0), 0.9, 0.09, "turn")
    POSES[f"fingers_{side}"] = ((15, 0, 0), 0.45, 0.10, "turn")
    for finger in ("front", "middle", "back"):
        POSES[f"finger_{finger}_{side}"] = ((15, 0, 0), 0.5, 0.11, "turn")
        POSES[f"finger_{finger}_{side}2"] = ((8, 0, 0), 0.4, 0.12, "turn")
    POSES[f"leg_{side}"] = ((12, 8 * sign, 0), 0.35, 0.02, "turn")
    POSES[f"leg_{side}2"] = ((-8, 0, 0), 0.3, 0.04, "turn")
    POSES[f"leg_{side}3"] = ((4, 0, 0), 0.3, 0.06, "turn")
    POSES[f"foot_{side}"] = ((-4, 0, 0), 0.3, 0.07, "turn")
    for spike in ("front", "middle", "back"):
        POSES[f"check_{side}_spike_{spike}"] = ((9, 0, 0), 0.35, 0.06, "turn")


def model(seconds):
    p = Pokemon(ROOT / "local/cobblemon.jar", "0260_swampert", "ground_idle")
    p.seconds = seconds
    return p


def hold():
    p = model(WAIT)
    for n, (bone, (pose, shake, late, what)) in enumerate(POSES.items()):
        keys = {0: (0, 0, 0), 0.12: tuple(-0.10 * v for v in pose), IN: pose}
        t, i = IN + 0.12, 0
        while t < WAIT - 0.1:
            grow = min(1.0, (t - IN) / (FULL - IN))
            jolt = shake * (0.16 + 0.84 * grow) * (1 if i % 2 else -1)
            breath = 1.0 + 0.12 * grow + 0.04 * math.sin(t * 3.4)
            keys[t] = (pose[0] * breath + jolt,
                       pose[1] * breath + jolt * 0.35 * math.sin(i * 1.7 + n),
                       pose[2] * breath + jolt * 0.3 * math.cos(i * 2.1 + n))
            t, i = t + 0.14, i + 1
        keys[WAIT] = pose
        p.flow(bone, keys, late, what)
    p.flow("body", {0: (0, 0, 0), IN: (0, 0, 0), WAIT: (0, 0, 0)}, 0, "move")
    p.flow("arms", {0: (0, 0, 0), IN: (0, -7, 0), WAIT: (0, -7, 0)}, 0, "move")
    p.flow("chest2", {0: (0, 0, 0), IN: (0, -1, 0), WAIT: (0, -1, 0)}, 0, "move")
    p.flow("swampert", {0: (0, 3.1, 0), WAIT: (0, 3.1, 0)}, 0, "move")
    p.flow("jaw", {0: (0, 0, 0), 1.45: (0, 0, 0), 1.60: (24, 0, 0), WAIT: (24, 0, 0)}, 0, "turn")
    return p


def release():
    p = model(OUT)
    for bone, (pose, _, _, what) in POSES.items():
        p.flow(bone, {0: pose, OUT: (0, 0, 0)}, 0, what)
    p.flow("body", {0: (0, 0, 0), OUT: (0, 0, 0)}, 0, "move")
    p.flow("arms", {0: (0, -7, 0), OUT: (0, 0, 0)}, 0, "move")
    p.flow("chest2", {0: (0, -1, 0), OUT: (0, 0, 0)}, 0, "move")
    p.flow("swampert", {0: (0, 3.1, 0), OUT: (0, 3.1, 0)}, 0, "move")
    p.flow("jaw", {0: (24, 0, 0), OUT: (0, 0, 0)}, 0, "turn")
    return p


def swell(t, releasing=False):
    if releasing:
        u = min(1.0, t / OUT)
        amount = 1.0 - u * u * (3.0 - 2.0 * u)
    else:
        u = min(1.0, max(0.0, t / FULL))
        amount = u * u * (3.0 - 2.0 * u)
        if t > FULL:
            amount = 1.0 + 0.025 * math.sin((t - FULL) / (WAIT - FULL) * math.tau)
    return amount


def scale_pose(p, t, releasing=False):
    amount = swell(t, releasing)
    for bone, width, height, depth in (("arms", 0.10, 0.035, 0.10), ("chest2", 0.06, 0.08, 0.06)):
        p.bones[bone].scale = (1 + width * amount, 1 + height * amount, 1 + depth * amount)
    bpy.context.view_layer.update()


def inject_scales():
    data = json.loads(CLIP.read_text(encoding="utf8"))
    for clip_name, seconds, releasing in (("animation.companions_swampert.hold", WAIT, False),
                                          ("animation.companions_swampert.release", OUT, True)):
        frames = round(seconds * 20)
        bones = data["animations"][clip_name]["bones"]
        for bone, dims in (("arms", (0.10, 0.035, 0.10)), ("chest2", (0.06, 0.08, 0.06))):
            samples = {}
            for frame in range(frames + 1):
                t = frame / 20
                amount = swell(t, releasing)
                stamp = f"{t:g}" if frame % 20 else f"{frame // 20}.0"
                samples[stamp] = [round(1 + value * amount, 3) for value in dims]
            bones.setdefault(bone, {})["scale"] = samples
    CLIP.write_text(json.dumps(data, indent=1) + "\n", encoding="utf8")


def floor_min(p, frame, releasing=False):
    p.pose(frame)
    scale_pose(p, frame / 20.0, releasing)
    verts = ((obj.matrix_world @ vert.co).z for obj in p.scene.objects if obj.type == "MESH" for vert in obj.data.vertices)
    return min(verts)


if __name__ == "__main__":
    release().write(CLIP, "animation.companions_swampert.release")
    p = hold()
    p.write(CLIP, "animation.companions_swampert.hold")
    inject_scales()
    print("Wrote hold & release to", CLIP.relative_to(ROOT))
    if len(sys.argv) > 1:
        out = Path(sys.argv[1])
        out.mkdir(parents=True, exist_ok=True)
        p.stage(eye=(-6.1, 3.5, 2.1), look=(0, 0, 1.25), width=420, height=360)
        for f in (0, 20, 40, 100, 112):
            scale_pose(p, f / 20)
            p.shoot(f, str(out / f"swampert_{f:03d}.png"))
        print("Hold minimum mesh height", min(floor_min(p, f) for f in range(113)))
        p.stage(eye=(5.5, -6.0, 5.0), look=(0, 0.0, 1.0), width=420, height=360)
        scale_pose(p, 2.0)
        p.shoot(40, str(out / "swampert_rear.png"))
        q = release()
        q.stage(eye=(-6.1, 3.5, 2.1), look=(0, 0, 1.25), width=420, height=360)
        for f in (0, 3, 7):
            scale_pose(q, f / 20, True)
            q.shoot(f, str(out / f"swampert_release_{f:03d}.png"))
        print("Release minimum mesh height", min(floor_min(q, f, True) for f in range(8)))
