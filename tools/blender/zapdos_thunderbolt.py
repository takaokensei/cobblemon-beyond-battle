"""blender -b --factory-startup -P tools/blender/zapdos_thunderbolt.py -- /tmp/zapdos

Hold and release belong to zapdos_hold.py. This additive clip follows the
official attack, from the first charge frame to the end of the aftershock.
"""
from pathlib import Path
import sys

sys.path.insert(0, str(Path(__file__).resolve().parent))
from pokemon import Pokemon

ROOT = Path(__file__).resolve().parents[2]
CLIP = ROOT / "src/main/resources/assets/companions/bedrock/animations/companions_zapdos.animation.json"
p = Pokemon(ROOT / "local/cobblemon.jar", "0145_zapdos")
p.seconds = 2.0
ZERO = (0, 0, 0)


def pose(bone, brace, open_wide, kick, side=1, drag=0):
    # Draw in, fan out on contact (tick 26), pulse twice, then fold from the shoulder.
    def mix(a, b, weight):
        x, y, z = (u + (v - u) * weight for u, v in zip(a, b))
        return x, y * side, z * side

    track = {0: ZERO, p.seconds: ZERO}
    for tick, amount in [(3, -.12), (9, .73), (13, .61), (17, .91), (20, .81), (22, 1)]:
        track[(tick + drag) / 20] = mix(ZERO, brace, amount)
    for tick, amount in [(26, 1.05), (28, .82), (30, 1), (32, .86), (34, .98), (36, .8)]:
        track[(tick + drag) / 20] = mix(brace, open_wide, amount)
    track[(38 + drag * .6) / 20] = mix(ZERO, kick, 1)
    p.flow(bone, track)


pose("torso", (14, 0, 0), (-19, 0, 0), (6, 0, 0))
pose("neck", (-4, 0, 0), (12, 0, 0), (-3, 0, 0), drag=.35)
pose("head", (5, 0, 0), (6, 0, 0), (-4, 0, 0), drag=.65)
pose("jaw", (3, 0, 0), (25, 0, 0), (2, 0, 0))
pose("tail", (-14, 0, 0), (18, 0, 0), (-6, 0, 0), drag=.75)
pose("tail_outer", (-8, 0, 0), (12, 0, 0), (-3, 0, 0), drag=1.4)
for name, sign in (("left", 1), ("right", -1)):
    # The ground and airborne poses show different wing meshes.
    pose("wing_closed_" + name, (6, -9, 3), (-18, 38, -67), (3, -4, 2), sign)
    pose("wing_closed_" + name + "2", (-7, -6, 4), (9, 17, 3), (-5, -5, 7), sign, .65)
    pose("wing_closed_feathers_" + name, (0, -9, 4), (0, 12, -7), (0, -8, 6), sign, 1.1)
    pose("wing_open_" + name, (0, -14, 12), (0, 10, -24), (0, -4, 6), sign)
    pose("wing_open_" + name + "2", (0, -6, 5), (0, 7, -10), (0, 0, 4), sign, .6)

p.write(CLIP, "animation.companions_zapdos.thunderbolt")
if "--" in sys.argv:
    folder = Path(sys.argv[sys.argv.index("--") + 1])
    folder.mkdir(parents=True, exist_ok=True)
    # The preview importer only evaluates position and rotation, not the idle's zero scale.
    for obj in p.bones["wings_open"].children_recursive:
        obj.hide_render = True
    p.stage(eye=(-3, 10, 2.6), look=(0, 0, 1.55), width=420, height=300)
    for frame in (0, 9, 22, 24, 25, 26, 27, 28, 30, 34, 38, 40):
        p.shoot(frame, str(folder / f"{frame:02}.png"))
