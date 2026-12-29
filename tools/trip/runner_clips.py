"""Blender 4.3: blender -b -t 3 -P tools/trip/runner_clips.py -- local/cobblemon.jar /tmp/runner-poses

Build six original full-body Bedrock clips. Only control curves are exported.
The optional render directory is disposable. No source model is saved.
"""
import math
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
sys.path.insert(0, str(ROOT / "tools/blender"))
from pokemon import Pokemon

OUT = ROOT / "src/main/resources/assets/companions/bedrock/animations"
TAU = math.tau


def angle(y, z):
    return math.degrees(math.atan2(z, y))


def plant(p, limb, side, height, reach, lift, roll):
    """Solve the shoulder and elbow in the sagittal plane, then level the sole."""
    dog = p.name == "arcanine"
    fore = limb == "front"
    thigh = f"leg_{limb}_{side}"
    shin = thigh + "2"
    last = thigh + "3"
    foot = f"foot_{limb}_{side}" if dog else last
    a = p.rest[shin][0]
    b = p.rest[foot if dog and fore else last][0]
    y = height - lift
    z = reach
    if dog and not fore:
        # The hock points back, the metatarsus down and slightly forward.
        pastern = p.rest[foot][0]
        pitch = -0.38 * roll
        r = math.radians(pitch)
        y -= pastern.y * math.cos(r) - pastern.z * math.sin(r)
        z -= pastern.z * math.cos(r) + pastern.y * math.sin(r)
    la, lb = math.hypot(a.y, a.z), math.hypot(b.y, b.z)
    span = math.hypot(y, z)
    # Reach beyond a straight leg comes from the shoulder, never from a stretched shin.
    ratio = min(1, (la + lb - 0.02) / span)
    offset = (0, -y * (1 - ratio), z * (1 - ratio))
    span *= ratio
    bend = 1 if a.z > 0 else -1
    alpha = math.acos(max(-1, min(1, (la*la + span*span - lb*lb) / (2*la*span))))
    beta = math.acos(max(-1, min(1, (lb*lb + span*span - la*la) / (2*lb*span))))
    upper = angle(y, z) + bend * math.degrees(alpha) - angle(a.y, a.z)
    lower = angle(y, z) - bend * math.degrees(beta) - angle(b.y, b.z)
    yield thigh, upper - p.rest[thigh][1][0], offset
    yield shin, lower - upper - p.rest[shin][1][0], None
    if dog and not fore:
        yield last, pitch - lower - p.rest[last][1][0], None
        lower = pitch
    yield foot, roll - lower - p.rest[foot][1][0], None


def stride(t, fore, left, dog, speed):
    # Stagger each pair. A planted foot travels back by exactly the nominal root travel.
    delay = (3.5 if fore else 0.5) + (0 if left else 1)
    phase = (t - delay + 0.65) % 6
    if phase <= 1.3:
        return (phase - 0.65) * speed, 0, 0
    u = (phase - 1.3) / 4.7
    arc = math.sin(math.pi * u)
    return (0.65 * speed * math.cos(math.pi * u) + 4 * math.sin(TAU * u),
            arc * (6.2 if dog else 5.4), arc * (32 if fore else -24))


def build(jar, model, clip, frames, preview):
    p = Pokemon(jar, model)
    p.idle = {}  # Primary clips replace walking, so solve from the rig rest pose.
    dog = p.name == "arcanine"
    start, stop = clip == "start", clip == "brake"
    for f in range(frames + 1):
        t = f / 20
        cycle = f - 2 if start else f
        def wave(lag=0):
            return math.sin(TAU * (cycle - lag) / 6)
        def pulse(at, width):
            return math.exp(-((f - at) / width)**2)
        crouch = pulse(2, 1.45) if start else 0
        brace = pulse(3, 2.0) if stop and f else 0
        run = max(0, min(1, (f - 2) / 5)) if start else max(0, 1 - f / 2) if stop else 1
        rise = run * (0.35 + 1.1 * wave(0.65)) - 2.2 * crouch - 2.5 * brace
        lean = 9 * crouch - 14 * brace + run * (6 if dog else 4) * wave(1.7)
        p.key("body", t, move=(0, rise, 0))
        def turn(bone, x, yaw=0):
            p.key(bone, t, turn=(x, yaw, 0))
        turn("torso", lean)
        if dog:
            turn("upper_torso", 6 * crouch - 6 * brace + run * 3 * wave(2.1))
        turn("neck", run * ((17 if dog else 26) + 7 * wave(2.5)) + 12 * crouch - 4 * brace)
        turn("head", -lean * 0.7 - run * (13 + 6 * wave(2.9)) + 8 * brace)
        turn("tail", -run * ((24 if dog else 12) + 10 * wave(3.2)) + 19 * brace, run * 6 * wave(1))
        if dog:
            turn("tail2", run * 14 * wave(4.0) - 12 * brace)
            turn("jaw", run * 9 + 5 * brace)
        else:
            turn("fire_mane", -run * (14 + 8 * wave(3.6)))
        for left in (True, False):
            side = "left" if left else "right"
            turn("ear_" + side, -run * (18 + 6 * wave(3.1)) + 12 * brace)
            for fore in (True, False):
                limb = "front" if fore else "back"
                # Pivot height above the sole, in Bedrock pixels.
                height = (13.5 if fore else 14.25) if dog else (12.5 if fore else 11.75)
                bias = (0 if fore else 3.5) if dog else (0 if fore else 1.5)
                reach, lift, roll = stride(cycle, fore, left, dog, 12.0 if dog else 13.0)
                reach = bias + run * reach
                lift *= run
                if stop and f:
                    # Stagger the catches. Sweep back as the root slows, lift to recover.
                    age = f - (1 if fore else 2) - (0 if left else 1)
                    sweep = (-6, 1, 5, 7, 4, 1) if fore else (-4, 1, 4, 5, 3, 1)
                    reach = bias + (sweep[age] if 0 <= age < 6 else -4 if age < 0 else 0)
                    lift = 3 if age < 0 else 2.5 if age in (4, 5) else 0
                    roll = 0
                for bone, pitch, move in plant(p, limb, side, height + rise, reach, lift, run * roll):
                    p.key(bone, t, turn=(pitch, 0, 0), move=move)
    if clip == "gallop":
        for limb, first in (("front", 3), ("back", 0)):
            for side, delay in (("left", 0), ("right", 1)):
                foot = f"foot_{limb}_{side}" if dog else f"leg_{limb}_{side}3"
                p.pose(first + delay)
                before = p.bones[foot].matrix_world.translation.copy()
                p.pose(first + delay + 1)
                delta = (p.bones[foot].matrix_world.translation - before) * 16
                speed = 12 if dog else 13
                sole = (2 if limb == "front" else 1.5) if dog else 1.25
                if max(abs(delta.y + speed), abs(delta.z), abs(before.z * 16 - sole)) > 0.01:
                    raise ValueError(f"{model} {foot} missed ground contact: {delta}")
                print(model, foot, "support", delta, before.z * 16)
    p.write(OUT / f"companions_{p.name}.animation.json", f"animation.companions_{p.name}.{clip}", frames / 20)
    if preview:
        p.stage(eye=(-6.5, 0.45, 1.2), look=(0, 0, 1.1), width=400, height=280)
        p.scene.cycles.samples = 2
        for frame in ([2, 5] if start else [1, 3, 5] if not stop else [3, 6]):
            p.shoot(frame, str(preview / f"{p.name}-{clip}-{frame}.png"))


if __name__ == "__main__":
    args = sys.argv[sys.argv.index("--") + 1:]
    preview = Path(args[1]) if len(args) > 1 else None
    if preview:
        preview.mkdir(parents=True, exist_ok=True)
    for model in ("0059_arcanine", "0078_rapidash"):
        for clip, frames in (("start", 8), ("gallop", 12), ("brake", 9)):
            build(Path(args[0]), model, clip, frames, preview)
