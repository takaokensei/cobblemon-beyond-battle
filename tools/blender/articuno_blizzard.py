"""Articuno's Blizzard: it opens its wings, beats the storm up, stops dead with the wings high, and one last beat breaks the ice.

    python tools/blender/articuno_blizzard.py [folder for preview pictures] [step]

The clip goes on top of the idle pose. Times follow Stillness.kt: time stops at 2.85 s and the ice breaks at 3.8 s.
"""
import math
import sys
from pathlib import Path
sys.path.insert(0, str(Path(__file__).parent))
from pokemon import Pokemon

ROOT = Path(__file__).resolve().parents[2]
CLIP = ROOT / "src/main/resources/assets/companions/bedrock/animations/companions_articuno.animation.json"

p = Pokemon(ROOT / "local/cobblemon.jar", "0144_articuno")
p.seconds = 5.5
OPEN, BEATS, STOP, BREAK, HOLD, FOLD = 0.55, (0.95, 1.38, 1.78, 2.15, 2.48), 2.85, 3.78, 4.35, 5.05


def act(bone, high, low, late=0.0, what="turn", still=1.1, last=1.35):
    """Wing beats that get faster, the high pose held without a tremble, and the last and strongest beat."""
    mix = lambda a, k: tuple(v * k for v in a)
    poses = {0: (0, 0, 0), OPEN: high}
    for i, t in enumerate(BEATS):
        grow = 0.75 + 0.07 * i
        poses[t] = mix(low, grow)
        poses[t + (((BEATS + (STOP,))[i + 1]) - t) * 0.55] = mix(high, grow + 0.1)
    poses[STOP] = mix(high, still)
    poses[BREAK - 0.12] = mix(high, still)
    poses[BREAK + 0.04] = mix(low, last)
    poses[HOLD] = mix(low, 0.8)
    poses[FOLD] = mix(high, 0.10)
    poses[p.seconds] = (0, 0, 0)
    p.flow(bone, poses, late, what)


act("body", (0, 1.6, 0.8), (0, 3.2, -0.6), what="move")
act("torso", (-14, 0, 0), (8, 0, 0))
act("chest", (-8, 0, 0), (6, 0, 0), late=0.02)
act("neck", (-6, 0, 0), (10, 0, 0), late=0.03)
act("head", (12, 0, 0), (-10, 0, 0), late=0.04)
act("jaw", (6, 0, 0), (22, 0, 0), late=0.02)
for side, s in (("left", 1), ("right", -1)):
    act(f"wing_open_{side}", (0, 10 * s, -44 * s), (0, -16 * s, 30 * s), late=0.02)
    act(f"wing_open_{side}2", (0, 6 * s, -20 * s), (0, -6 * s, 20 * s), late=0.06)
    act(f"wing_open_{side}3", (0, 4 * s, -12 * s), (0, -6 * s, 18 * s), late=0.10)
    act(f"wing_open_{side}4", (0, 4 * s, -8 * s), (0, -4 * s, 16 * s), late=0.13)
    act(f"wing_open_{side}5", (0, 2 * s, -6 * s), (0, -4 * s, 14 * s), late=0.16)
    act(f"leg_{side}", (16, 0, 0), (24, 0, 0), late=0.04)
for i, k in ((2, 1), (5, 1), (8, 1.2), (11, 1.4), (14, 1.7), (17, 2)):
    act(f"tail{i}", (-5 * k, 3 * k, 0), (6 * k, -3 * k, 0), late=0.03 * i)
act("crown", (-14, 0, 0), (12, 0, 0), late=0.08)

# The open and the folded wings are two sets of parts that swap by size.
ONE, NONE = (1, 1, 1), (0.001, 0.001, 0.001)
for t, size in ((0, NONE), (0.16, NONE), (0.42, ONE), (FOLD - 0.05, ONE), (FOLD + 0.2, NONE), (p.seconds, NONE)):
    p.key("wings_open", t, scale=size)
for t, size in ((0, ONE), (0.14, ONE), (0.28, NONE), (FOLD + 0.08, NONE), (FOLD + 0.24, ONE), (p.seconds, ONE)):
    p.key("wings_closed", t, scale=size)

if __name__ == "__main__":
    p.write(CLIP, "animation.companions_articuno.blizzard")
    print("Wrote", CLIP.relative_to(ROOT))
    if len(sys.argv) > 1:
        out = Path(sys.argv[1])
        p.stage(eye=(-5.8, 6.8, 2.2), look=(0, 0, 1.6), width=300, height=300)
        step = int(sys.argv[2]) if len(sys.argv) > 2 else 2
        for f in range(0, round(p.seconds * 20) + 1, step):
            p.shoot(f, str(out / f"{f:03d}.png"))
