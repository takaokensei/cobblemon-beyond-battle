"""Feraligatr braces and opens its jaw while the trainer holds G.

    ~/bpy/bin/python tools/blender/feraligatr_hold.py [folder for preview pictures]

The hold reaches full strength at exactly 2 seconds and stays active until 5.6 seconds.
The 0.35 second release starts from the hold's exact final pose.
"""
import math
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).parent))
from pokemon import Pokemon

ROOT = Path(__file__).resolve().parents[2]
CLIP = ROOT / "src/main/resources/assets/companions/bedrock/animations/companions_feraligatr.animation.json"
IN, FULL, OUT = 0.38, 2.0, 0.35
WAIT = 5.6
ROOT_CLEARANCE = (0.0, 0.25, 0.0)

# bone: (charge rotation, tremble, arrival delay). Left and right values mirror the
# pinned model's pivots; tail joints arrive in sequence so the lift travels backward.
POSES = {
    "torso": ((-8.0, 0.0, 0.0), 0.55, 0.0),
    "torso2": ((-7.0, 0.0, 0.0), 0.65, 0.04),
    "torso3": ((-6.0, 0.0, 0.0), 0.8, 0.08),
    "neck": ((-5.0, 0.0, 0.0), 0.9, 0.12),
    "head": ((-4.0, 0.0, 0.0), 0.7, 0.15),
    "jaw": ((23.0, 0.0, 0.0), 1.1, 0.21),
    "tail": ((24.0, 0.0, 0.0), 0.75, 0.12),
    "tail2": ((17.0, 0.0, 0.0), 1.0, 0.18),
    "tail3": ((11.0, 0.0, 0.0), 1.25, 0.25),
    "tail4": ((7.0, 0.0, 0.0), 1.5, 0.32),
}

for side, sign in (("right", 1), ("left", -1)):
    POSES[f"shoulder_bone_{side}"] = ((0.0, 0.0, 5.0 * sign), 0.45, 0.12)
    POSES[f"arm_{side}"] = ((-8.0, 9.0 * sign, 17.0 * sign), 0.8, 0.18)
    POSES[f"arm_{side}2"] = ((-7.0, -15.0 * sign, 9.0 * sign), 1.0, 0.30)
    POSES[f"hand_{side}"] = ((-5.0, -8.0 * sign, 4.0 * sign), 1.3, 0.42)
    for finger, spread in (("thumb", 1.0), ("index", 1.0), ("middle", 0.55), ("ring", -0.35), ("pinky", -0.9)):
        POSES[f"finger_{side}_{finger}"] = ((-2.0, 0.0, sign * spread * 12.0), 1.8, 0.48)
        POSES[f"finger_{side}_{finger}2"] = ((0.0, 0.0, sign * spread * 8.0), 2.0, 0.55)

# Plant each foot first; knees and shins flex after the trunk has begun leaning back.
for side, sign in (("right", 1), ("left", -1)):
    POSES[f"thigh_{side}"] = ((-5.0, 0.0, 7.0 * sign), 0.45, 0.20)
    POSES[f"leg_{side}"] = ((9.0, 0.0, 4.0 * sign), 0.65, 0.38)
    POSES[f"foot_{side}"] = ((-3.0, 0.0, 1.5 * sign), 0.45, 0.52)
    POSES[f"foot_{side}2"] = ((0.0, 0.0, 1.0 * sign), 0.4, 0.60)
    POSES[f"toes_{side}"] = ((-2.0, 0.0, 2.0 * sign), 0.6, 0.66)


def model(seconds):
    p = Pokemon(ROOT / "local/cobblemon.jar", "0160_feraligatr", "ground_idle")
    p.seconds = seconds
    return p


def charge(t, delay):
    start = IN * 0.25 + delay * 0.20
    u = max(0.0, min(1.0, (t - start) / (FULL - start)))
    return u * u * (3.0 - 2.0 * u)


def hold():
    p = model(WAIT)
    p.flow("feraligatr", {0.0: ROOT_CLEARANCE, WAIT: ROOT_CLEARANCE}, 0.0, "move")
    for index, (bone, (pose, shake, delay)) in enumerate(POSES.items()):
        keys = {0.0: (0.0, 0.0, 0.0), 0.12: tuple(-0.10 * v for v in pose)}
        t = 0.2
        while t < FULL:
            grow = charge(t, delay)
            breath = 1.0 + 0.07 * grow * math.sin(t * 3.2 + index * 0.43)
            keys[t] = tuple(v * grow * breath for v in pose)
            t = round(t + 0.08, 6)
        # Every part is at its full pose at 2.0 s; the body breathes and the joints
        # tremble out of step for the rest of the hold.
        keys[FULL] = pose
        t, i = FULL + 0.1, 0
        while t < WAIT - 0.08:
            pulse = math.sin(t * (2.4 if bone.startswith("torso") else 3.4) + index * 0.91 + i * 0.25)
            amplitude = shake * (0.42 + 0.18 * math.sin(t * 1.7 + index))
            keys[t] = (pose[0] + pulse * amplitude,
                       pose[1] + pulse * amplitude * 0.45,
                       pose[2] - pulse * amplitude * 0.60)
            t, i = round(t + 0.09, 6), i + 1
        keys[WAIT] = pose
        p.flow(bone, keys, 0.0, "turn")
    return p


def release():
    p = model(OUT)
    p.flow("feraligatr", {0.0: ROOT_CLEARANCE, OUT: (0.0, 0.0, 0.0)}, 0.0, "move")
    for bone, (pose, _, _) in POSES.items():
        p.flow(bone, {0.0: pose, OUT: (0.0, 0.0, 0.0)}, 0.0, "turn")
    return p


if __name__ == "__main__":
    release().write(CLIP, "animation.companions_feraligatr.release")
    p = hold()
    p.write(CLIP, "animation.companions_feraligatr.hold")
    print("Wrote hold & release to", CLIP.relative_to(ROOT))
    if len(sys.argv) > 1:
        out = Path(sys.argv[1])
        out.mkdir(parents=True, exist_ok=True)
        p.stage(eye=(-5.4, 2.8, 2.2), look=(0, 0.0, 1.35), width=400, height=400)
        p.scene.cycles.samples = 32
        for label, frame in (("before", 0), ("half", 20), ("full", 40), ("sustain", 100)):
            p.shoot(frame, str(out / f"feraligatr_{label}.png"))
        r = release()
        r.stage(eye=(-5.4, 2.8, 2.2), look=(0, 0.0, 1.35), width=400, height=400)
        r.scene.cycles.samples = 32
        r.shoot(7, str(out / "feraligatr_release.png"))
        rear = hold()
        rear.stage(eye=(3.5, -5.5, 4.2), look=(0, -0.1, 1.4), width=400, height=400)
        rear.scene.cycles.samples = 32
        rear.shoot(40, str(out / "feraligatr_rear_full.png"))
