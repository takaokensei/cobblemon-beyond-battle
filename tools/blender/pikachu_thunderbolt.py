"""Pikachu's Thunderbolt: it curls up while the charge builds, then leaps open and lets everything go.

    python tools/blender/pikachu_thunderbolt.py [folder for preview pictures] [step]

The clip goes on top of the idle pose. Times follow the official effect: the bolt lands at 1.3 s and the partner is
free again at 2.0 s.
"""
import math
import sys
from pathlib import Path
sys.path.insert(0, str(Path(__file__).parent))
from pokemon import Pokemon

ROOT = Path(__file__).resolve().parents[2]
CLIP = ROOT / "src/main/resources/assets/companions/bedrock/animations/companions_pikachu.animation.json"

p = Pokemon(ROOT / "local/cobblemon.jar", "0025_pikachu", model="pikachu_male")
p.seconds = 2.3
CURL, LOW, BURST, OPEN, DROP, LAND, REST = 0.32, 1.12, 1.26, 1.36, 1.72, 1.84, 2.02


def act(bone, curl, burst, land=(0, 0, 0), late=0.0, what="turn", shake=0.0, beat=0.0):
    """Curl up, tremble harder and harder, burst past the open pose, hang there shaking, land and settle."""
    mix = lambda a, k: tuple(v * k for v in a)
    poses = {0: (0, 0, 0), 0.10: mix(curl, -0.10), CURL: mix(curl, 0.82)}
    t, i = CURL + 0.12, 0
    while t < LOW - 0.06:
        grow = (t - CURL) / (LOW - CURL)
        jolt = shake * grow * (1 if i % 2 else -1)
        base = mix(curl, 0.82 + 0.18 * grow)
        poses[t] = (base[0] + jolt, base[1] + jolt * math.sin(i * 1.7 + beat), base[2] + jolt * 0.6 * math.cos(i * 2.3 + beat))
        t, i = t + 0.075, i + 1
    poses[LOW] = mix(curl, 1.14)
    poses[BURST] = mix(burst, 1.16)
    t = OPEN
    while t < DROP - 0.05:
        jolt = shake * 0.8 * (1 if i % 2 else -1)
        poses[t] = (burst[0] + jolt, burst[1] + jolt * math.sin(i * 1.7 + beat), burst[2] + jolt * 0.6)
        t, i = t + 0.075, i + 1
    poses[DROP] = mix(burst, 0.7)
    poses[LAND] = land
    poses[REST] = mix(land, -0.22)
    poses[p.seconds] = (0, 0, 0)
    p.flow(bone, poses, late, what)


# The whole body sinks, jumps with the discharge and lands with weight.
act("body", (0, -0.6, 0.8), (0, 6.6, -0.8), (0, -0.9, 0), what="move", shake=0.10)
act("torso", (16, 0, 0), (-15, 0, 0), (9, 0, 0), shake=1.4)
act("ftorso", (16, 0, 0), (-15, 0, 0), (9, 0, 0), shake=1.4)
act("torso2", (13, 0, 0), (-10, 0, 0), (6, 0, 0), late=0.01, shake=1.2, beat=1)
act("ftorso2", (13, 0, 0), (-10, 0, 0), (6, 0, 0), late=0.01, shake=1.2, beat=1)

# The chin goes to the chest and then up at the sky for the shout.
act("neck", (8, 0, 0), (-4, 0, 0), (5, 0, 0), late=0.01, shake=1.0, beat=2)
act("head", (16, 0, 0), (-6, 0, 0), (10, 0, 0), late=0.02, shake=2.0, beat=3)
for side, s in (("right", 1), ("left", -1)):
    act(f"ear_{side}", (-42, 0, -26 * s), (20, 0, 22 * s), (-22, 0, -14 * s), late=0.05, shake=4.0, beat=s)
    act(f"ear_{side}2", (-14, 0, 0), (12, 0, 0), (-12, 0, 0), late=0.09, shake=3.0, beat=1 + s)
    # Fists on the chest, then both arms thrown wide.
    act(f"arm_{side}", (-14, -14 * s, -12 * s), (-80, 25 * s, 122 * s), (-30, 8 * s, 34 * s), late=0.02, shake=3.0, beat=s)
    act(f"arm_{side}2", (0, -16 * s, 0), (0, 16 * s, 0), (0, 6 * s, 0), late=0.05, shake=2.0, beat=2 + s)
    # The feet push off, then hang apart.
    act(f"leg_{side}", (-10, 6 * s, 0), (30, -8 * s, 18 * s), (-10, 5 * s, 0), late=0.02, shake=1.4, beat=s)
    act(f"foot_{side}", (6, 0, 0), (26, 0, 0), (4, 0, 0), late=0.05, shake=1.2)
    # A set jaw, then eyes squeezed shut, then the shout. The parts swap places by a tenth of a pixel, as in the official faces.
    p.snap(f"eye_emote_{side}", {0: (0, 0, 0), 0.12: (0, 0, 0.1), LAND: (0, 0, 0)})
    p.snap(f"eyelid_{side}", {0: (0, 0, 0), 0.62: (0, 0, -0.1), BURST - 0.05: (0, 0, 0), LAND: (0, 0, -0.1), REST: (0, 0, 0)})
    p.snap(f"eye_{side}", {0: (0, 0, 0), 0.62: (0, 0, 0.1), BURST - 0.05: (0, 0, 0), LAND: (0, 0, 0.1), REST: (0, 0, 0)})
SHOUT = BURST - 0.05, DROP
for part, open_pose in (("mouth_closed", (0, 0, 0.1)), ("mouth_open1", (0, 0, -0.1)), ("mouth_open2", (0, -0.5, -0.1))):
    p.snap(part, {0: (0, 0, 0), SHOUT[0]: open_pose, SHOUT[1]: (0, 0, 0)})
p.snap("tongue2", {0: (0, 0, 0), SHOUT[0]: (0, 0, -0.1), SHOUT[1]: (0, 0, 0)})
p.snap("tongue2", {0: (0, 0, 0), SHOUT[0]: (0, 180, 0), SHOUT[1]: (0, 0, 0)}, what="turn")

# The tail stands up like a lightning rod while charging and cracks like a whip on the burst.
act("tail", (30, -40, 0), (-34, -30, 0), (14, 0, 0), late=0.03, shake=2.2)
act("tail2", (10, 0, 0), (-16, 0, 0), (8, 0, 0), late=0.07, shake=2.6, beat=1)
act("tail3", (12, 0, 0), (-24, 0, 0), (12, 0, 0), late=0.12, shake=3.4, beat=2)

if __name__ == "__main__":
    p.write(CLIP, "animation.companions_pikachu.thunderbolt")
    print("Wrote", CLIP.relative_to(ROOT))
    if len(sys.argv) > 1:
        out = Path(sys.argv[1])
        p.stage(eye=(-2.1, 2.5, 1.2), look=(0, 0.0, 0.85), width=300, height=300)
        step = int(sys.argv[2]) if len(sys.argv) > 2 else 2
        for f in range(0, round(p.seconds * 20) + 1, step):
            p.shoot(f, str(out / f"{f:03d}.png"))
