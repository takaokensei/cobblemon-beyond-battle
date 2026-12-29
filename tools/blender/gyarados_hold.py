"""Gyarados coils upward into a furious, shaking charge and snaps back on release.

    python tools/blender/gyarados_hold.py [folder for preview pictures]

The 5.6-second hold reaches full force at two seconds and keeps moving until the last key.
The 0.35-second release starts at that exact full pose and unwinds while Hydro Pump begins.
"""
import math
import sys
from pathlib import Path
sys.path.insert(0, str(Path(__file__).parent))
from pokemon import Pokemon

ROOT = Path(__file__).resolve().parents[2]
CLIP = ROOT / "src/main/resources/assets/companions/bedrock/animations/companions_gyarados.animation.json"
IN, FULL, WAIT, OUT = 0.38, 2.0, 5.6, 0.35
LIFTS = {"body": 12.0, "neck1": 1.0, "neck2": 1.5, "neck3": 2.0, "neck4": 2.0, "neck5": 1.5, "head": 1.0}

# Absolute added rotations at full charge. Adjacent values change gradually so the
# long chain arches as a continuous serpent instead of folding at one joint.
POSES = {
    "body": ((0, 0, 0), 0.0, 0.00),
    "neck1": ((-12, 0, -3), 1.5, 0.02),
    "neck2": ((-17, 0, -2), 1.7, 0.04),
    "neck3": ((-20, 0, 1), 1.9, 0.06),
    "neck4": ((-16, 0, 3), 2.0, 0.08),
    "neck5": ((-12, 0, 2), 2.2, 0.10),
    "head": ((-12, 0, 0), 2.8, 0.12),
    "segment": ((0, 0, 2), 0.4, 0.05),
    "segment2": ((0, 0, 3), 0.5, 0.07),
    "segment3": ((0, 0, 4), 0.6, 0.09),
    "segment4": ((0, 0, 3), 0.6, 0.11),
    "segment5": ((0, 0, 1), 0.6, 0.13),
    "segment6": ((0, 0, -2), 0.6, 0.15),
    "segment7": ((0, 0, -3), 0.6, 0.17),
    "segment8": ((0, 0, -3), 0.5, 0.19),
    "segment9": ((0, 0, -2), 0.5, 0.21),
    "tail1": ((0, 0, 0), 0.5, 0.23),
    "tail2": ((0, 0, 2), 0.5, 0.25),
    "tail3": ((0, 0, 3), 0.5, 0.27),
    "head_left_fin": ((-8, -20, 24), 2.2, 0.14),
    "head_right_fin": ((-8, 20, -24), 2.2, 0.14),
    "neck_spine1": ((0, 0, 8), 1.4, 0.11),
    "neck_spine2": ((0, 0, 8), 1.4, 0.09),
    "neck_spine3": ((0, 0, -8), 1.2, 0.11),
    "neck_spine4": ((0, 0, -8), 1.2, 0.16),
}


def model(seconds):
    p = Pokemon(ROOT / "local/cobblemon.jar", "0130_gyarados", "ground_idle", model="gyarados_male")
    p.seconds = seconds
    return p


def strength(t, late=0.0):
    start = IN + late
    u = max(0.0, min(1.0, (t - start) / (FULL - start)))
    return u * u * (3 - 2 * u)


def hold():
    p = model(WAIT)
    for idx, (bone, (pose, shake, late)) in enumerate(POSES.items()):
        keys = {0.0: (0, 0, 0), IN: tuple(-0.12 * v for v in pose)}
        t = IN + 0.08
        step = 0
        while t < WAIT:
            power = strength(t, late)
            # Half charge is distinct from full charge; after two seconds the
            # pose stays at full strength while phase-shifted tremors keep it alive.
            phase = step * 1.72 + idx * 0.83
            tremor = 1.8 * shake * (0.22 + 0.78 * power) * (1 if step % 2 else -1)
            keys[round(t, 3)] = tuple(
                pose[axis] * power + tremor * (1.0 if axis == 0 else 0.55 * math.sin(phase + axis))
                for axis in range(3)
            )
            t += 0.08
            step += 1
        keys[WAIT] = pose
        keys[round(FULL - late, 3)] = pose
        p.flow(bone, keys, late)

    # Lift the chest and let the neck arrive upward in sequence as the coils draw tight.
    for idx, (bone, lift) in enumerate(LIFTS.items()):
        base = 4.0 if bone == "body" else 0.0
        keys = {0.0: (0, base, 0), IN: (0, base, 0)}
        t = IN + 0.08
        while t < WAIT:
            power = strength(t, 0.04 * idx)
            keys[round(t, 3)] = (0, base + (lift - base) * power, 0)
            t += 0.08
        keys[WAIT] = (0, lift, 0)
        keys[round(FULL - 0.04 * idx, 3)] = (0, lift, 0)
        p.flow(bone, keys, 0.04 * idx, "move")

    # The jaw and its teeth travel together: no gaps open between the parts.
    p.flow("jaw", {0.0: (0, 0, 0), IN: (4, 0, 0), 0.95: (15, 0, 0), FULL: (25, 0, 0), WAIT: (25, 0, 0)})
    p.flow("jaw2", {0.0: (0, 0, 0), IN: (2, 0, 0), 0.95: (7, 0, 0), FULL: (12, 0, 0), WAIT: (12, 0, 0)})
    return p


def release():
    p = model(OUT)
    for bone, (pose, _, _) in POSES.items():
        p.flow(bone, {0.0: pose, OUT: (0, 0, 0)})
    for bone, lift in LIFTS.items():
        end = 4.0 if bone == "body" else 0.0
        p.flow(bone, {0.0: (0, lift, 0), OUT: (0, end, 0)}, what="move")
    p.flow("jaw", {0.0: (25, 0, 0), OUT: (0, 0, 0)})
    p.flow("jaw2", {0.0: (12, 0, 0), OUT: (0, 0, 0)})
    return p


def _inject_scale(clip_name, release_clip=False):
    import json
    data = json.loads(CLIP.read_text())
    samples = {}
    frames = round((OUT if release_clip else WAIT) * 20)
    for f in range(frames + 1):
        t = f / 20
        if release_clip:
            u = max(0.0, 1.0 - t / OUT)
            power = u * u * (3 - 2 * u)
        else:
            power = strength(t)
            if t > FULL and t < WAIT:
                power = min(1.0, max(0.94, 1.0 + 0.025 * math.sin((t - FULL) * 8.0)))
            if f == frames:
                power = 1.0
        stamp = f"{t:g}" if f % 20 else f"{f // 20}.0"
        # Gentle chest swell; the 1.0-second pose is visibly smaller than full force.
        samples[stamp] = [round(1 + 0.04 * power, 3), round(1 + 0.05 * power, 3), round(1 + 0.04 * power, 3)]
    data["animations"][clip_name]["bones"].setdefault("neck5", {})["scale"] = samples
    CLIP.write_text(json.dumps(data, indent=1) + "\n")


def scale_at(t, release_clip=False):
    if release_clip:
        u = max(0.0, 1.0 - t / OUT)
        power = u * u * (3 - 2 * u)
    else:
        power = strength(t)
        if t > FULL and t < WAIT:
            power = min(1.0, max(0.94, 1.0 + 0.025 * math.sin((t - FULL) * 8.0)))
        if abs(t - WAIT) < 1e-6:
            power = 1.0
    return (1 + 0.04 * power, 1 + 0.05 * power, 1 + 0.04 * power)


if __name__ == "__main__":
    r = release()
    r.write(CLIP, "animation.companions_gyarados.release")
    _inject_scale("animation.companions_gyarados.release", release_clip=True)
    p = hold()
    p.write(CLIP, "animation.companions_gyarados.hold")
    _inject_scale("animation.companions_gyarados.hold")
    print("Wrote hold & release to", CLIP.relative_to(ROOT))
    if len(sys.argv) > 1:
        out = Path(sys.argv[1])
        out.mkdir(parents=True, exist_ok=True)
        p.stage(eye=(-14, 10, 5), look=(0, 0.0, 2.5), width=420, height=560)
        for f in (0, 20, 40, 80, 112):
            p.bones["neck5"].scale = scale_at(f / 20)
            p.shoot(f, str(out / f"gyarados_{f:03d}.png"))
        q = release()
        q.stage(eye=(-14, 10, 5), look=(0, 0.0, 2.5), width=420, height=560)
        q.bones["neck5"].scale = scale_at(7 / 20, release_clip=True)
        q.shoot(7, str(out / "gyarados_release.png"))
