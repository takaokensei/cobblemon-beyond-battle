"""Muk gathers its puddle into a living charge while the trainer holds G.

    ~/bpy/bin/python tools/blender/muk_hold.py [folder for preview pictures]

The hold reaches full strength at 2 seconds and ripples faster as it builds. Release
unwinds the pose over 0.35 seconds as Sludge Bomb's own clip begins.
"""
import math
import json
import sys
import tempfile
from pathlib import Path

sys.path.insert(0, str(Path(__file__).parent))
from pokemon import Pokemon

ROOT = Path(__file__).resolve().parents[2]
CLIP = ROOT / "src/main/resources/assets/companions/bedrock/animations/companions_muk.animation.json"
IN, FULL, OUT = 0.38, 2.00, 0.35
WAIT = 5.6

# Each layer starts after the one below it. Angles and small translations keep the
# puddle lobes overlapping while the body gathers; no bone is pulled away from the mass.
POSES = {
    "body": ((0, 0.35, 0), (0.0, 0.45, 0.0), 0.0, 0.40, "move"),
    "body2": ((-15, 0, 0), (0, -0.85, 0), 0.16, 2.2, "turn"),
    "head": ((-16, 0, 0), (0, -0.18, 0), 0.28, 2.0, "turn"),
    "head2": ((-5, 0, 0), (0, 0, 0), 0.34, 0.24, "turn"),
    "jaw": ((26, 0, 0), (0, 0, 0), 0.32, 1.2, "turn"),
    "jaw2": ((17, 0, 0), (0, 0, 0), 0.38, 0.9, "turn"),
    "mouth_sludge": ((-9, 0, 0), (0, 0, 0), 0.39, 0.15, "turn"),
    "mouth_sludge2": ((-7, 0, 0), (0, 0, 0), 0.44, 0.12, "turn"),
    "tongue": ((-8, 0, 0), (0, 0, 0), 0.42, 0.12, "turn"),
    "arm_left": ((0, 0, 0), (5.0, 0, 0), 0.27, 1.2, "turn"),
    "arm_left2": ((0, 0, 0), (0, 0, 0), 0.34, 0.9, "turn"),
    "arm_left3": ((0, 0, 0), (0, 0, 0), 0.40, 0.7, "turn"),
    "slime_left": ((-11, 0, 0), (0, 0, 0), 0.48, 0.13, "turn"),
    "arm_right": ((-68, 0, 3), (-5.0, 0, 0), 0.30, 1.3, "turn"),
    "arm_right2": ((-52, 0, 0), (0, 0, 0), 0.37, 1.0, "turn"),
    "arm_right3": ((-25, 0, 0), (0, 0, 0), 0.43, 0.7, "turn"),
    "slime_right": ((-12, 0, 0), (0, 0, 0), 0.50, 0.14, "turn"),
    "slime_right2": ((-8, 0, 0), (0, 0, 0), 0.56, 0.12, "turn"),
}

# Small puddle-lobe rotations begin first. Their pivots stay overlapped throughout.
BASE = {
    "body_base_front": ((0, 0, -1.0), 0.00, 0.16),
    "body_base_back": ((0, 0, 1.1), 0.06, 0.18),
    "body_base_back2": ((0, 0, 1.2), 0.12, 0.18),
    "body_base_left": ((-1.0, 0, 0), 0.04, 0.16),
    "body_base_left2": ((-1.1, 0, 0), 0.13, 0.18),
    "body_base_right": ((1.0, 0, 0), 0.05, 0.16),
    "body_base_right2": ((1.1, 0, 0), 0.14, 0.18),
}


def model(seconds):
    p = Pokemon(ROOT / "local/cobblemon.jar", "0089_muk", "ground_idle")
    p.seconds = seconds
    return p


def _wave(t, delay, phase):
    elapsed = max(0.0, t - IN - delay)
    ramp = min(1.0, elapsed / max(0.01, FULL - IN - delay))
    # Frequency rises from a slow wobble to a quicker, still readable jelly wave.
    angle = 2 * math.pi * (0.42 * elapsed + 0.46 * elapsed * elapsed)
    if elapsed > FULL - IN - delay:
        extra = elapsed - (FULL - IN - delay)
        angle += 2 * math.pi * 1.15 * extra
    return ramp, angle + phase


def hold():
    p = model(WAIT)
    for n, (bone, (pose, move, late, shake, what)) in enumerate(POSES.items()):
        times = {0: ((0, 0, 0), (0, 0, 0)), 0.12: (tuple(-v * 0.10 for v in pose), tuple(-v * 0.10 for v in move))}
        start = IN + late
        times[start] = (pose, move)
        t = start + 0.10
        i = 0
        while t < WAIT - 0.08:
            grow, angle = _wave(t, late, n * 0.73)
            amplitude = shake * (0.25 + 0.75 * grow)
            wave = amplitude * math.sin(angle)
            vals = (
                (pose[0] + wave, pose[1] + wave * 0.42, pose[2] + wave * 0.30),
                (move[0] + wave * 0.10, move[1] + wave * 0.08, move[2] + wave * 0.10),
            )
            times[round(t, 4)] = vals
            t += 0.07
            i += 1
        times[WAIT] = (pose, move)
        p.flow(bone, {t: value[0] for t, value in times.items()}, late, "turn" if what == "turn" else "move")
        if what == "turn" and any(move):
            p.flow(bone, {t: value[1] for t, value in times.items()}, late, "move")

    for n, (bone, (pose, late, shake)) in enumerate(BASE.items()):
        times = {0: (0, 0, 0), 0.12: tuple(-v * 0.08 for v in pose), IN + late: pose}
        t = IN + late + 0.10
        while t < WAIT - 0.08:
            grow, angle = _wave(t, late, n * 0.91)
            wobble = shake * (0.25 + 0.75 * grow) * math.sin(angle)
            times[round(t, 4)] = (pose[0] + wobble, pose[1], pose[2] + wobble * 0.45)
            t += 0.07
        times[WAIT] = pose
        p.flow(bone, times, late, "turn")
    return p


def release():
    p = model(OUT)
    for bone, (pose, move, _, _, what) in POSES.items():
        p.flow(bone, {0: pose, OUT: (0, 0, 0)}, 0, "turn" if what == "turn" else "move")
        if what == "turn" and any(move):
            p.flow(bone, {0: move, OUT: (0, 0, 0)}, 0, "move")
    for bone, (pose, _, _) in BASE.items():
        p.flow(bone, {0: pose, OUT: (0, 0, 0)}, 0, "turn")
    return p


def merge_generated_clips(base_text, generated):
    """Append Blender-exported clips without reformatting Muk's existing Sludge Bomb."""
    base = json.loads(base_text)
    existing = base["animations"]
    duplicates = existing.keys() & generated.keys()
    if duplicates:
        raise ValueError(f"Refusing to replace existing animations: {sorted(duplicates)}")
    marker = '"animations"'
    opening = base_text.index("{", base_text.index(marker))
    depth, quoted, escaped, closing = 0, False, False, None
    for i in range(opening, len(base_text)):
        c = base_text[i]
        if quoted:
            if escaped:
                escaped = False
            elif c == "\\":
                escaped = True
            elif c == '"':
                quoted = False
            continue
        if c == '"':
            quoted = True
        elif c == "{":
            depth += 1
        elif c == "}":
            depth -= 1
            if depth == 0:
                closing = i
                break
    if closing is None:
        raise ValueError("Could not locate the end of the animations object")
    prefix = base_text[:closing]
    prefix = prefix.rstrip()
    if existing:
        prefix += ",\n"
    fragment = json.dumps(generated, indent=2)[2:-2]
    fragment = "\n".join("  " + line for line in fragment.splitlines())
    return prefix + fragment + "\n  " + base_text[closing:]


if __name__ == "__main__":
    base_text = CLIP.read_text(encoding="utf8")
    with tempfile.TemporaryDirectory(prefix="muk-hold-") as temp_dir:
        generated_path = Path(temp_dir) / "animations.json"
        release().write(generated_path, "animation.companions_muk.release")
        p = hold()
        p.write(generated_path, "animation.companions_muk.hold")
        generated_data = json.loads(generated_path.read_text(encoding="utf8"))
    generated = generated_data["animations"]
    # Scale the lower mass outward first, then lift the upper layer. Values multiply
    # Cobblemon's idle scale and stay small enough to preserve overlap at every seam.
    bones = generated["animation.companions_muk.hold"]["bones"]
    bones["body"]["scale"] = {
        "0": [1, 1, 1], "0.4": [1.12, 0.91, 1.10], "0.8": [1.10, 1.00, 1.08],
        "1.2": [1.04, 1.10, 1.04], "1.6": [1.00, 1.16, 1.00], "2.0": [0.97, 1.24, 0.97],
        "2.45": [1.09, 1.09, 1.09], "2.9": [0.96, 1.27, 0.96], "3.35": [1.09, 1.09, 1.09], "3.8": [0.96, 1.27, 0.96],
        "4.25": [1.09, 1.09, 1.09], "4.7": [0.96, 1.27, 0.96], "5.15": [1.06, 1.12, 1.06], "5.6": [0.97, 1.24, 0.97],
    }
    bones["body2"]["scale"] = {
        "0": [1, 1, 1], "0.5": [1, 1, 1], "0.9": [1.03, 1.06, 1.03],
        "1.3": [1.04, 1.16, 1.04], "1.7": [1.05, 1.29, 1.05], "2.0": [1.06, 1.34, 1.06],
        "2.6": [1.12, 1.18, 1.12], "3.05": [1.03, 1.36, 1.03], "3.5": [1.12, 1.18, 1.12], "3.95": [1.03, 1.36, 1.03],
        "4.4": [1.12, 1.18, 1.12], "4.85": [1.03, 1.36, 1.03], "5.25": [1.09, 1.22, 1.09], "5.6": [1.06, 1.34, 1.06],
    }
    release_bones = generated["animation.companions_muk.release"]["bones"]
    release_bones["body"]["scale"] = {"0": [0.97, 1.24, 0.97], "0.35": [1, 1, 1]}
    release_bones["body2"]["scale"] = {"0": [1.06, 1.34, 1.06], "0.35": [1, 1, 1]}
    CLIP.write_text(merge_generated_clips(base_text, generated), encoding="utf8")
    print("Wrote hold & release to", CLIP.relative_to(ROOT))
    if len(sys.argv) > 1:
        out = Path(sys.argv[1])
        out.mkdir(parents=True, exist_ok=True)
        p.stage(eye=(-4.8, 1.7, 1.8), look=(0, 0.0, 1.1), width=520, height=440)
        for label, frame in (("before", 0), ("half", 25), ("full", 40)):
            p.shoot(frame, str(out / f"muk_{label}.png"))
        r = release()
        r.stage(eye=(-4.8, 1.7, 1.8), look=(0, 0.0, 1.1), width=520, height=440)
        r.shoot(3.5, str(out / "muk_release.png"))
        print("Rendered Muk Blender previews in", out)
