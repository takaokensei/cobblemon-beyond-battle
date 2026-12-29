"""Export one pair of additive gestures for both two- and four-legged rigs."""
import json
from pathlib import Path
import sys

import bpy

ROOT = Path(__file__).resolve().parents[2]
sys.path.insert(0, str(ROOT / "tools/blender"))
from pokemon import Pokemon

dest = ROOT / "src/main/resources/assets/companions/bedrock/animations/companions_mood.animation.json"
out = Path(sys.argv[-1]) if len(sys.argv) > 1 else None
if out:
    out.mkdir(parents=True, exist_ok=True)


def gesture(name, poses):
    # Tick, shoulder pitch, head pitch, ear pitch, foreleg lift and body rise in pixels.
    bones = {}
    for species, leg in (("0059_arcanine", "leg_front_right"), ("0448_lucario", "leg_right")):
        rig = Pokemon(ROOT / "local/cobblemon.jar", species)
        for t, chest, chin, ears, lift, rise in poses:
            rig.key("body", t/20, move=(0, rise, 0))
            rig.key("torso", t/20, turn=(chest, 0, -lift * .85))
            rig.key("head", t/20, turn=(chin, 0, chest * .32))
            rig.key("ears", t/20, turn=(ears, 0, 0))
            rig.key(leg, t/20, turn=(lift * 6, 0, 0), move=(0, lift * 1.15, 0))
        duration = poses[-1][0]
        key = "animation.companions_mood." + name
        rig.write(dest, key, duration / 20)
        data = json.loads(dest.read_text())
        bones.update(data["animations"][key]["bones"])
        if not out:
            continue
        for bone, channel in rig.idle.items():
            if channel.get("scale") == 0 and bone in rig.bones:
                rig.bones[bone].scale = (0, 0, 0)
        rig.stage(width=368, height=258, look=(0, 0, 1.35), eye=(5.5, 5.8, 2.6))
        rig.scene.cycles.samples = 10
        for tick, *_ in poses:
            rig.shoot(tick, str(out / f"{species}_{name}_{tick:02}.png"))
    # Keep both limb names. Bedrock applies only the channels present on the current rig.
    data["animations"][key]["bones"] = bones
    dest.write_text(json.dumps(data, indent=2) + "\n")


gesture("droop", [(0, 0, 0, 0, 0, 0), (4, -3, -6, 8, 0, .3), (11, 10, 25, -42, 0, -.8),
                  (16, 7, 18, -33, 0, -.45), (23, 8, 22, -38, 0, -.6), (30, 0, 0, 0, 0, 0)])
gesture("stamp", [(0, 0, 0, 0, 0, 0), (5, -8, 7, -24, 4, .8), (7, -9, 8, -29, 5, 1),
                  (9, 10, -6, -14, 0, -1), (12, 4, -11, -30, 0, .1), (18, 6, -7, -25, 0, 0),
                  (24, 0, 0, 0, 0, 0)])
print(bpy.app.version_string)
