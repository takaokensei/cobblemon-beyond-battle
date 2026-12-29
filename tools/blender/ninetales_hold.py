"""Ninetales gathers a move with a proud seated posture and a nine-tail fan.

    python tools/blender/ninetales_hold.py [folder for preview pictures]

The hold reaches full charge at two seconds and stays subtly alive until the
automatic release. The release unwinds the same pose over 0.35 seconds.
"""
import json
import math
import sys
from pathlib import Path
import bpy

sys.path.insert(0, str(Path(__file__).parent))
from pokemon import Pokemon, sample, thin

ROOT = Path(__file__).resolve().parents[2]
CLIP = ROOT / "src/main/resources/assets/companions/bedrock/animations/companions_ninetales.animation.json"
FULL, WAIT, OUT = 2.0, 5.6, 0.35

# Additive degrees/pixels on Ninetales' ground_idle. Root tail bones spread the
# fan; the next segments add a restrained, uneven ripple once it is open.
FINAL = {
    "torso": (-5.0, 0, 0),
    "chest": (-15.0, 0, 0),
    "neck": (5.5, 0, 0),
    "neck2": (3.0, 0, 0),
    "leg_back_left": (16.0, 0, -2.0),
    "leg_back_right": (16.0, 0, 2.0),
    "leg_front_left": (-2.0, 0, 0),
    "leg_front_right": (-2.0, 0, 0),
}
GROUND_LIFT = (0, 0.30, 0)
GROUND_END = (0, 0.10, 0)

# Each root opens in sequence around the central tail. The signs mirror the
# model's left/right roots and are kept moderate to avoid intersections.
TAILS = [
    ("tail_middle", 0, 0),
    ("tail_left1_rotation", 1, 12),
    ("tail_right1_rotation", -1, -12),
    ("tail_left2_rotation", 1, 23),
    ("tail_right2_rotation", -1, -23),
    ("tail_left3_rotation", 1, 34),
    ("tail_right3_rotation", -1, -34),
    ("tail_left4_rotation", 1, 45),
    ("tail_right4_rotation", -1, -45),
]


def model(seconds):
    p = Pokemon(ROOT / "local/cobblemon.jar", "0038_ninetales", "ground_idle")
    p.seconds = seconds
    return p


def _keys(p, bone, values, late=0.0, kind="turn"):
    p.flow(bone, values, late, kind)


def hold():
    p = model(WAIT)
    p.flow("body", {0.0: GROUND_LIFT, WAIT: GROUND_LIFT}, 0, "move")
    # Hindquarters settle first, followed by the chest and neck. The short
    # counter-motion makes the rise read without stepping either paw downward.
    prep = {bone: (pose, "turn") for bone, pose in FINAL.items()}
    delay = {"torso": 0.0, "chest": 0.08, "neck": 0.13,
             "neck2": 0.18, "leg_back_left": 0.03, "leg_back_right": 0.07,
             "leg_front_left": 0.22, "leg_front_right": 0.26}
    for bone, (pose, kind) in prep.items():
        start = {0.0: (0, 0, 0), 0.16: tuple(-0.12 * v for v in pose),
                 0.48 + delay[bone]: (0, 0, 0)}
        t = 0.66 + delay[bone]
        while t < WAIT - 0.12:
            u = max(0.0, min(1.0, (t - (0.48 + delay[bone])) / (FULL - (0.48 + delay[bone]))))
            grow = u * u * (3.0 - 2.0 * u)
            breathe = 0.0 if t < FULL else math.sin(t * 3.1 + delay[bone])
            start[t] = (pose[0] * grow + 0.22 * breathe,
                        pose[1] * grow + 0.22 * math.sin(t * 2.2 + delay[bone]),
                        pose[2] * grow + 0.28 * math.sin(t * 2.6 + delay[bone]))
            t += 0.12
        start[FULL] = pose
        start[WAIT] = pose
        _keys(p, bone, start, 0, kind)

    # The head has no intentional pose change. Cancel the tiny idle drift while
    # holding so the cold, level gaze stays still; the release fades that offset.
    idle_rotation = p.idle.get("head_rotation", {}).get("rotation")
    if idle_rotation is not None:
        base = sample(idle_rotation, 0.0)
        values = {0.0: (0, 0, 0)}
        t = 0.2
        while t < WAIT:
            here = sample(idle_rotation, t)
            values[t] = tuple(base[i] - here[i] for i in range(3))
            t += 0.2
        values[WAIT] = tuple(base[i] - sample(idle_rotation, WAIT)[i] for i in range(3))
        _keys(p, "head_rotation", values)

    for n, (bone, side, spread) in enumerate(TAILS):
        # The opening sweeps from center to the outer tails. After full charge,
        # each tail gets a different phase and frequency so the fan breathes.
        full_pose = (3.0 if n % 2 == 0 else -2.0, side * 3.0, spread)
        opening = 0.28 + n * 0.075
        finish = min(1.90, 0.68 + n * 0.145)
        values = {0.0: (0, 0, 0), 0.18: (0, 0, 0), opening: (0, 0, 0)}
        t = opening + 0.12
        while t < WAIT - 0.10:
            u = max(0.0, min(1.0, (t - opening) / (finish - opening)))
            strength = u * u * (3.0 - 2.0 * u)
            phase = t * (1.6 + n * 0.075) + n * 0.91
            values[t] = (full_pose[0] * strength + (1.25 * math.sin(phase) if t >= FULL else 0.0),
                         full_pose[1] * strength + 1.8 * math.sin(phase * 0.78 + 0.6) * strength,
                         full_pose[2] * strength + ((1.5 + n * 0.12) * math.sin(phase * 0.64) if t >= FULL else 0.0))
            t += 0.14
        values[finish] = full_pose
        values[WAIT] = full_pose
        _keys(p, bone, values)

    # Tail secondary segments make the opened fan continue to ripple after 2s.
    for i in range(1, 5):
        for side_name, s in (("left", 1), ("right", -1)):
            bone = f"tail_{side_name}{i}_{2 if i < 4 else 2}"
            if bone not in p.bones:
                continue
            pose = (0.0, s * (1.5 + i * 0.35), s * (1.0 + i * 0.25))
            vals = {0.0: (0, 0, 0), 0.55 + i * 0.08: tuple(v * 0.25 for v in pose),
                    2.0 + i * 0.04: pose}
            t = 2.12 + i * 0.03
            while t < WAIT - 0.1:
                phase = t * 1.35 + i * 0.82 + (0 if s > 0 else 1.1)
                vals[t] = (0.7 * math.sin(phase), pose[1] + 1.0 * math.sin(phase * 0.8),
                           pose[2] + 0.8 * math.cos(phase * 0.72))
                t += 0.17
            vals[WAIT] = pose
            _keys(p, bone, vals, 0.05 + i * 0.025)
    return p


def release():
    p = model(OUT)
    p.flow("body", {0.0: GROUND_LIFT, OUT: GROUND_END}, 0, "move")
    for bone, pose in FINAL.items():
        p.flow(bone, {0.0: pose, OUT: (0, 0, 0)})
    # The head offset begins at precisely the hold's terminal offset.
    idle_rotation = p.idle.get("head_rotation", {}).get("rotation")
    if idle_rotation is not None:
        base = sample(idle_rotation, 0.0)
        end = tuple(base[i] - sample(idle_rotation, WAIT)[i] for i in range(3))
        p.flow("head_rotation", {0.0: end, OUT: (0, 0, 0)})
    for n, (bone, side, spread) in enumerate(TAILS):
        pose = (3.0 if n % 2 == 0 else -2.0,
                side * 3.0, spread)
        p.flow(bone, {0.0: pose, OUT: (0, 0, 0)})
    for i in range(1, 5):
        for side_name, s in (("left", 1), ("right", -1)):
            bone = f"tail_{side_name}{i}_2"
            if bone in p.bones:
                pose = (0.0, s * (1.5 + i * 0.35), s * (1.0 + i * 0.25))
                p.flow(bone, {0.0: pose, OUT: (0, 0, 0)})
    return p


def _inject_chest_scale():
    data = json.loads(CLIP.read_text())
    animations = data["animations"]
    hold_bones = animations["animation.companions_ninetales.hold"]["bones"]
    samples = {}
    for frame in range(round(WAIT * 20) + 1):
        t = frame / 20.0
        u = max(0.0, min(1.0, (t - 0.48) / (FULL - 0.48)))
        power = u * u * (3.0 - 2.0 * u)
        samples[f"{t:g}" if frame % 20 else f"{frame // 20}.0"] = [
            round(1 + 0.05 * power, 3), round(1 + 0.025 * power, 3), round(1 + 0.05 * power, 3)]
    scale = thin(samples, 0.0008)
    scale["2.0"] = samples["2.0"]
    hold_bones.setdefault("chest", {})["scale"] = {k: scale[k] for k in sorted(scale, key=float)}

    release_bones = animations["animation.companions_ninetales.release"]["bones"]
    shrink = {}
    for frame in range(round(OUT * 20) + 1):
        t = frame / 20.0
        u = max(0.0, min(1.0, 1.0 - t / OUT))
        power = u * u * (3.0 - 2.0 * u)
        shrink[f"{t:g}" if frame % 20 else f"{frame // 20}.0"] = [
            round(1 + 0.05 * power, 3), round(1 + 0.025 * power, 3), round(1 + 0.05 * power, 3)]
    release_bones.setdefault("chest", {})["scale"] = thin(shrink, 0.0008)
    CLIP.write_text(json.dumps(data, indent=1) + "\n")


def _floor():
    bpy.ops.mesh.primitive_plane_add(size=80, location=(0, 0, 0))
    floor = bpy.context.object
    floor.name = "ground at y=0"
    mat = bpy.data.materials.new("ground reference")
    mat.diffuse_color = (0.32, 0.35, 0.38, 1)
    floor.data.materials.append(mat)


if __name__ == "__main__":
    out = Path(sys.argv[1]) if len(sys.argv) > 1 else None
    release().write(CLIP, "animation.companions_ninetales.release")
    p = hold()
    p.write(CLIP, "animation.companions_ninetales.hold")
    _inject_chest_scale()
    print("Wrote hold & release to", CLIP.relative_to(ROOT))
    if out:
        out.mkdir(parents=True, exist_ok=True)
        p.stage(eye=(-12, -2.2, 4.2), look=(0, -0.05, 1.8), width=560, height=420)
        p.scene.cycles.samples = 20
        _floor()
        for f in (0, 20, 40, 112):
            p.shoot(f, str(out / f"ninetales_{f:03d}.png"))
        rel = release()
        rel.stage(eye=(-12, -2.2, 4.2), look=(0, -0.05, 1.8), width=560, height=420)
        rel.scene.cycles.samples = 20
        _floor()
        rel.shoot(3, str(out / "ninetales_release.png"))
