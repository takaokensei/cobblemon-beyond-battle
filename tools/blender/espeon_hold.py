"""Espeon lifts into a calm Psychic stance while the trainer holds G.

    python tools/blender/espeon_hold.py [folder for preview pictures]

The 5.6 s hold rises onto the toes, opens the ears and fans the split tail.
The 0.35 s release unwinds that full pose as Psychic begins.
"""
import math
import sys
from pathlib import Path
sys.path.insert(0, str(Path(__file__).parent))
from pokemon import Pokemon

ROOT = Path(__file__).resolve().parents[2]
CLIP = ROOT / "src/main/resources/assets/companions/bedrock/animations/companions_espeon.animation.json"
IN, FULL, OUT = 0.40, 2.0, 0.35
WAIT = 5.6

# pose, tremble, arrival delay, channel. The torso leads the rise; front legs,
# ears and the two tail fans follow at different times.
POSES = {
    "body_move": ((0, 0.35, 0.0), 0.08, 0.0, "move"),
    "waist_move": ((0, 2.0, 0.0), 0.10, 0.0, "move"),
    "torso": ((-15, 0, 0), 0.75, 0.0, "turn"),
    "torso2": ((-10, 0, 0), 0.7, 0.02, "turn"),
    "torso3": ((-7, 0, 0), 0.6, 0.04, "turn"),
    "ftorso2": ((-5, 0, 0), 0.5, 0.06, "turn"),
    "ftorso3": ((-3, 0, 0), 0.45, 0.08, "turn"),
    "neck": ((-14, 0, 0), 0.9, 0.10, "turn"),
    "head": ((-13, 0, 0), 0.9, 0.12, "turn"),
    "head_angle": ((-7, 0, 0), 0.7, 0.14, "turn"),
}
for side, sign in (("left", 1), ("right", -1)):
    POSES[f"front_leg_{side}"] = ((-14, 5 * sign, 0), 0.5, 0.12, "turn")
    POSES[f"elbow_{side}"] = ((20, -7 * sign, 0), 0.6, 0.16, "turn")
    POSES[f"frontpaw_{side}"] = ((8, 0, 7 * sign), 0.7, 0.20, "turn")
    POSES[f"frontpaw_{side}_move"] = ((0, 0.8, 0), 0.12, 0.0, "move")
    # In the geo the second segment labels cross: ear_left owns ear2_right.
    POSES[f"ear_{side}"] = ((10, 0, -38 * sign), 1.0, 0.12, "turn")
    ear_tip = "right" if side == "left" else "left"
    POSES[f"ear2_{ear_tip}"] = ((4, 0, -26 * sign), 1.0, 0.17, "turn")
    POSES[f"ear_scruff_{side}"] = ((-5, 0, -16 * sign), 0.8, 0.20, "turn")

# A high, loose tail arc, with the two end fans opening at separate moments.
for index, bone in enumerate(("tail", "tail2", "tail3", "tail4", "tail5")):
    POSES[bone] = ((-16 + index * 2, 0, 0), 0.7 + index * 0.12, 0.06 + index * 0.035, "turn")
for side, sign in (("left", 1), ("right", -1)):
    POSES[f"tail_{side}"] = ((-6, 38 * sign, 12 * sign), 1.1, 0.22 if side == "left" else 0.26, "turn")
    POSES[f"tail_{side}2"] = ((-4, 46 * sign, 16 * sign), 1.35, 0.28 if side == "left" else 0.33, "turn")


def _bone(key):
    return key[:-5] if key.endswith("_move") else key


def model(seconds):
    p = Pokemon(ROOT / "local/cobblemon.jar", "0196_espeon", "ground_idle")
    p.seconds = seconds
    return p


def hold():
    p = model(WAIT)
    for n, (key, (pose, shake, late, what)) in enumerate(POSES.items()):
        bone = _bone(key)
        if bone not in p.bones:
            continue
        if key.startswith("frontpaw_") and key.endswith("_move"):
            preload, starting_pose = tuple(0.8 * v for v in pose), pose
        else:
            preload = (0, 0, 0) if key.startswith("frontpaw_") else tuple(-0.08 * v for v in pose)
            starting_pose = tuple(0.12 * v for v in pose)
        keys = {0: (0, 0, 0), 0.14: preload, IN: starting_pose}
        t, i = IN + 0.10, 0
        while t < WAIT - 0.10:
            grow = min(1.0, max(0.0, (t + late - IN) / (FULL - IN)))
            grow = grow * grow * (3 - 2 * grow)
            jolt = shake * (0.16 + 0.84 * grow) * (1 if i % 2 else -1)
            if key.startswith("frontpaw_") and key.endswith("_move"):
                keys[t] = (0, pose[1] * (0.92 + 0.08 * grow) + 0.04 * math.sin(t * 3.0 + n), 0)
            elif key in ("body_move", "waist_move"):
                lift = pose[1] * grow + (0.05 if key == "body_move" else 0.13) * math.sin(t * 2.8 + n)
                keys[t] = (0.0, lift, pose[2] * grow + 0.05 * math.sin(t * 2.1 + n))
            elif key.startswith("tail"):
                wave = math.sin(t * 2.7 - n * 0.62)
                drift = math.cos(t * 2.0 - n * 0.47)
                keys[t] = (pose[0] * grow + 2.4 * wave, pose[1] * grow + 2.5 * drift + jolt * 0.25,
                           pose[2] * grow + jolt * 0.35 * math.sin(i * 1.4 + n))
            else:
                breath = 1.0 + 0.09 * grow + 0.045 * math.sin(t * 3.0 + n * 0.35)
                ear_twitch = 1.4 * math.sin(t * 3.2 + n * 0.8) if key.startswith("ear") else 0.0
                keys[t] = (pose[0] * grow * breath + jolt,
                           pose[1] * grow * breath + jolt * 0.4 * math.sin(i * 1.7 + n),
                           pose[2] * grow * breath + ear_twitch + jolt * 0.35 * math.cos(i * 2.0 + n))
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
    release().write(CLIP, "animation.companions_espeon.release")
    p = hold()
    p.write(CLIP, "animation.companions_espeon.hold")
    print("Wrote hold & release to", CLIP.relative_to(ROOT))
    if len(sys.argv) > 1:
        out = Path(sys.argv[1])
        out.mkdir(parents=True, exist_ok=True)
        p.stage(eye=(-4.5, 5.2, 1.9), look=(0, 0.0, 1.05), width=480, height=360)
        for f in (0, 20, 40, 70, 112):
            p.shoot(f, str(out / f"espeon_{f:03d}.png"))
        p.stage(eye=(6.0, -4.5, 4.6), look=(0, 0.0, 1.1), width=480, height=360)
        p.shoot(40, str(out / "espeon_behind_full.png"))
        r = release()
        r.stage(eye=(-4.5, 5.2, 1.9), look=(0, 0.0, 1.05), width=480, height=360)
        r.shoot(7, str(out / "espeon_release_007.png"))
