"""Greninja sinks into a low charge stance with one hand planted and the other drawn back.

    python tools/blender/greninja_hold.py [folder for preview pictures]

The 5.6 second hold reaches its strongest stance at 2 seconds and keeps a staggered body tremor alive.
The 0.35 second release rises out of that exact pose as the move begins.
"""
import math
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).parent))
from pokemon import Pokemon

ROOT = Path(__file__).resolve().parents[2]
CLIP = ROOT / "src/main/resources/assets/companions/bedrock/animations/companions_greninja.animation.json"
IN, FULL, OUT, WAIT = 0.34, 2.0, 0.35, 5.6

# Angles are additive to ground_idle. The planted right arm arrives after the torso;
# the left arm then sweeps back so the two hands have different jobs in the pose.
POSES = {
    "body_spin_move": ((0.0, 4.0, 0.0), 0.05, 0.00, "move"),
    "torso": ((42.0, 0.0, 0.0), 0.55, 0.00, "turn"),
    "torso2": ((15.0, 0.0, 0.0), 0.4, 0.04, "turn"),
    "torso3": ((15.0, 0.0, 0.0), 0.45, 0.08, "turn"),
    "neck": ((-13.0, 0.0, 0.0), 0.4, 0.14, "turn"),
    "head_angle": ((-6.0, 0.0, 0.0), 0.55, 0.18, "turn"),
    "arm_right": ((0.0, -42.0, 0.0), 0.8, 0.30, "turn"),
    "arm_right2": ((0.0, 38.0, 0.0), 1.0, 0.38, "turn"),
    "hand_right": ((90.0, 0.0, 0.0), 0.12, 0.42, "turn"),
    "hand_right_move": ((0.0, -15.0, 0.0), 0.12, 0.42, "move"),
    "arm_left": ((0.0, 45.0, -32.0), 0.85, 0.46, "turn"),
    "arm_left2": ((0.0, -38.0, -30.0), 1.05, 0.58, "turn"),
    "hand_left": ((90.0, 14.0, 0.0), 0.12, 0.64, "turn"),
    "hand_left_move": ((0.0, 0.0, 3.0), 0.10, 0.68, "move"),
    "leg_left": ((12.0, 0.0, -32.0), 0.45, 0.10, "turn"),
    "knee_left": ((48.0, 0.0, 0.0), 0.55, 0.18, "turn"),
    "leg_left2": ((-18.0, 0.0, 0.0), 0.3, 0.24, "turn"),
    "foot_left": ((-10.0, 0.0, 0.0), 0.18, 0.28, "turn"),
    "leg_right": ((-9.0, 0.0, 32.0), 0.4, 0.12, "turn"),
    "knee_right": ((52.0, 0.0, 0.0), 0.6, 0.20, "turn"),
    "leg_right2": ((-18.0, 0.0, 0.0), 0.3, 0.26, "turn"),
    "foot_right": ((-10.0, 0.0, 0.0), 0.18, 0.30, "turn"),
}


def _bone(key):
    return key[:-5] if key.endswith("_move") else key


def model(seconds):
    p = Pokemon(ROOT / "local/cobblemon.jar", "0658_greninja", "ground_idle")
    p.seconds = seconds
    return p


def _smooth(value):
    value = max(0.0, min(1.0, value))
    return value * value * (3.0 - 2.0 * value)


def _power(t, late):
    # Half strength at 1 s, full strength at 2 s, with delayed limbs arriving after the chest.
    start = 0.20 + late
    half = max(start + 0.01, 1.0 + late * 0.35)
    peak = FULL
    if t <= start:
        return 0.0
    if t <= half:
        return 0.5 * _smooth((t - start) / (half - start))
    if t <= peak:
        return 0.5 + 0.5 * _smooth((t - half) / (peak - half))
    return 1.0


def hold():
    p = model(WAIT)
    for index, (key, (pose, shake, late, what)) in enumerate(POSES.items()):
        bone = _bone(key)
        # Keep the feet on their idle marks through the first two ticks; the charge
        # gathers from there instead of dipping a toe below the floor in anticipation.
        initial = (0.0, 0.5, 0.0) if key == "body_spin_move" else (0.0, 0.0, 0.0)
        keys = {0.0: initial, 0.12: initial}
        t = 0.20 + late
        while t < FULL - 0.02:
            power = _power(t, late)
            phase = t * 3.1 + index * 0.89
            pulse = 0.0
            breath = 1.0 + 0.035 * math.sin(t * 1.8 + index * 0.4)
            offset = 0.5 * (1.0 - power) if key == "body_spin_move" else 0.0
            keys[round(t, 3)] = tuple(v * power * breath + (offset if axis == 1 else 0.0) + pulse
                                      for axis, v in enumerate(pose))
            t += 0.07
        keys[FULL] = pose
        t = FULL + 0.07
        while t < WAIT - 0.06:
            phase = t * 3.1 + index * 0.89
            pulse = shake * math.sin(phase) + shake * 0.38 * math.sin(phase * 1.67 + 0.7)
            breath = 1.0 + 0.035 * math.sin(t * 1.8 + index * 0.4)
            keys[round(t, 3)] = tuple(v * breath + pulse for v in pose)
            t += 0.07
        keys[WAIT] = pose
        p.flow(bone, keys, 0, what)
    return p


def release():
    p = model(OUT)
    for key, (pose, _, _, what) in POSES.items():
        p.flow(_bone(key), {0.0: pose, 0.07: tuple(v * 0.92 for v in pose),
                            0.16: tuple(v * 0.64 for v in pose),
                            0.24: tuple(v * 0.30 for v in pose), OUT: (0.0, 0.0, 0.0)}, 0, what)
    return p


if __name__ == "__main__":
    release().write(CLIP, "animation.companions_greninja.release")
    p = hold()
    p.write(CLIP, "animation.companions_greninja.hold")
    print("Wrote hold & release to", CLIP.relative_to(ROOT))
    if len(sys.argv) > 1:
        out = Path(sys.argv[1])
        out.mkdir(parents=True, exist_ok=True)
        p.stage(eye=(6, 8, 4), look=(0, 0, 1.2), width=600, height=480)
        for frame in (0, 20, 40, 70, 112):
            p.shoot(frame, str(out / f"greninja_hold_{frame:03d}.png"))
        rear = hold()
        rear.stage(eye=(7, -8, 7), look=(0, 0, 1.2), width=600, height=480)
        rear.shoot(40, str(out / "greninja_hold_rear.png"))
        r = release()
        r.stage(eye=(6, 8, 4), look=(0, 0, 1.2), width=600, height=480)
        r.shoot(3.5, str(out / "greninja_release_half.png"))
