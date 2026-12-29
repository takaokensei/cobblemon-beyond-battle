"""Rhydon digs in, scrapes the ground and rises with its arms and horn high.

    python tools/blender/rhydon_hold.py [folder for preview pictures]

The 5.6 second hold reaches the raised stance at 2 seconds. The 0.35 second release
undoes the pose as Rock Slide begins, with both clips additive to ground_idle.
"""
import math
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).parent))
from pokemon import Pokemon

ROOT = Path(__file__).resolve().parents[2]
CLIP = ROOT / "src/main/resources/assets/companions/bedrock/animations/companions_rhydon.animation.json"
FULL, OUT, WAIT = 2.0, 0.35, 5.6

# key: (raised pose, early dig accent, tremble, delay, channel kind).
POSES = {
    "torso": ((-12.0, 0.0, 0.0), (20.0, 0.0, 0.0), 0.9, 0.00, "turn"),
    "upper_torso": ((-14.0, 0.0, 0.0), (15.0, 0.0, 0.0), 0.8, 0.03, "turn"),
    "head": ((-23.0, 0.0, 0.0), (10.0, 0.0, 0.0), 1.0, 0.08, "turn"),
    "tail": ((18.0, 0.0, 0.0), (12.0, 0.0, 0.0), 0.8, 0.04, "turn"),
    "tail2": ((14.0, 0.0, 0.0), (8.0, 0.0, 0.0), 1.1, 0.08, "turn"),
    "tail3": ((10.0, 0.0, 0.0), (5.0, 0.0, 0.0), 1.4, 0.12, "turn"),
    "tail4": ((6.0, 0.0, 0.0), (2.0, 0.0, 0.0), 1.8, 0.16, "turn"),
    "jaw": ((12.0, 0.0, 0.0), (0.0, 0.0, 0.0), 0.25, 0.12, "turn"),
    "left_shoulder": ((0.0, -75.0, -90.0), (0.0, 0.0, 12.0), 1.4, 0.12, "turn"),
    "right_shoulder": ((0.0, 45.0, 90.0), (0.0, 0.0, -12.0), 1.4, 0.12, "turn"),
    "left_upper_arm": ((-12.0, 0.0, 10.0), (-4.0, 0.0, 0.0), 1.0, 0.17, "turn"),
    "right_upper_arm": ((-12.0, 0.0, -10.0), (-4.0, 0.0, 0.0), 1.0, 0.17, "turn"),
    "left_lower_arm": ((0.0, 0.0, -18.0), (0.0, 0.0, 0.0), 1.5, 0.22, "turn"),
    "right_lower_arm": ((0.0, 0.0, 18.0), (0.0, 0.0, 0.0), 1.5, 0.22, "turn"),
    # A short backward scrape settles before the raised hold.
    "left_foot_move": ((0.0, 0.5, 0.0), (0.0, 1.5, 3.0), 0.08, 0.02, "move"),
    "right_foot_move": ((0.0, 0.5, 0.0), (0.0, 1.5, 0.0), 0.08, 0.02, "move"),
}


def _bone(key):
    return key[:-5] if key.endswith("_move") else key


def model(seconds):
    p = Pokemon(ROOT / "local/cobblemon.jar", "0112_rhydon", "ground_idle", model="rhydon_male")
    p.seconds = seconds
    return p


def _smooth(value):
    value = max(0.0, min(1.0, value))
    return value * value * (3.0 - 2.0 * value)


def _power(t, late):
    start = 0.20 + late
    half, peak = 1.0, FULL
    if t <= start:
        return 0.0
    if t <= half:
        return 0.5 * _smooth((t - start) / (half - start))
    if t <= peak:
        return 0.5 + 0.5 * _smooth((t - half) / (peak - half))
    return 1.0


def _dig(t):
    """Rhydon compresses into a scrape early, then rises out of it by two seconds."""
    if t <= 0.20:
        return 0.0
    if t <= 0.55:
        return _smooth((t - 0.20) / 0.35)
    return max(0.0, min(1.0, (FULL - t) / (FULL - 0.55))) ** 1.73


def hold():
    p = model(WAIT)
    for index, (key, (raised, dig, shake, late, what)) in enumerate(POSES.items()):
        bone = _bone(key)
        recoil = (0.0, 0.0, 0.0) if key.endswith("_foot_move") else tuple(-value * 0.06 for value in raised)
        keys = {0.0: (0.0, 0.0, 0.0), 0.12: recoil}
        times = {round(0.20 + i * 0.07, 3) for i in range(27)}
        times.update((1.0, FULL))
        for t in sorted(t for t in times if t < FULL):
            power = _power(t, late)
            crouch = _dig(t)
            keys[t] = tuple(a * power + b * crouch for a, b in zip(raised, dig))
        keys[FULL] = raised
        t = FULL + 0.07
        while t < WAIT - 0.06:
            phase = t * 3.4 + index * 0.91
            pulse = shake * math.sin(phase) + shake * 0.35 * math.sin(phase * 1.63 + 0.5)
            breath = 1.0 + 0.045 * math.sin(t * 1.7 + index * 0.3)
            keys[round(t, 3)] = tuple(value * breath + pulse for value in raised)
            t += 0.07
        keys[WAIT] = raised
        p.flow(bone, keys, 0, what)
    return p


def release():
    p = model(OUT)
    for key, (raised, _, _, _, what) in POSES.items():
        p.flow(_bone(key), {
            0.0: raised, 0.07: tuple(value * 0.82 for value in raised),
            0.16: tuple(value * 0.55 for value in raised),
            0.24: tuple(value * 0.28 for value in raised), OUT: (0.0, 0.0, 0.0),
        }, 0, what)
    return p


if __name__ == "__main__":
    release().write(CLIP, "animation.companions_rhydon.release")
    p = hold()
    p.write(CLIP, "animation.companions_rhydon.hold")
    print("Wrote hold & release to", CLIP.relative_to(ROOT))
    if len(sys.argv) > 1:
        out = Path(sys.argv[1])
        out.mkdir(parents=True, exist_ok=True)
        p.stage(eye=(0, 8, 5), look=(0, 0, 1.25), width=600, height=480)
        for frame in (0, 20, 40, 70, 112):
            p.shoot(frame, str(out / f"rhydon_hold_{frame:03d}.png"))
        rear = hold()
        rear.stage(eye=(7, -8, 7), look=(0, 0, 1.25), width=600, height=480)
        rear.shoot(40, str(out / "rhydon_hold_rear.png"))
        r = release()
        r.stage(eye=(0, 8, 5), look=(0, 0, 1.25), width=600, height=480)
        r.shoot(3.5, str(out / "rhydon_release_half.png"))
