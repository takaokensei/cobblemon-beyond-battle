"""Dragonite's Draco Meteor: it swallows a breath, throws the head back to breathe a light into the sky, and calls the rocks down.

    python tools/blender/dragonite_dracometeor.py [folder for preview pictures] [step]

The clip goes on top of the idle pose. Times follow Starfall.kt: light from 0.8 to 1.7 s, the big rock at 3.9 s.
"""
import math
import sys
from pathlib import Path
sys.path.insert(0, str(Path(__file__).parent))
from pokemon import Pokemon

ROOT = Path(__file__).resolve().parents[2]
CLIP = ROOT / "src/main/resources/assets/companions/bedrock/animations/companions_dragonite.animation.json"

p = Pokemon(ROOT / "local/cobblemon.jar", "0149_dragonite")
p.seconds = 5.7
BREATH, ROAR, STOP, LIFT, CALL, HOLD, BACK = 0.52, 0.80, 1.75, 2.75, 3.35, 4.3, 5.1


def act(bone, breath, roar, lift, call, late=0.0, what="turn", shake=0.0, beat=0.0):
    """Curl up on the breath, burst open for the roar, raise everything, and bring it all down."""
    mix = lambda a, k: tuple(v * k for v in a)
    poses = {0: (0, 0, 0), BREATH: breath, ROAR: mix(roar, 1.1)}
    t, i = ROAR + 0.1, 0
    while t < STOP:
        jolt = shake * (1 if i % 2 else -1)
        poses[t] = (roar[0] + jolt, roar[1] + jolt * math.sin(i * 1.7 + beat), roar[2] + jolt * 0.6 * math.cos(i * 2.3 + beat))
        t, i = t + 0.09, i + 1
    poses[LIFT] = lift
    poses[CALL - 0.17] = mix(lift, 1.15)
    poses[CALL] = mix(call, 1.12)
    poses[HOLD] = call
    poses[BACK] = mix(call, -0.06)
    poses[p.seconds] = (0, 0, 0)
    p.flow(bone, poses, late, what)


act("body", (0, -2.2, 0.8), (0, 0.6, 0.6), (0, 1.4, 1.2), (0, -1.6, -2.6), what="move", shake=0.08)
act("torso", (16, 0, 0), (-16, 0, 0), (-12, 0, 0), (20, 0, 0), shake=0.5)
act("chest2", (8, 0, 0), (-10, 0, 0), (-8, 0, 0), (9, 0, 0), late=0.03, shake=0.5)
act("neck", (14, 0, 0), (-26, 0, 0), (-10, 0, 0), (-6, 0, 0), late=0.03, shake=0.8)
act("head", (18, 0, 0), (-36, 0, 0), (-14, 0, 0), (-14, 0, 0), late=0.04, shake=1.2)
for side, s in (("right", 1), ("left", -1)):
    act(f"arm_{side}", (-18, -22 * s, 12 * s), (26, 30 * s, -16 * s), (-52, 20 * s, 34 * s), (-26, -46 * s, -22 * s), late=0.03, shake=1.6, beat=s)
    act(f"arm_{side}2", (-20, -18 * s, 0), (-14, 8 * s, 0), (-22, 0, 10 * s), (-8, -10 * s, 0), late=0.06, shake=1.8, beat=s)
    act(f"hand_{side}", (-14, 0, 0), (18, 0, 0), (22, 0, 0), (-20, 0, 0), late=0.09, shake=2.0, beat=s)
    act(f"wing_{side}", (0, 26 * s, 0), (0, -30 * s, 14 * s), (0, -36 * s, 24 * s), (0, 20 * s, -18 * s), late=0.05, shake=1.5, beat=s)
    act(f"wing_{side}2", (0, 20 * s, 0), (0, -18 * s, 6 * s), (0, -22 * s, 10 * s), (0, 12 * s, -10 * s), late=0.10, shake=1.8, beat=s)
    act(f"antenna_{side}", (-16, 0, 0), (24, 0, 0), (12, 0, 0), (-26, 0, 0), late=0.09, shake=2.2, beat=s)
    act(f"antenna_{side}2", (-12, 0, 0), (26, 0, 0), (14, 0, 0), (-28, 0, 0), late=0.14, shake=2.4, beat=s)
    act(f"leg_{side}", (-10, 5 * s, 0), (10, 6 * s, 0), (8, 6 * s, 0), (-12 if s > 0 else 16, 0, 0), late=0.01)
for i in range(1, 6):
    act(f"tail{i}", (5, 0, 0), (-9, 0, 0), (-7, 5, 0), (11, -4, 0), late=0.04 * i, shake=0.4)

# The mouths sit in one place, and the jaw that is a tenth of a pixel lower and larger is the one that shows.
p.snap("mouth_open", {0: (0, 0, 0), BREATH: (0, -0.1, -0.2), STOP: (0, 0, 0), CALL: (0, -0.1, -0.2), HOLD: (0, 0, 0)})
p.snap("mouth_closed", {0: (0, 0, 0), BREATH: (0, 0.2, 0.4), STOP: (0, 0, 0), CALL: (0, 0.2, 0.4), HOLD: (0, 0, 0)})

if __name__ == "__main__":
    p.write(CLIP, "animation.companions_dragonite.dracometeor")
    print("Wrote", CLIP.relative_to(ROOT))
    if len(sys.argv) > 1:
        out = Path(sys.argv[1])
        p.stage(eye=(-5.4, 6.4, 1.6), look=(0, 0.2, 1.7), width=300, height=300)
        step = int(sys.argv[2]) if len(sys.argv) > 2 else 2
        for f in range(0, round(p.seconds * 20) + 1, step):
            p.shoot(f, str(out / f"{f:03d}.png"))
