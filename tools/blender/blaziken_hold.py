"""Blaziken settles into a kickboxer's guard while the trainer holds G.

    python tools/blender/blaziken_hold.py [folder for preview pictures]

Arms cross the chest during the first half of charge, then draw to the hips as
the head feathers rise. The full pose remains alive for the 5.6-second hold.
"""
import json
import math
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).parent))
from pokemon import Pokemon, sample, thin

ROOT = Path(__file__).resolve().parents[2]
CLIP = ROOT / "src/main/resources/assets/companions/bedrock/animations/companions_blaziken.animation.json"
IN, FULL, OUT, WAIT = 0.38, 2.0, 0.35, 5.6

# Guard pose, a low staggered stance, and a proud chest. These are additive to
# Blaziken's ground_idle; the arm route crosses at 0.85 s before the full pose.
FULL_POSE = {
    "waist": (-9, 0, 0),
    "torso": (18, 0, 0),
    "torso2": (12, 0, 0),
    "chest": (-6, 0, 0),
    "neck": (1, 0, 0),
    "leg_left": (12, -3, -22),
    "leg_left2": (-8, 0, 0),
    "leg_right": (14, 5, 22),
    "leg_right2": (-8, 0, 0),
    "foot_left": (4, 0, 0),
    "foot_right": (5, 0, 0),
    "arm_left": (-22, -18, -12),
    "arm_left2": (-18, -10, 60),
    "arm_left3": (8, -4, 10),
    "wrist_left": (8, 0, 0),
    "hand_left": (10, 0, -10),
    "arm_right": (-22, 18, 12),
    "arm_right2": (-18, 10, -60),
    "arm_right3": (8, 4, -10),
    "wrist_right": (8, 0, 0),
    "hand_right": (10, 0, 10),
    "hair_back": (-38, 0, 0),
    "hairpos_left": (-14, 0, 8),
    "hairpos_right": (-14, 0, -8),
    "hair_left": (-18, 0, 7),
    "hair_right": (-18, 0, -7),
}

# The fists meet in front of the sternum before dropping to the hips.
CROSS_POSE = {
    "arm_left": (25, -38, -26), "arm_left2": (-6, -24, 30),
    "arm_left3": (0, -20, 15), "wrist_left": (12, -5, 0),
    "hand_left": (8, 0, -8),
    "arm_right": (25, 38, 26), "arm_right2": (-6, 24, -30),
    "arm_right3": (0, 20, -15), "wrist_right": (12, 5, 0),
    "hand_right": (8, 0, 8),
}
HAIR_BONES = {"hair_back", "hairpos_left", "hairpos_right", "hair_left", "hair_right"}
POSITION_POSE = {"leg_right": (0, 0, -4.0)}


def model(seconds):
    p = Pokemon(ROOT / "local/cobblemon.jar", "0257_blaziken", "ground_idle", model="blaziken_male")
    p.seconds = seconds
    return p


def smooth(u):
    u = max(0.0, min(1.0, u))
    return u * u * (3.0 - 2.0 * u)


def _bones(p):
    return {name: pose for name, pose in FULL_POSE.items() if name in p.bones}


def hold():
    p = model(WAIT)
    bones = _bones(p)
    for n, (bone, pose) in enumerate(bones.items()):
        if bone in HAIR_BONES:
            continue
        inhale = (0, 0, 0) if bone in {"leg_left", "leg_left2", "leg_right", "leg_right2", "foot_left", "foot_right"} else tuple(-0.12 * v for v in pose)
        keys = {0.0: (0, 0, 0), 0.14: inhale, IN: (0, 0, 0)}
        t = IN + 0.12
        while t < WAIT - 0.10:
            power = smooth((t - IN) / (FULL - IN))
            phase = t * (2.6 + (n % 4) * 0.23) + n * 0.73
            tremor = (0.6 + 0.9 * power) * math.sin(phase) if t >= FULL else 0.0
            if bone in {"arm_left", "arm_left2", "arm_left3", "wrist_left", "hand_left",
                        "arm_right", "arm_right2", "arm_right3", "wrist_right", "hand_right"}:
                # Arms cross through the chest, then settle downward to the guard.
                if t < 1.12:
                    pose_now = tuple(v * smooth((t - IN) / (1.12 - IN)) for v in CROSS_POSE[bone])
                elif t < FULL:
                    a = smooth((t - 1.12) / (FULL - 1.12))
                    pose_now = tuple(CROSS_POSE[bone][i] + (pose[i] - CROSS_POSE[bone][i]) * a for i in range(3))
                else:
                    pose_now = pose
                keys[t] = (pose_now[0] + tremor, pose_now[1] + 0.65 * math.sin(phase * 0.8),
                           pose_now[2] + 0.7 * math.cos(phase * 0.7))
            else:
                # The low stance is gradual; the chest arrives ahead of the legs.
                delay = 0.10 if bone in {"leg_left", "leg_left2", "leg_right", "leg_right2", "foot_left", "foot_right"} else 0.0
                grow = smooth((t - IN - delay) / (FULL - IN - delay))
                breath = 1.0 + 0.06 * math.sin(t * 3.0 + n * 0.2) if t >= FULL else 1.0
                keys[t] = (pose[0] * grow * breath + tremor,
                           pose[1] * grow + 0.7 * math.sin(phase * 0.65) * grow,
                           pose[2] * grow + 0.7 * math.cos(phase * 0.7) * grow)
            t += 0.10
        keys[FULL] = pose
        keys[WAIT] = pose
        p.flow(bone, keys)

    for bone, target in POSITION_POSE.items():
        if bone not in p.bones:
            continue
        values = {0.0: (0, 0, 0), IN: (0, 0, 0)}
        t = IN + 0.10
        while t < WAIT - 0.10:
            grow = smooth((t - IN) / (FULL - IN))
            values[t] = tuple(v * grow for v in target)
            t += 0.10
        values[FULL] = target
        values[WAIT] = target
        p.flow(bone, values, what="move")

    # Hair quills rise after the guard locks, each section lagging the one above.
    for bone, amount, delay in (("hair_back", -18, 0.03), ("hairpos_left", -9, 0.06),
                                ("hairpos_right", -9, 0.08), ("hair_left", -10, 0.10),
                                ("hair_right", -10, 0.12)):
        if bone not in p.bones:
            continue
        pose = FULL_POSE[bone]
        values = {0.0: (0, 0, 0), 0.16: (0, 0, 0), 0.62 + delay: (0, 0, 0)}
        t = 0.72 + delay
        while t < WAIT - 0.1:
            grow = smooth((t - (0.62 + delay)) / (FULL - (0.62 + delay)))
            wave = math.sin(t * 2.3 + delay * 8) * (0.5 if t >= FULL else 0.12)
            values[t] = (amount * grow + wave, pose[1] * grow + wave * 0.4, pose[2] * grow - wave * 0.35)
            t += 0.12
        values[FULL] = pose
        values[WAIT] = pose
        p.flow(bone, values)
    return p


def release():
    p = model(OUT)
    for bone, pose in _bones(p).items():
        p.flow(bone, {0.0: pose, OUT: (0, 0, 0)})
    for bone, pose in POSITION_POSE.items():
        if bone in p.bones:
            p.flow(bone, {0.0: pose, OUT: (0, 0, 0)}, what="move")
    return p


def _inject_chest_scale():
    data = json.loads(CLIP.read_text())
    animations = data["animations"]
    hold_bones = animations["animation.companions_blaziken.hold"]["bones"]
    samples = {}
    for frame in range(round(WAIT * 20) + 1):
        t = frame / 20.0
        power = smooth((t - IN) / (FULL - IN))
        samples[f"{t:g}" if frame % 20 else f"{frame // 20}.0"] = [
            round(1 + 0.06 * power, 3), round(1 + 0.035 * power, 3), round(1 + 0.06 * power, 3)]
    scale = thin(samples, 0.0008)
    scale["2.0"] = samples["2.0"]
    hold_bones.setdefault("chest", {})["scale"] = {k: scale[k] for k in sorted(scale, key=float)}

    release_bones = animations["animation.companions_blaziken.release"]["bones"]
    shrink = {}
    for frame in range(round(OUT * 20) + 1):
        t = frame / 20.0
        power = smooth(1.0 - t / OUT)
        shrink[f"{t:g}" if frame % 20 else f"{frame // 20}.0"] = [
            round(1 + 0.06 * power, 3), round(1 + 0.035 * power, 3), round(1 + 0.06 * power, 3)]
    release_bones.setdefault("chest", {})["scale"] = thin(shrink, 0.0008)
    CLIP.write_text(json.dumps(data, indent=1) + "\n")


def _floor():
    import bpy
    bpy.ops.mesh.primitive_plane_add(size=80, location=(0, 0, 0))
    floor = bpy.context.object
    floor.name = "ground at y=0"
    mat = bpy.data.materials.new("ground reference")
    mat.diffuse_color = (0.32, 0.35, 0.38, 1)
    floor.data.materials.append(mat)


if __name__ == "__main__":
    out = Path(sys.argv[1]) if len(sys.argv) > 1 else None
    release().write(CLIP, "animation.companions_blaziken.release")
    p = hold()
    p.write(CLIP, "animation.companions_blaziken.hold")
    _inject_chest_scale()
    print("Wrote hold & release to", CLIP.relative_to(ROOT))
    if out:
        out.mkdir(parents=True, exist_ok=True)
        p.stage(eye=(-7.8, 9.0, 4.3), look=(0, -0.4, 1.95), width=500, height=420)
        p.scene.cycles.samples = 16
        _floor()
        for f in (0, 20, 40, 100):
            p.shoot(f, str(out / f"blaziken_{f:03d}.png"))
        rear = hold()
        rear.stage(eye=(0, -11, 7), look=(0, -0.2, 1.8), width=500, height=420)
        rear.scene.cycles.samples = 16
        _floor()
        rear.shoot(40, str(out / "blaziken_behind.png"))
        above = hold()
        above.stage(eye=(0, -0.4, 12), look=(0, -0.4, 1.8), width=500, height=420)
        above.scene.cycles.samples = 16
        _floor()
        above.shoot(40, str(out / "blaziken_above.png"))
        rel = release()
        rel.stage(eye=(-7.8, 9.0, 4.3), look=(0, -0.4, 1.95), width=500, height=420)
        rel.scene.cycles.samples = 16
        _floor()
        rel.shoot(3, str(out / "blaziken_release.png"))
