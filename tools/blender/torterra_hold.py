"""Torterra strains the shell upward for Rock Slide while the trainer holds G.

    python tools/blender/torterra_hold.py [folder for preview pictures]

The front legs rise first, the shell leans back, then the tree and crown lag
behind. The 5.6 s hold keeps a heavy tremble; release unwinds in 0.35 s.
"""
import math
import sys
from pathlib import Path
sys.path.insert(0, str(Path(__file__).parent))
from pokemon import Pokemon

ROOT = Path(__file__).resolve().parents[2]
CLIP = ROOT / "src/main/resources/assets/companions/bedrock/animations/companions_torterra.animation.json"
IN, FULL, OUT = 0.38, 2.0, 0.35
WAIT = 5.6

# bone: (pose, tremble, arrival delay, channel). The shell leads, legs unfold
# beneath it, and the tree/leaves follow the tilt a beat later.
POSES = {
    "torso_move": ((0, 1.1, 0.5), 0.08, 0.0, "move"),
    "torso": ((15, 0, 0), 1.05, 0.0, "turn"),
    "head": ((-15, 0, 0), 0.9, 0.06, "turn"),
    "jaw": ((8, 0, 0), 0.5, 0.08, "turn"),
    "tail": ((-8, 0, 0), 0.65, 0.05, "turn"),
    "tail2": ((-12, 0, 0), 0.8, 0.08, "turn"),
    "tail3": ((-14, 0, 0), 1.0, 0.11, "turn"),
    "tree": ((-16, 8, -10), 1.15, 0.16, "turn"),
    "leaves2": ((8, -5, 10), 1.5, 0.21, "turn"),
    "outerleaves2": ((5, -4, 7), 1.7, 0.25, "turn"),
}
for side, sign in (("left", 1), ("right", -1)):
    POSES[f"leg_front_{side}"] = ((28, -9 * sign, 0), 0.9, 0.09, "turn")
    POSES[f"leg_front_{side}_move"] = ((0, 8.0, 0), 0.18, 0.11, "move")
    POSES[f"foot_front_{side}"] = ((-17, 8 * sign, 0), 1.1, 0.15, "turn")


def _bone(key):
    return key[:-5] if key.endswith("_move") else key


def model(seconds):
    p = Pokemon(ROOT / "local/cobblemon.jar", "0389_torterra", "ground_idle")
    p.seconds = seconds
    return p


def hold():
    p = model(WAIT)
    for n, (key, (pose, shake, late, what)) in enumerate(POSES.items()):
        bone = _bone(key)
        if bone not in p.bones:
            continue
        precharge = (0, 0, 0) if key.startswith(("leg_front_", "foot_front_")) else tuple(-0.08 * v for v in pose)
        keys = {0: (0, 0, 0), 0.12: precharge, IN: tuple(0.12 * v for v in pose)}
        t, i = IN + 0.10, 0
        while t < WAIT - 0.10:
            grow = min(1.0, max(0.0, (t + late - IN) / (FULL - IN)))
            grow = grow * grow * (3 - 2 * grow)
            jolt = shake * (0.16 + 0.84 * grow) * (1 if i % 2 else -1)
            breath = 1.0 + 0.12 * grow + 0.055 * math.sin(t * 3.2 + n * 0.31)
            if key == "torso_move":
                keys[t] = (0, pose[1] * grow + 0.12 * math.sin(t * 2.4), pose[2] * grow + 0.08 * math.cos(t * 2.1))
            elif key in ("tree", "leaves2", "outerleaves2"):
                wave = math.sin(t * 2.5 - n * 0.55)
                keys[t] = (pose[0] * grow + 2.8 * wave + jolt * 0.35,
                           pose[1] * grow + 2.2 * math.cos(t * 2.0 - n * 0.5),
                           pose[2] * grow + 2.3 * math.sin(t * 2.2 - n * 0.4))
            else:
                keys[t] = (pose[0] * grow * breath + jolt,
                           pose[1] * grow * breath + jolt * 0.45 * math.sin(i * 1.8 + n),
                           pose[2] * grow * breath + jolt * 0.38 * math.cos(i * 2.1 + n))
            t, i = t + 0.075, i + 1
        keys[max(IN, FULL - late)] = pose
        keys[WAIT] = pose
        p.flow(bone, keys, late, what)
    return p


def release():
    p = model(OUT)
    for key, (pose, _, _, what) in POSES.items():
        bone = _bone(key)
        if bone in p.bones:
            p.flow(bone, {0: pose, OUT: (0, 0, 0)}, 0, what)
    return p


if __name__ == "__main__":
    release().write(CLIP, "animation.companions_torterra.release")
    p = hold()
    p.write(CLIP, "animation.companions_torterra.hold")
    print("Wrote hold & release to", CLIP.relative_to(ROOT))
    if len(sys.argv) > 1:
        out = Path(sys.argv[1])
        out.mkdir(parents=True, exist_ok=True)
        p.stage(eye=(-9.0, 4.8, 3.3), look=(0, 0.0, 2.0), width=480, height=360)
        for f in (0, 20, 40, 70, 112):
            p.shoot(f, str(out / f"torterra_{f:03d}.png"))
        p.stage(eye=(9.0, -6.8, 4.8), look=(0, 0.0, 2.0), width=480, height=360)
        p.shoot(40, str(out / "torterra_behind_full.png"))
        r = release()
        r.stage(eye=(-9.0, 4.8, 3.3), look=(0, 0.0, 2.0), width=480, height=360)
        r.shoot(7, str(out / "torterra_release_007.png"))
