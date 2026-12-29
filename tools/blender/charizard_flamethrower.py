"""Charizard's Flamethrower: a deep breath, a lunge, and a body that fights the push of its own fire.

    python tools/blender/charizard_flamethrower.py [folder for preview pictures]

The clip goes on top of the idle pose, so the partner keeps breathing and its head still follows the target.
Times match `Timing`: 0.4 s of charge, 1.2 s of fire and 0.4 s of rest.
"""
import sys
from pathlib import Path
sys.path.insert(0, str(Path(__file__).parent))
from pokemon import Pokemon

ROOT = Path(__file__).resolve().parents[2]
CLIP = ROOT / "src/main/resources/assets/companions/bedrock/animations/companions_charizard.animation.json"

p = Pokemon(ROOT / "local/cobblemon.jar", "0006_charizard")


act = p.act

# Chest and hips: down and back to load, then forward with the whole weight.
act("torso", (-9, 5, 0), (15, -4, 0), (11, 0, 0), shake=0.7)
act("torso", (0, -0.5, 2.2), (0, -1.6, -3.8), (0, -1.2, -2.4), what="move", shake=0.12)
act("torso2", (-13, 6, 0), (12, -5, 0), (8, 0, 0), late=0.02, shake=0.8, beat=1)

# The neck coils into an S, then shoots straight at the target. The head stays on it during the whole jet.
act("neck", (-24, 5, 0), (20, -4, 0), (13, 0, 0), late=0.02, shake=0.9)
act("neck2", (-10, 3, 0), (4, 0, 0), (3, 0, 0), late=0.03, shake=0.9, beat=1)
act("neck3", (14, 0, 0), (-14, 0, 0), (-11, 0, 0), late=0.04, shake=1.0, beat=2)
act("neck4", (20, 0, 0), (-20, 0, 0), (-14, 0, 0), late=0.05, shake=1.2, beat=3)
act("head", (16, 0, 3), (-20, 0, -2), (-11, 0, 0), late=0.05, shake=1.6, beat=4)

# The mouth opens wide only for the fire and trembles with it.
act("jaw", (-16, 0, 0), (-44, 0, 0), (-38, 0, 0), shake=3)
act("tongue", (0, 0, 0), (-10, 0, 0), (-8, 0, 0), late=0.03, shake=2)

# Arms pull in with the breath and are thrown back by the shot, which opens the wings. Left mirrors right.
for side, s in (("right", 1), ("left", -1)):
    act(f"shoulder_{side}", (0, 14 * s, 8 * s), (0, -22 * s, -10 * s), (0, -14 * s, -6 * s), late=0.03, shake=0.8)
    act(f"arm_{side}", (0, 16 * s, 12 * s), (0, -26 * s, -14 * s), (0, -17 * s, -9 * s), late=0.06, shake=1.0, beat=1)
    act(f"forearm_{side}", (0, -20 * s, 6 * s), (0, 14 * s, -8 * s), (0, 5 * s, -4 * s), late=0.09, shake=1.2, beat=2)
    act(f"wing_{side}_base", (0, -20 * s, -6 * s), (0, 34 * s, 12 * s), (0, 24 * s, 8 * s), late=0.03, shake=1.2)
    act(f"wing_{side}_bend", (0, -8 * s, -10 * s), (0, 12 * s, 14 * s), (0, 8 * s, 9 * s), late=0.07, shake=1.6, beat=1)
    act(f"wing_{side}_mid", (0, -6 * s, -8 * s), (0, 10 * s, 12 * s), (0, 6 * s, 8 * s), late=0.11, shake=2.0, beat=2)

# The tail balances the lunge and arrives last, like a whip.
for i, (up, out) in enumerate(((8, 5), (9, 7), (11, 9), (12, 11), (12, 12))):
    name = "tail" if i == 0 else f"tail{i + 1}"
    act(name, (up, out, 0), (-up * 1.2, -out, 0), (-up * 0.6, -out * 0.4, 0), late=0.03 + 0.035 * i, shake=0.5 + 0.35 * i, beat=i)

p.write(CLIP, "animation.companions_charizard.flamethrower")
print("Wrote", CLIP.relative_to(ROOT))
if len(sys.argv) > 1:
    out = Path(sys.argv[1])
    p.stage(eye=(-9.0, 3.2, 2.6), look=(0, 0.2, 1.7))
    step = int(sys.argv[2]) if len(sys.argv) > 2 else 2
    for f in range(0, round(p.seconds * 20) + 1, step):
        p.shoot(f, str(out / f"{f:03d}.png"))
