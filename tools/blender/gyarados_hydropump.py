"""Gyarados rises to its full height, whips forward to fire Hydro Pump, and settles.

    /home/antigravity/bpy/bin/python tools/blender/gyarados_hydropump.py [preview_dir]

Writes only animation.companions_gyarados.hydropump into companions_gyarados.animation.json,
keeping .hold and .release intact.
"""
import json
import math
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).parent))
from pokemon import Pokemon

ROOT = Path(__file__).resolve().parents[2]
CLIP = ROOT / "src/main/resources/assets/companions/bedrock/animations/companions_gyarados.animation.json"
LENGTH = 2.0


def build():
    p = Pokemon(ROOT / "local/cobblemon.jar", "0130_gyarados", "ground_idle", model="gyarados_male")
    p.seconds = LENGTH

    # Body height: brace slightly, rise tall to full height, kick back on recoil, settle to 0.
    p.flow("body", {
        0.00: (0.0, 0.0, 0.0),
        0.25: (0.0, 0.8, 0.0),
        0.66: (0.0, 10.5, 0.0),
        0.74: (0.0, 9.2, 0.0),
        0.95: (0.0, 8.5, 0.0),
        1.15: (0.0, 7.2, 0.0),
        1.35: (0.0, 5.5, 0.0),
        1.68: (0.0, 1.8, 0.0),
        2.00: (0.0, 0.0, 0.0),
    }, what="move")

    # Neck chain: arches backward/upward (negative X) to gather height, then whips level/forward (positive X)
    # on release with staggered delays so it uncoils like a living serpent aiming at its target.
    neck_chain = [
        ("neck1", (-10, 0, -2), (5, 0, 1), 0.00, 0.8),
        ("neck2", (-14, 0, -1), (7, 0, 1), 0.02, 1.2),
        ("neck3", (-16, 0, 1), (7, 0, 0), 0.04, 1.5),
        ("neck4", (-13, 0, 2), (4, 0, -1), 0.06, 1.2),
        ("neck5", (-10, 0, 1), (2, 0, -1), 0.08, 0.8),
        ("head", (-12, 0, 0), (-3, 0, 0), 0.10, 0.0),
    ]
    for bone, rise, blast, late, lift in neck_chain:
        p.flow(bone, {
            0.00: (0, 0, 0),
            0.25: tuple(-0.22 * v for v in rise),
            0.66: rise,
            0.74: blast,
            0.88: tuple(v * 0.75 - 1.2 if i == 0 else v * 0.7 for i, v in enumerate(blast)),
            1.02: tuple(v * 0.92 for v in blast),
            1.16: tuple(v * 0.72 - 1.0 if i == 0 else v * 0.6 for i, v in enumerate(blast)),
            1.34: tuple(v * 0.55 for v in blast),
            1.68: tuple(v * 0.16 for v in blast),
            2.00: (0, 0, 0),
        }, late=late)
        if lift > 0.0:
            p.flow(bone, {
                0.00: (0.0, 0.0, 0.0),
                0.66: (0.0, lift, 0.0),
                0.76: (0.0, lift * 0.7, 0.0),
                1.34: (0.0, lift * 0.4, 0.0),
                2.00: (0.0, 0.0, 0.0),
            }, late=late, what="move")

    # Jaw opens wide during the inhale and roars wider during the jet.
    p.flow("jaw", {
        0.00: (0.0, 0.0, 0.0),
        0.24: (6.0, 0.0, 0.0),
        0.64: (34.0, 0.0, 0.0),
        0.74: (42.0, 0.0, 0.0),
        0.92: (36.0, 0.0, 0.0),
        1.06: (40.0, 0.0, 0.0),
        1.22: (33.0, 0.0, 0.0),
        1.38: (24.0, 0.0, 0.0),
        1.72: (6.0, 0.0, 0.0),
        2.00: (0.0, 0.0, 0.0),
    }, late=0.06)

    # Head fins flare outward aggressively.
    for bone, side in (("head_left_fin", -1), ("head_right_fin", 1)):
        p.flow(bone, {
            0.00: (0, 0, 0),
            0.30: (2, 6 * side, -6 * side),
            0.66: (-10, 22 * side, -26 * side),
            0.76: (-12, 26 * side, -30 * side),
            1.15: (-8, 20 * side, -22 * side),
            1.55: (-3, 8 * side, -8 * side),
            2.00: (0, 0, 0),
        }, late=0.09)

    # Whiskers sweep back gracefully in a tapered arc (root turns most, tips follow without curling).
    for side_name, s in (("left", 1), ("right", -1)):
        whiskers = [f"{side_name}_whisker"] + [f"{side_name}_whisker{i}" for i in range(3, 10)]
        for i, bone in enumerate(whiskers):
            if bone not in p.bones:
                continue
            late = 0.07 + i * 0.016
            taper = max(0.25, 1.0 - i * 0.12)
            base = 12.0 * taper if i == 0 else 4.5 * taper
            p.flow(bone, {
                0.00: (0, 0, 0),
                0.30: (0, -2.5 * taper * s, 0),
                0.66: (-base * 0.35, -base * s, 0),
                0.78: (-base * 0.55, -base * 1.15 * s, 0),
                1.05: (-base * 0.35, -base * 0.85 * s, 0),
                1.35: (-base * 0.2, -base * 0.45 * s, 0),
                2.00: (0, 0, 0),
            }, late=late)

    # Dorsal spines flare gently with pressure.
    for bone, s in (("neck_spine1", 1), ("neck_spine2", 1), ("neck_spine3", -1), ("neck_spine4", -1)):
        if bone in p.bones:
            p.flow(bone, {
                0.00: (0, 0, 0),
                0.66: (0, 0, 9 * s),
                0.76: (0, 0, 12 * s),
                1.35: (0, 0, 5 * s),
                2.00: (0, 0, 0),
            }, late=0.08)

    # Lower body / tail segments counter-curve late to absorb Hydro Pump recoil.
    tail_bones = [f"segment" if i == 1 else f"segment{i}" for i in range(1, 10)] + ["tail1", "tail2", "tail3"]
    for i, bone in enumerate(tail_bones):
        if bone not in p.bones:
            continue
        late = 0.05 + i * 0.016
        wave = math.sin(i * 0.55)
        p.flow(bone, {
            0.00: (0, 0, 0),
            0.30: (0, 0, 3.0 * wave),
            0.66: (0, 0, 6.5 * wave),
            0.80: (0, 0, -7.5 * wave),
            1.02: (0, 0, 5.5 * wave),
            1.24: (0, 0, -4.0 * wave),
            1.58: (0, 0, 2.0 * wave),
            2.00: (0, 0, 0),
        }, late=late)

    return p


def _inject_scale():
    data = json.loads(CLIP.read_text(encoding="utf-8"))
    anim = data["animations"]["animation.companions_gyarados.hydropump"]
    neck = anim["bones"].setdefault("neck5", {})
    scales = {}
    for step in range(int(LENGTH * 20) + 1):
        t = round(step / 20.0, 2)
        if t < 0.25:
            k = 0.0
        elif t < 0.66:
            u = (t - 0.25) / (0.66 - 0.25)
            k = u * u * (3 - 2 * u)
        elif t < 0.78:
            k = 1.0
        elif t < 1.38:
            k = 0.75 + 0.12 * math.sin((t - 0.78) * 14.0)
        else:
            u = (t - 1.38) / (LENGTH - 1.38)
            k = max(0.0, 0.75 * (1.0 - u * u * (3 - 2 * u)))
        scales[str(t)] = [round(1.0 + 0.06 * k, 3), round(1.0 + 0.07 * k, 3), round(1.0 + 0.06 * k, 3)]
    neck["scale"] = scales
    CLIP.write_text(json.dumps(data, indent=2) + "\n", encoding="utf-8")


if __name__ == "__main__":
    p = build()
    p.write(CLIP, "animation.companions_gyarados.hydropump")
    _inject_scale()
    data = json.loads(CLIP.read_text(encoding="utf-8"))
    print("Clips in file:", list(data["animations"].keys()))
    if len(sys.argv) > 1:
        out = Path(sys.argv[1])
        out.mkdir(parents=True, exist_ok=True)
        p.stage(eye=(-9.2, 6.2, 2.8), look=(0, 0.0, 2.4), width=420, height=560)
        for f in (0, 5, 13, 15, 22, 34):
            p.shoot(f, str(out / f"gyarados_hp_{f:02d}.png"))
        print("Rendered previews to", out)
