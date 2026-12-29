"""Run from a clean Blender 5.3.1 Python process: python tools/blender/scizor_bulletpunch.py [preview-dir]."""
import json
import re
import sys
from pathlib import Path
from zipfile import ZipFile

import pokemon

ROOT = Path(__file__).resolve().parents[2]
JAR = ROOT / "local/cobblemon.jar"
OUT = ROOT / "src/main/resources/assets/companions/bedrock/animations/companions_scizor.animation.json"
FX = (ROOT / "src/client/kotlin/dev/companions/spectacle/BulletPunch.kt").read_text()
contact = int(re.search(r"CONTACT = (\d+)", FX)[1])
beats = re.search(r"hits = doubleArrayOf\((.*?)\)", FX)[1]
hits = [contact + float(t) for t in beats.split(",")]
pokemon.FPS = 100  # five samples per game tick, so 1.8 and 3.6 stay exact
preview = Path(sys.argv[1]) if len(sys.argv) > 1 else None


def pose(p, tick, guard=0, dip=0, wind=0, reach=0, fan=0):
    """Plant both feet. Twist the thorax into the leading claw while the other chambers."""
    def key(bone, turn=None, move=None):
        p.key(bone, tick / 20, turn, move)

    key("body", move=(0, -3.4*dip, -1.1*reach))
    key("abdomen", (7*dip, 0, 0))
    key("thorax", (10*reach - 6*guard, 16*wind, 4*wind))
    key("head_pivot", (-6*dip - 8*reach + 5*guard, -14*wind, -4*wind))
    for side, s in (("right", -1), ("left", 1)):
        prefix = side + "_"
        hit = max(0, s*wind) * reach
        back = max(0, -s*wind) * guard
        key(prefix+"upper_leg", (-16*dip, -4*s*dip, 3*s*dip))
        key(prefix+"lower_leg", (27*dip, 0, 0))
        key(prefix+"foot", (-11*dip, 0, 0))
        key(prefix+"wing", (-22*fan, s*28*fan, s*8*fan))
        key(prefix+"lower_wing", (17*fan, 0, 0))
        key(prefix+"shoulder", (0, 0, 0), (0, -.9*guard, 1.6*back-3*hit))
        key(prefix+"upper_arm", (-14*guard, s*(8*guard + 68*hit - 28*back),
                                s*(-20*guard - 33*hit + 4*back)))
        key(prefix+"lower_arm", (0, s*(33*guard - 68*hit), s*(-22*guard + 31*hit)))
        key(prefix+"claw", (-31*guard, -s*7*guard, s*(3*guard - 12*hit)))
        key(prefix+"lower_claw", (0, 0, s*(12*guard - 17*hit)))


def frames(name):
    if name == "hold":
        yield (0,)
        yield (3, .14, .1)
        for i in range(19):
            tension = min(1, i / 14)
            yield (7+2*i, .68, .55+.17*tension, .28, 0, .16 + (-1)**i*.09*tension)
        yield (46, *loaded)
        yield (112, *loaded)
    elif name == "release":
        yield (0, *loaded)
        yield (7,)
    else:
        yield (0,)
        yield (5, .45, .16, -.15, 0, .24)
        yield (11, .82, .5, .24, 0, .07)
        yield (contact-5, 1, 1, .68, 0, -.15)
        yield (contact-2, 1, 1.08, .8, 0, .15)
        for i, at in enumerate(hits):
            last = i == 3
            yield (at, 1, .45 if last else .64, (-1)**(i+1), 1, 1 if last else .72)
            if not last:
                yield ((at + hits[i+1])/2, 1, .77, 0, .34, .52)
        yield (hits[-1]+1, 1, .46, .96, .98, .91)
        yield (hits[-1]+3, .85, .65, -.16, 0, .48)
        yield (hits[-1]+6, .27, .14, 0, 0, -.07)
        yield (hits[-1]+8,)


loaded = (.68, .72, .28, 0, .16)
with ZipFile(JAR) as pack:
    female = json.loads(pack.read("assets/cobblemon/bedrock/pokemon/models/0212_scizor/scizor_female.geo.json"))
    shared = {b["name"] for b in female["minecraft:geometry"][0]["bones"]}
for name in ("bulletpunch", "hold", "release"):
    rig = pokemon.Pokemon(JAR, "0212_scizor", model="scizor_male")
    for frame in frames(name):
        pose(rig, *frame)
    assert rig.keys.keys() <= shared
    rig.write(OUT, "animation.companions_scizor." + name, frame[0]/20)
    if preview and name != "release":
        preview.mkdir(parents=True, exist_ok=True)
        rig.stage(eye=(-3.8, 6.1, 2.05), look=(0, .35, 1.28), width=360, height=294)
        rig.scene.cycles.samples = 3
        for tick in ([0, 21, *hits, 34, 39] if name == "bulletpunch" else [9, 43]):
            rig.shoot(tick*5, str(preview / f"{name}_{tick:04.1f}.png"))
