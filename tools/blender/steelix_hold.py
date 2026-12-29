"""Steelix coils into a heavy charge, then uncoils as its move begins.

    /workspace/.tools/python313/bin/python3.13 tools/blender/steelix_hold.py [preview folder]

The 5.6 second hold keeps its full coil after the 2 second charge. The 0.35 second release starts at that
same pose and unwinds over the move's opening ticks.
"""
import math
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).parent))
from pokemon import Pokemon

ROOT = Path(__file__).resolve().parents[2]
CLIP = ROOT / "src/main/resources/assets/companions/bedrock/animations/companions_steelix.animation.json"
IN, FULL, OUT, WAIT = 0.38, 2.0, 0.35, 5.6

# Steelix's linked boulders run from segment1 at the head to segment8 at the tail.
# Positive tail-to-head delays let the iron body gather into a coil instead of bending as one piece.
CHAIN = [
    ("segment8", 26.0, 0.00, 0.90),
    ("segment7", 22.0, 0.16, 0.95),
    ("segment6", 19.0, 0.32, 1.00),
    ("segment5", 16.0, 0.48, 1.05),
    ("segment4", 13.0, 0.64, 1.05),
    ("segment3", 10.0, 0.80, 1.00),
    ("segment2", 7.0, 0.96, 0.90),
    ("segment", 5.0, 1.12, 0.80),
]
HEAD = ("head_rotation", (0.0, 0.0, 27.0), 1.24, 1.25)
JAW = ("jaw_top", (32.0, 0.0, 0.0), 1.34, 0.9)
ROOT_LIFT = (0.0, 7.0, 0.0)
HEAD_RECOIL = (0.0, 0.0, -4.0)


def model(seconds):
    p = Pokemon(ROOT / "local/cobblemon.jar", "0208_steelix", "ground_idle", model="steelix_male")
    p.seconds = seconds
    return p


def _interpolate(a, b, q):
    q = max(0.0, min(1.0, q))
    q = q * q * (3 - 2 * q)
    return tuple(x + (y - x) * q for x, y in zip(a, b))


def _alive_pose(p, bone, pose, shake, beat):
    # Slow counter-pulses keep the packed metal alive after full power without losing the held shape.
    keys = {}
    for i in range(1, 25):
        t = 2.0 + i * 0.14
        if t >= WAIT - 0.04:
            break
        phase = t * 3.25 + beat
        tremor = shake * math.sin(phase) + shake * 0.38 * math.sin(phase * 1.71 + 0.8)
        breath = 1.0 + 0.025 * math.sin(t * 1.7 + beat)
        keys[round(t, 3)] = tuple(v * breath + tremor for v in pose)
    keys[WAIT] = pose
    p.flow(bone, keys)


def hold():
    p = model(WAIT)
    p.flow("body", {0.0: ROOT_LIFT, WAIT: ROOT_LIFT}, what="move")
    entries = [(bone, (0.0, 0.0, angle), delay, shake, i) for i, (bone, angle, delay, shake) in enumerate(CHAIN)]
    entries += [(HEAD[0], HEAD[1], HEAD[2], HEAD[3], 9), (JAW[0], JAW[1], JAW[2], JAW[3], 10)]
    for bone, pose, delay, shake, i in entries:
        start = IN + delay
        end = min(FULL, start + 0.42)
        keys = {0.0: (0.0, 0.0, 0.0), 0.12: (0.0, 0.0, 0.0), start: (0.0, 0.0, 0.0)}
        for t in (start + 0.12, start + 0.24, start + 0.36, end):
            if t <= FULL:
                keys[t] = _interpolate((0.0, 0.0, 0.0), pose, (t - start) / max(0.01, end - start))
        keys[FULL] = pose
        p.flow(bone, keys)
        _alive_pose(p, bone, pose, shake, i * 0.73)
    p.flow(HEAD[0], {0.0: (0.0, 0.0, 0.0), 1.55: HEAD_RECOIL, WAIT: HEAD_RECOIL}, what="move")
    return p


def release():
    p = model(OUT)
    p.flow("body", {0.0: ROOT_LIFT, 0.07: (0.0, 6.7, 0.0), 0.16: (0.0, 4.8, 0.0),
                     0.24: (0.0, 3.4, 0.0), OUT: (0.0, 2.4, 0.0)}, what="move")
    entries = [(bone, (0.0, 0.0, angle)) for bone, angle, _, _ in CHAIN]
    entries += [(HEAD[0], HEAD[1]), (JAW[0], JAW[1])]
    for bone, pose in entries:
        keys = {0.0: pose, 0.07: tuple(v * 0.95 for v in pose), 0.16: tuple(v * 0.68 for v in pose),
                0.24: tuple(v * 0.32 for v in pose), OUT: (0.0, 0.0, 0.0)}
        p.flow(bone, keys)
    p.flow(HEAD[0], {0.0: HEAD_RECOIL, 0.07: (0.0, 0.0, -3.8), 0.16: (0.0, 0.0, -2.7),
                     0.24: (0.0, 0.0, -1.3), OUT: (0.0, 0.0, 0.0)}, what="move")
    return p


if __name__ == "__main__":
    release().write(CLIP, "animation.companions_steelix.release")
    p = hold()
    p.write(CLIP, "animation.companions_steelix.hold")
    print("Wrote hold & release to", CLIP.relative_to(ROOT))
    if len(sys.argv) > 1:
        out = Path(sys.argv[1])
        out.mkdir(parents=True, exist_ok=True)
        p.stage(eye=(18, -2, 6), look=(0, 0.4, 3.2), width=640, height=480)
        for seconds in (0.0, 1.0, 2.0, 3.5, WAIT):
            p.shoot(round(seconds * 20), str(out / f"steelix_hold_{seconds:g}.png"))
        r = release()
        r.stage(eye=(18, -2, 6), look=(0, 0.4, 3.2), width=640, height=480)
        for seconds in (0.0, OUT):
            r.shoot(round(seconds * 20), str(out / f"steelix_release_{seconds:g}.png"))
