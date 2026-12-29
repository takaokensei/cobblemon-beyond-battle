"""From repo root: blender -b --factory-startup -P art/lapras/animate.py -- [preview folder].
The supplied rig and texture stay local. Only additive Blender channels are exported.
"""
import sys
from math import sin, pi
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
sys.path.insert(0, str(ROOT / "tools/blender"))
from pokemon import Pokemon, FPS

OUT = ROOT / "src/main/resources/assets/companions/bedrock/animations/companions_lapras.animation.json"
args = sys.argv[sys.argv.index("--")+1:] if "--" in sys.argv else []
preview = Path(args[0]) if args else None


def posture(p, tick, pull, lift, open_jaw, paddle, roll=0, lag=0):
    """Positive pull coils the neck back. Counter-rotate the head to keep the muzzle forward."""
    def k(bone, r, m=None, delay=0):
        p.key(bone, (tick + delay*lag)/FPS, turn=r, move=m)

    k("body", (-2*pull, 0, roll), (0, .55*lift, 1.25*pull))
    k("torso", (-3*pull, 0, -.5*roll))
    k("shell", (4*pull, 0, 1.4*roll), (0, .45*lift, .45*pull), 1)
    k("neck2", (-17*pull, -roll, -.8*roll))
    k("neck3", (-10*pull, .6*roll, -.4*roll))
    k("head", (25*pull - 5*lift, .4*roll, roll))
    k("jaw", (36*open_jaw, 0, 0))
    k("tail", (8*lift, 6*roll, 0), delay=1)
    k("tail2", (10*lift, -4*roll, 0), delay=2)
    for side, s in (("left", 1), ("right", -1)):
        k("ear_"+side, (12*pull, s*10*open_jaw, -s*7*lift), delay=1)
        k("leg_front_"+side, (3*paddle, s*16*paddle, -s*12*lift), delay=1)
        k("leg_front_"+side+"2", (0, s*7*paddle, -s*8*lift), delay=2)
        k("leg_back_"+side, (-6*paddle, -s*9*paddle, -s*4*lift), delay=1)


# Official 1.8.4 timeline: pilot at 27, contact at 29, target burst at 39, frost at 44.
def beam(p):
    for key in (
        (0, 0, 0, 0, 0), (6, .08, .12, .04, .11, .35),
        (14, .42, .45, .19, .54, 1.8, 1),
        (22, .9, .88, .32, .92, 1, 1),
        (24, 1, 1, .45, 1, .6, 1),
        (27, -.87, -.18, 1.12, -.96, -.8, 1),
        (30, -.65, -.08, .94, -.76, -.4, 1),
        (34, -.74, -.16, 1, -.92, .24, 1),
        (38, -.66, -.09, .96, -.83, .48, 1),
        (40, -.8, -.2, 1.05, -1, -.3, 1),
        (45, -.64, -.12, .92, -.7, -.48, 1),
        (49, -.54, .06, .7, -.45, .35, 1),
        (53, .08, .24, .12, .12, .48, 1),
        (58, 0, 0, 0, 0),
    ):
        posture(p, *key)


def hold(p):
    posture(p, 0, 0, 0, 0, 0)
    posture(p, 5, -.06, -.1, .04, -.1)
    for t in range(8, 40, 4):
        f = t / 40
        posture(p, t, .48*f, .74*f, .25*f, .7*f, 1.6*sin(t*pi/20))
    posture(p, 40, *loaded)
    for t in range(42, 112, 2):
        breath = sin((t-40)*pi/12)
        posture(p, t, .48 + .022*breath, .74 + .07*breath, .25 + .02*breath,
                .7 - .08*breath, .42*sin((t-40)*pi/6))
    posture(p, 112, *loaded)


def release(p):
    posture(p, 0, *loaded)
    posture(p, 3, .26, .38, .22, .45)
    posture(p, 7, 0, 0, 0, 0)


loaded = (.48, .74, .25, .7, 0)
for name, make, ticks, samples in (
    ("icebeam", beam, 58, [0, 14, 24, 27, 34, 40, 49, 58]),
    ("hold", hold, 112, [10, 25, 40, 48]),
    ("release", release, 7, [0, 3, 5, 7]),
):
    rig = Pokemon(ROOT / "local/cobblemon.jar", "0131_lapras")
    make(rig)
    rig.write(OUT, "animation.companions_lapras."+name, ticks / FPS)
    if preview:
        preview.mkdir(parents=True, exist_ok=True)
        rig.stage(eye=(-6.7, 3.4, 1.95), look=(0, .35, 1.25), width=384, height=280)
        rig.scene.cycles.samples = 3
        for tick in samples:
            rig.shoot(tick, str(preview / f"{name}_{tick:03d}.png"))
