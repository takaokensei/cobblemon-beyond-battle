"""Author and export five looping beat-synced dance clips (120 BPM, 2.0 s / 40 ticks).

Covers all five body shapes from AttackMotion: biped, quadruped, flying, floating, serpentine.
Reads models, textures and idle poses from local/cobblemon.jar at runtime; copies nothing from it.
Usage:
    ~/bpy/bin/python tools/blender/partner_dance.py [preview_dir]
"""
import json
import math
import sys
from pathlib import Path

import bpy

ROOT = Path(__file__).resolve().parents[2]
sys.path.insert(0, str(ROOT / "tools/blender"))
from pokemon import Pokemon

JAR = ROOT / "local/cobblemon.jar"
DEST = ROOT / "src/main/resources/assets/companions/bedrock/animations/companions_dance.animation.json"
OUT = Path(sys.argv[1]) if len(sys.argv) > 1 else None
if OUT:
    OUT.mkdir(parents=True, exist_ok=True)

LENGTH = 2.0  # 40 ticks at 20 FPS (4 beats at 120 BPM, 0.5 s per beat)
STEPS = [i * 0.125 for i in range(17)]  # 0.00, 0.125, ..., 2.00 (16 segments, seamless loop)


def wave(t, cycles=1.0, phase=0.0):
    return math.sin(2.0 * math.pi * (cycles * t / LENGTH + phase))


def bounce(t, beats=4.0, phase=0.0):
    """Non-negative hop curve hitting 0 on every beat and peaking on off-beats."""
    return abs(math.sin(math.pi * (beats * t / LENGTH + phase)))


def build_biped(rig):
    for t in STEPS:
        hop = bounce(t, 4.0)
        sway = wave(t, 2.0)
        twist = wave(t, 1.0, -0.05)
        late = wave(t, 2.0, -0.14)
        # Bouncy side-to-side step with readable height and joyful arm pumps.
        rig.key("body", t, move=(sway * 3.2, hop * 3.6, 0.0), turn=(0.0, twist * 20.0, -sway * 11.0))
        rig.key("torso", t, turn=(-7.0 * hop + 4.0, twist * 14.0, sway * 16.0))
        rig.key("head", t, turn=(12.0 * hop - 5.0, -twist * 14.0, -sway * 16.0))
        rig.key("ears", t, turn=(-20.0 * bounce(t, 4.0, -0.1) + 6.0, 0.0, late * 14.0))
        rig.key("arm_left", t, turn=(-42.0 * sway, 0.0, -34.0 * hop - 14.0))
        rig.key("arm_right", t, turn=(42.0 * sway, 0.0, 34.0 * hop + 14.0))
        rig.key("tail", t, turn=(10.0 * hop, late * 36.0, late * 16.0))


def build_quadruped(rig):
    for t in STEPS:
        hop = bounce(t, 4.0)
        sway = wave(t, 2.0)
        paw_l = max(0.0, wave(t, 2.0, 0.0))
        paw_r = max(0.0, -wave(t, 2.0, 0.0))
        late = wave(t, 2.0, -0.16)
        # Playful weight shift + alternating front-paw taps + big happy tail wag.
        rig.key("body", t, move=(sway * 2.8, hop * 3.0, 0.0), turn=(0.0, sway * 15.0, -sway * 9.0))
        rig.key("torso", t, turn=(12.0 * (1.0 - hop) - 5.0, -sway * 12.0, sway * 14.0))
        rig.key("head", t, turn=(-14.0 * hop + 7.0, sway * 18.0, -sway * 20.0))
        rig.key("ears", t, turn=(-24.0 * bounce(t, 4.0, -0.12) + 6.0, 0.0, late * 16.0))
        for left_name in ("front_leg_left", "leg_front_left"):
            rig.key(left_name, t, turn=(-38.0 * paw_l, 0.0, 0.0), move=(0.0, paw_l * 2.2, 0.0))
        for right_name in ("front_leg_right", "leg_front_right"):
            rig.key(right_name, t, turn=(-38.0 * paw_r, 0.0, 0.0), move=(0.0, paw_r * 2.2, 0.0))
        rig.key("tail", t, turn=(16.0 * hop, wave(t, 4.0, -0.18) * 42.0, late * 18.0))


def build_flying(rig):
    for t in STEPS:
        hop = bounce(t, 4.0)
        sway = wave(t, 2.0)
        flap = wave(t, 4.0, -0.04)
        late = wave(t, 2.0, -0.15)
        # Buoyant bob + crisp double-wing flap on the beat + joyful banking.
        rig.key("body", t, move=(sway * 3.8, 1.2 + hop * 4.2, 0.0), turn=(0.0, sway * 20.0, -sway * 18.0))
        rig.key("torso", t, turn=(9.0 * flap, 0.0, sway * 14.0))
        rig.key("head", t, turn=(-11.0 * hop + 5.0, -sway * 14.0, -sway * 12.0))
        for name in ("wing_left", "wing_open_left", "wing_closed_left"):
            rig.key(name, t, turn=(-18.0 * max(0.0, flap), 0.0, -40.0 * flap - 14.0))
        for name in ("wing_right", "wing_open_right", "wing_closed_right"):
            rig.key(name, t, turn=(-18.0 * max(0.0, flap), 0.0, 40.0 * flap + 14.0))
        rig.key("tail", t, turn=(18.0 * late, late * 28.0, 0.0))


def build_floating(rig):
    for t in STEPS:
        hop = bounce(t, 4.0)
        x = wave(t, 1.0) * 4.8
        z = wave(t, 2.0, 0.25) * 2.5
        spin = wave(t, 1.0, -0.06) * 38.0
        tilt = wave(t, 2.0) * 26.0
        # Smooth figure-8 groove + tilted spin flourish on beats 2 and 4.
        rig.key("body", t, move=(x, 1.2 + hop * 4.4, z), turn=(9.0 * wave(t, 2.0, 0.25), spin, -tilt))
        rig.key("torso", t, turn=(12.0 * (1.0 - hop) - 6.0, spin * 0.55, tilt * 0.9))
        rig.key("head", t, turn=(-9.0 * hop, -spin * 0.4, -tilt * 0.6))


def build_serpentine(rig):
    for t in STEPS:
        hop = bounce(t, 4.0)
        s0 = wave(t, 2.0, 0.0)
        s1 = wave(t, 2.0, -0.10)
        s2 = wave(t, 2.0, -0.20)
        s3 = wave(t, 2.0, -0.30)
        # Flowing S-wave body groove with proud upward head bob and trailing tail.
        rig.key("body", t, move=(s0 * 3.5, hop * 2.4, 0.0), turn=(0.0, s0 * 28.0, -s0 * 11.0))
        rig.key("torso", t, turn=(8.0 * hop - 3.0, s1 * 22.0, s1 * 12.0))
        rig.key("neck", t, turn=(-9.0 * hop, s1 * 22.0, -s1 * 10.0))
        rig.key("neck2", t, turn=(-7.0 * hop, s2 * 24.0, -s2 * 9.0))
        rig.key("neck3", t, turn=(-5.0 * hop, s3 * 22.0, -s3 * 8.0))
        rig.key("head", t, turn=(15.0 * hop - 7.0, -s1 * 20.0, -s0 * 18.0))
        rig.key("tail", t, turn=(0.0, s2 * 32.0, s2 * 12.0))
        rig.key("tail2", t, turn=(0.0, s3 * 38.0, s3 * 14.0))


STYLES = [
    ("biped", "0025_pikachu", "pikachu_male", build_biped, (0, 0, 0.8), (3.8, 4.4, 1.8)),
    ("quadruped", "0133_eevee", "eevee_male", build_quadruped, (0, 0, 0.7), (3.8, 4.4, 1.8)),
    ("flying", "0018_pidgeot", None, build_flying, (0, 0, 1.3), (5.2, 5.8, 2.5)),
    ("floating", "0092_gastly", None, build_floating, (0, 0, 1.3), (4.6, 5.2, 2.2)),
    ("serpentine", "0148_dragonair", None, build_serpentine, (0, 0, 1.1), (5.0, 5.4, 2.3)),
]

animations = {}
for style, species, model, builder, look, eye in STYLES:
    rig = Pokemon(JAR, species, model=model)
    # Keep extra channels even if a preview rig lacks a bone (e.g. leg_front_right on Eevee).
    orig_key = rig.key
    extra_bones = {}

    def record_key(bone, time_s, move=(0.0, 0.0, 0.0), turn=(0.0, 0.0, 0.0)):
        if bone in rig.bones:
            orig_key(bone, time_s, move=move, turn=turn)
        entry = extra_bones.setdefault(bone, {})
        key_t = f"{time_s:.3f}".rstrip("0").rstrip(".") or "0"
        if any(abs(v) > 1e-4 for v in turn):
            entry.setdefault("rotation", {})[key_t] = [round(v, 2) for v in turn]
        if any(abs(v) > 1e-4 for v in move):
            entry.setdefault("position", {})[key_t] = [round(v, 2) for v in move]

    rig.key = record_key
    builder(rig)
    rig.key = orig_key

    # Write temporarily through Pokemon.write for valid Blender-verified Bedrock output on present bones.
    tmp = ROOT / "build" / f"tmp_dance_{style}.json"
    tmp.parent.mkdir(parents=True, exist_ok=True)
    clip_name = f"animation.companions_dance.{style}"
    rig.write(tmp, clip_name, LENGTH)
    written = json.loads(tmp.read_text())["animations"][clip_name]
    tmp.unlink(missing_ok=True)

    # Merge any cross-species alias channels (e.g. leg_front_*, wing_open_*) cleanly.
    bones = written["bones"]
    for bname, channels in extra_bones.items():
        if bname not in bones:
            bones[bname] = channels
    # Ensure exact looping seam and Bedrock loop flag.
    written["loop"] = True
    written["animation_length"] = LENGTH
    animations[clip_name] = written

    if OUT:
        for bone, channel in rig.idle.items():
            if channel.get("scale") == 0 and bone in rig.bones:
                rig.bones[bone].scale = (0, 0, 0)
        rig.stage(width=320, height=240, look=look, eye=eye)
        rig.scene.cycles.samples = 8
        for tick in (0, 5, 10, 15, 20):
            rig.shoot(tick, str(OUT / f"{style}_{tick:02d}.png"))

DEST.parent.mkdir(parents=True, exist_ok=True)
DEST.write_text(json.dumps({"format_version": "1.8.0", "animations": animations}, indent=2) + "\n")
print(f"Exported {len(animations)} looping dance clips to {DEST} using Blender {bpy.app.version_string}")
