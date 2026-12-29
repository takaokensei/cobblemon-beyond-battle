"""Ariados signature move (String Shot) plus charged hold and release clips.

    /home/antigravity/bpy/bin/python tools/blender/ariados_stringshot.py [preview_dir]

Writes animation.companions_ariados.stringshot (2.0 s), .hold (5.6 s, full at 2.0 s),
and .release (0.35 s, starting exactly from the last key of .hold) into
src/main/resources/assets/companions/bedrock/animations/companions_ariados.animation.json.
"""
import json
import math
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).parent))
from pokemon import Pokemon

ROOT = Path(__file__).resolve().parents[2]
CLIP = ROOT / "src/main/resources/assets/companions/bedrock/animations/companions_ariados.animation.json"
MOVE_LEN = 2.0
IN, FULL, WAIT, OUT = 0.30, 2.0, 5.6, 0.35


def _model(seconds):
    p = Pokemon(ROOT / "local/cobblemon.jar", "0168_ariados", "ground_idle")
    p.seconds = seconds
    return p


def _smooth(u):
    u = max(0.0, min(1.0, u))
    return u * u * (3.0 - 2.0 * u)


def _hold_strength(t, late=0.0):
    if t <= IN:
        return 0.0
    if t >= FULL:
        return 1.0
    u = max(0.0, min(1.0, (t - IN - late) / max(0.05, FULL - IN - late)))
    return u * u


# Full-charge pose shared identically between hold(5.6s) and release(0.0s).
HOLD_ROT = {
    "waist": (-14.0, 0.0, 0.0),
    "torso": (-8.0, 0.0, 0.0),
    "thorax": (32.0, 0.0, 0.0),
    "stinger": (24.0, 0.0, 0.0),
    "leg_top_left": (18.0, 22.0, -28.0),
    "leg_top_right": (18.0, -22.0, 28.0),
    "neck": (12.0, 0.0, 0.0),
    "head": (18.0, 0.0, 0.0),
    "fang_left": (14.0, 20.0, -14.0),
    "fang_right": (14.0, -20.0, 14.0),
    "leg_front_left": (0.0, 34.0, -18.0),
    "leg_front2_left": (0.0, 0.0, 18.0),
    "leg_front_right": (0.0, -34.0, 18.0),
    "leg_front2_right": (0.0, 0.0, -18.0),
    "leg_back_left": (0.0, -18.0, -14.0),
    "leg_back2_left": (0.0, 0.0, 12.0),
    "leg_back_right": (0.0, 18.0, 14.0),
    "leg_back2_right": (0.0, 0.0, -12.0),
}
HOLD_MOVE = {
    "body": (0.0, 2.8, 0.9),
}
HOLD_SCALE = {
    "thorax": (1.14, 1.18, 1.14),
}


def build_stringshot():
    p = _model(MOVE_LEN)

    # Body lifts clearly as legs plant, dips on recoil, never below y = 0.
    p.flow("body", {
        0.00: (0.0, 0.0, 0.0),
        0.22: (0.0, 0.45, 0.45),
        0.58: (0.0, 2.60, 0.95),
        0.68: (0.0, 0.95, -0.75),
        0.86: (0.0, 1.55, 0.25),
        1.18: (0.0, 1.25, 0.70),
        1.52: (0.0, 0.45, 0.30),
        2.00: (0.0, 0.0, 0.0),
    }, what="move")

    # Waist & torso brace downward slightly as the abdomen lifts high behind.
    p.flow("waist", {
        0.00: (0, 0, 0),
        0.24: (-5, 0, 0),
        0.58: (-15, 0, 0),
        0.68: (10, 0, 0),
        0.88: (-5, 0, 0),
        1.22: (-10, 0, 0),
        1.56: (-3, 0, 0),
        2.00: (0, 0, 0),
    })
    p.flow("torso", {
        0.00: (0, 0, 0),
        0.58: (-9, 0, 0),
        0.68: (7, 0, 0),
        1.22: (-6, 0, 0),
        2.00: (0, 0, 0),
    }, late=0.03)

    # Thorax (abdomen) lifts HIGH (+X), snaps forward/down (-X) to shoot, bounces, and settles.
    p.flow("thorax", {
        0.00: (0, 0, 0),
        0.26: (12, 0, 0),
        0.58: (36, 0, 0),
        0.67: (-22, 0, 0),
        0.78: (10, 0, 0),
        0.92: (-8, 0, 0),
        1.24: (14, 0, 0),
        1.62: (4, 0, 0),
        2.00: (0, 0, 0),
    }, late=0.04)

    # Stinger whips late after thorax.
    p.flow("stinger", {
        0.00: (0, 0, 0),
        0.58: (28, 0, 0),
        0.70: (-26, 0, 0),
        0.92: (14, 0, 0),
        1.28: (10, 0, 0),
        2.00: (0, 0, 0),
    }, late=0.09)

    # Dorsal top legs flare outward aggressively with the rising abdomen.
    for bone, s in (("leg_top_left", 1), ("leg_top_right", -1)):
        p.flow(bone, {
            0.00: (0, 0, 0),
            0.58: (20, 24 * s, -30 * s),
            0.70: (-16, -14 * s, 18 * s),
            1.22: (10, 10 * s, -12 * s),
            2.00: (0, 0, 0),
        }, late=0.07)

    # Neck and head lift to keep eyes locked on the target while fangs flare wide.
    p.flow("neck", {
        0.00: (0, 0, 0),
        0.58: (12, 0, 0),
        0.68: (-10, 0, 0),
        1.22: (8, 0, 0),
        2.00: (0, 0, 0),
    }, late=0.05)
    p.flow("head", {
        0.00: (0, 0, 0),
        0.58: (18, 0, 0),
        0.68: (-14, 0, 0),
        0.90: (6, 0, 0),
        1.24: (10, 0, 0),
        2.00: (0, 0, 0),
    }, late=0.08)
    for bone, s in (("fang_left", 1), ("fang_right", -1)):
        p.flow(bone, {
            0.00: (0, 0, 0),
            0.56: (14, 22 * s, -16 * s),
            0.70: (20, 28 * s, -20 * s),
            1.20: (8, 12 * s, -8 * s),
            2.00: (0, 0, 0),
        }, late=0.10)

    # Legs plant ONE AFTER ANOTHER (staggered late delays), then front legs yank the thread tight!
    p.flow("leg_front_left", {
        0.00: (0, 0, 0),
        0.22: (0, 22, -16),
        0.58: (0, 34, -18),
        0.74: (0, -34, -8),
        1.12: (0, 38, -16),
        1.48: (0, 14, -6),
        2.00: (0, 0, 0),
    }, late=0.02)
    p.flow("leg_front2_left", {
        0.00: (0, 0, 0),
        0.58: (0, 0, 16),
        0.74: (0, 0, -22),
        1.12: (0, 0, 24),
        2.00: (0, 0, 0),
    }, late=0.05)

    p.flow("leg_front_right", {
        0.00: (0, 0, 0),
        0.30: (0, -22, 16),
        0.58: (0, -34, 18),
        0.78: (0, 34, 8),
        1.18: (0, -38, 16),
        1.52: (0, -14, 6),
        2.00: (0, 0, 0),
    }, late=0.06)
    p.flow("leg_front2_right", {
        0.00: (0, 0, 0),
        0.58: (0, 0, -16),
        0.78: (0, 0, 22),
        1.18: (0, 0, -24),
        2.00: (0, 0, 0),
    }, late=0.09)

    p.flow("leg_back_left", {
        0.00: (0, 0, 0),
        0.36: (0, -16, -12),
        0.58: (0, -22, -16),
        0.72: (0, 10, -6),
        1.24: (0, -12, -10),
        2.00: (0, 0, 0),
    }, late=0.08)
    p.flow("leg_back2_left", {
        0.00: (0, 0, 0),
        0.58: (0, 0, 14),
        2.00: (0, 0, 0),
    }, late=0.11)

    p.flow("leg_back_right", {
        0.00: (0, 0, 0),
        0.42: (0, 16, 12),
        0.58: (0, 22, 16),
        0.76: (0, -10, 6),
        1.28: (0, 12, 10),
        2.00: (0, 0, 0),
    }, late=0.11)
    p.flow("leg_back2_right", {
        0.00: (0, 0, 0),
        0.58: (0, 0, -14),
        2.00: (0, 0, 0),
    }, late=0.14)

    return p


def build_hold():
    p = _model(WAIT)
    steps = int(WAIT * 20) + 1
    for bone, target in HOLD_ROT.items():
        if bone not in p.bones:
            continue
        late = 0.08 if "stinger" in bone or "fang" in bone else 0.04 if "leg" in bone else 0.0
        shake = 1.6 if bone in ("thorax", "stinger", "head") else 0.8
        keys = {}
        for s in range(steps):
            t = round(s / 20.0, 2)
            k = _hold_strength(t, late)
            if t == WAIT:
                keys[t] = target
            elif t > FULL:
                wob = math.sin((t - FULL) * 9.5 + (0.6 if "right" in bone else 0.0)) * shake
                keys[t] = (target[0] + wob, target[1] + wob * 0.4, target[2])
            else:
                keys[t] = tuple(v * k for v in target)
        p.flow(bone, keys)

    for bone, target in HOLD_MOVE.items():
        keys = {}
        for s in range(steps):
            t = round(s / 20.0, 2)
            k = _hold_strength(t, 0.0)
            if t == WAIT:
                keys[t] = target
            elif t > FULL:
                bob = math.sin((t - FULL) * 7.0) * 0.14
                keys[t] = (target[0], max(0.0, target[1] + bob), target[2])
            else:
                keys[t] = tuple(v * k for v in target)
        p.flow(bone, keys, what="move")
    return p


def build_release():
    p = _model(OUT)
    for bone, start in HOLD_ROT.items():
        if bone not in p.bones:
            continue
        snap = tuple(-0.55 * v for v in start) if bone in ("thorax", "stinger", "head") else tuple(-0.3 * v for v in start)
        p.flow(bone, {
            0.00: start,
            0.10: snap,
            0.22: tuple(0.2 * v for v in start),
            OUT: (0.0, 0.0, 0.0),
        })
    for bone, start in HOLD_MOVE.items():
        p.flow(bone, {
            0.00: start,
            0.10: (0.0, 0.45, -0.5),
            0.24: (0.0, 0.25, 0.0),
            OUT: (0.0, 0.0, 0.0),
        }, what="move")
    return p


def _inject_scales():
    data = json.loads(CLIP.read_text(encoding="utf-8"))
    # Hold thorax swell: 1.0 -> 1.08/1.10/1.08 at 2.0s, pulsing subtly, EXACT full scale at 5.6s.
    h_anim = data["animations"]["animation.companions_ariados.hold"]
    h_scales = {}
    for s in range(int(WAIT * 20) + 1):
        t = round(s / 20.0, 2)
        k = _hold_strength(t, 0.0)
        if t > FULL and t < WAIT:
            k = min(1.05, max(0.95, 1.0 + 0.03 * math.sin((t - FULL) * 8.5)))
        if t == WAIT:
            k = 1.0
        h_scales[str(t)] = [round(1.0 + 0.14 * k, 3), round(1.0 + 0.18 * k, 3), round(1.0 + 0.14 * k, 3)]
    h_anim["bones"].setdefault("thorax", {})["scale"] = h_scales

    # Release starts EXACTLY at hold's final scale.
    r_anim = data["animations"]["animation.companions_ariados.release"]
    r_scales = {
        "0.0": list(HOLD_SCALE["thorax"]),
        "0.1": [0.92, 0.90, 0.92],
        "0.22": [1.03, 1.04, 1.03],
        str(OUT): [1.0, 1.0, 1.0],
    }
    r_anim["bones"].setdefault("thorax", {})["scale"] = r_scales

    # String Shot move swell.
    m_anim = data["animations"]["animation.companions_ariados.stringshot"]
    m_scales = {
        "0.0": [1.0, 1.0, 1.0],
        "0.58": [1.14, 1.18, 1.14],
        "0.68": [0.92, 0.90, 0.92],
        "1.22": [1.04, 1.06, 1.04],
        str(MOVE_LEN): [1.0, 1.0, 1.0],
    }
    m_anim["bones"].setdefault("thorax", {})["scale"] = m_scales
    CLIP.write_text(json.dumps(data, indent=2) + "\n", encoding="utf-8")


if __name__ == "__main__":
    out = Path(sys.argv[1]) if len(sys.argv) > 1 else None
    if out:
        out.mkdir(parents=True, exist_ok=True)

    r = build_release()
    r.write(CLIP, "animation.companions_ariados.release")
    if out:
        r.stage(eye=(-4.8, 2.8, 1.5), look=(0, 0.0, 0.55), width=420, height=340)
        r.shoot(2, str(out / "rel_02.png"))

    h = build_hold()
    h.write(CLIP, "animation.companions_ariados.hold")
    if out:
        h.stage(eye=(-4.8, 2.8, 1.5), look=(0, 0.0, 0.55), width=420, height=340)
        for f in (20, 40, 112):
            h.shoot(f, str(out / f"hold_{f:03d}.png"))

    m = build_stringshot()
    m.write(CLIP, "animation.companions_ariados.stringshot")
    if out:
        m.stage(eye=(-4.8, 2.8, 1.5), look=(0, 0.0, 0.55), width=420, height=340)
        for f in (0, 11, 14, 24, 38):
            m.shoot(f, str(out / f"move_{f:02d}.png"))

    _inject_scales()
    data = json.loads(CLIP.read_text(encoding="utf-8"))
    print("Wrote clips:", list(data["animations"].keys()), "to", CLIP.relative_to(ROOT))
    if out:
        print("Rendered previews to", out)
