"""Gengar's Shadow Ball: it gathers the dark between its hands, leans back as the ball swells, then hurls itself after it.

    python tools/blender/gengar_shadowball.py [folder for preview pictures] [step]

The clip goes on top of the idle pose. Times follow Umbra.kt: the ball leaves at 3.0 s and lands at 3.4 s.
"""
import math
import sys
from pathlib import Path
sys.path.insert(0, str(Path(__file__).parent))
from pokemon import Pokemon

ROOT = Path(__file__).resolve().parents[2]
CLIP = ROOT / "src/main/resources/assets/companions/bedrock/animations/companions_gengar.animation.json"

p = Pokemon(ROOT / "local/cobblemon.jar", "0094_gengar")
p.seconds = 5.0
# From STILL on nothing trembles: it holds the ball, and grins.
GATHER, STILL, WIND, THROW, HOLD, BACK = 0.5, 2.35, 2.86, 3.04, 3.6, 4.3


def act(bone, gather, swell, throw, late=0.0, what="turn", shake=0.0, beat=0.0):
    """Close around the ball, strain harder as it grows, wind up, hurl it, hang on the follow-through and settle."""
    mix = lambda a, k: tuple(v * k for v in a)
    poses = {0: (0, 0, 0), 0.10: mix(gather, -0.12), GATHER: mix(gather, 1.08)}
    t, i = GATHER + 0.13, 0
    while t < WIND - 0.10:
        grow = (t - GATHER) / (WIND - GATHER)
        jolt = shake * grow * max(0.0, min(1.0, (STILL - t) / 0.2)) * (1 if i % 2 else -1)
        base = tuple(a + (b - a) * grow for a, b in zip(gather, swell))
        poses[t] = (base[0] + jolt, base[1] + jolt * math.sin(i * 1.7 + beat), base[2] + jolt * 0.6 * math.cos(i * 2.3 + beat))
        t, i = t + 0.09, i + 1
    poses[WIND] = mix(swell, 1.18)
    poses[THROW] = mix(throw, 1.12)
    poses[HOLD] = mix(throw, 0.9)
    poses[BACK] = mix(throw, -0.10)
    poses[p.seconds] = (0, 0, 0)
    p.flow(bone, poses, late, what)


# The round body is the whole pose: it hunches over the ball, rocks back with it and lunges.
act("body", (0, -0.8, -0.4), (0, -0.4, 2.6), (0, 0.6, -4.2), what="move", shake=0.10)
act("torso", (10, 0, 0), (-17, 0, 0), (25, 0, 0), shake=1.0)
for side, s in (("right", 1), ("left", -1)):
    # Arms point sideways at rest and the body is wide, so the shoulders slide forward for the hands to meet in front.
    act(f"arm_{side}", (0, -72 * s, 24 * s), (-8, -62 * s, 26 * s), (-14, -86 * s, 30 * s), late=0.02, shake=2.4, beat=s)
    act(f"arm_{side}", (0, -3.5, -7.5), (-1.5 * s, -2.5, -7), (1.5 * s, -1, -8.5), late=0.02, what="move", shake=0.15, beat=s)
    act(f"arm_{side}2", (0, -30 * s, 0), (0, -26 * s, 0), (0, 12 * s, 0), late=0.05, shake=2.6, beat=1 + s)
    for finger, k in (("index", 1), ("middle", 1.1), ("ring", 1)):
        act(f"finger_{side}_{finger}", (0, -30 * s * k, 0), (0, -14 * s * k, 0), (0, 22 * s * k, 0), late=0.07, shake=3.0, beat=k + s)
    act(f"ear_{side}", (-10, 0, 0), (16, 0, -10 * s), (-28, 0, 8 * s), late=0.06, shake=2.4, beat=s)
    # One foot behind the other, so it does not slide forward as a block.
    act(f"leg_{side}", (0, 6 * s, 0), (12, 8 * s, 0), (-14 if s > 0 else 24, 0, 0), late=0.01, shake=0.6)
act("tail", (10, 0, 0), (-18, 0, 0), (22, 0, 0), late=0.05, shake=1.6)
act("tail2", (8, 0, 0), (-16, 0, 0), (26, 0, 0), late=0.10, shake=2.2, beat=1)

# It squints while it strains, then opens wide and cackles as the ball leaves. Parts swap places by a tenth of a pixel.
for side in ("right", "left"):
    p.snap(f"half_eyelid_{side}", {0: (0, 0, 0), GATHER: (0, 0, -0.2), STILL: (0, 0, 0)})
p.snap("mouth_closed", {0: (0, 0, 0), STILL: (0, 0, 0.2), BACK: (0, 0, 0)})
p.snap("mouth_open", {0: (0, 0, 0), STILL: (0, 0, -0.2), BACK: (0, 0, 0)})

if __name__ == "__main__":
    p.write(CLIP, "animation.companions_gengar.shadowball")
    print("Wrote", CLIP.relative_to(ROOT))
    if len(sys.argv) > 1:
        out = Path(sys.argv[1])
        p.stage(eye=(-3.4, 4.2, 2.0), look=(0, 0.2, 1.0), width=300, height=300)
        step = int(sys.argv[2]) if len(sys.argv) > 2 else 2
        for f in range(0, round(p.seconds * 20) + 1, step):
            p.shoot(f, str(out / f"{f:03d}.png"))
