"""Metagross locks into a rising, machine-like stance while the trainer holds G.

    python tools/blender/metagross_hold.py [folder for preview pictures]

The clips layer over ground_idle. Four legs lock in sequence, the body rises, and
the claws lift while the hold vibrates in short asynchronous pulses.
"""
import math
import sys
from pathlib import Path
sys.path.insert(0, str(Path(__file__).parent))
from pokemon import Pokemon

ROOT = Path(__file__).resolve().parents[2]
CLIP = ROOT / "src/main/resources/assets/companions/bedrock/animations/companions_metagross.animation.json"
IN, FULL, OUT, WAIT = 0.40, 2.0, 0.35, 5.6

# Every name is a bone in Cobblemon's 0376_metagross model. The four corner roots arrive in order.
# The root Z rotation raises each front claw at its pivot; the Y turn fans each leg away from the center.
LEGS = (
    ("leg_front_left", 1, -1, 0.00),
    ("leg_back_right", -1, 1, 0.12),
    ("leg_front_right", -1, -1, 0.24),
    ("leg_back_left", 1, 1, 0.36),
)
POSES = {
    "body2": ((0, 8.0, 0), 0.10, 0.00, "move"),
    "torso": ((-4, 0, 0), 1.15, 0.05, "turn"),
}
for n, (bone, side, depth, delay) in enumerate(LEGS):
    # Front roots lift their claws; rear roots widen and brace the stance with a shallow outward cant.
    lift = 30.0 if "front" in bone else 0.0
    fan = side * depth * 20.0
    # The model's mirrored left/right rest axes invert the lift sign: negative on model-left, positive on right.
    POSES[bone] = ((0, fan, -side * lift), 2.0 + n * 0.12, delay, "turn")


def model(seconds):
    p = Pokemon(ROOT / "local/cobblemon.jar", "0376_metagross", "ground_idle")
    p.seconds = seconds
    return p


def ramp(t, delay=0.0):
    u = min(1.0, max(0.0, (t - delay) / (FULL - delay)))
    return u * u * (3 - 2 * u)


def hold():
    p = model(WAIT)
    for n, (bone, (pose, shake, delay, channel)) in enumerate(POSES.items()):
        prep = (0, 0, 0) if bone == "body2" or bone.startswith("leg_front_") else tuple(-0.07 * v for v in pose)
        keys = {0.0: (0, 0, 0), 0.12: prep}
        t, i = IN, 0
        while t < WAIT - 0.1:
            strength = ramp(t, delay)
            if bone == "body2":
                # Lift the heavy shell gradually, breathing once it is braced.
                breath = 1.0 + (0.28 * math.sin(t * 3.0) if t > FULL else 0.0)
                value = (pose[0], pose[1] * strength * breath, pose[2])
            else:
                # Compact, rapid pulses with different phase on every corner; no synchronized robot wobble.
                pulse = shake * strength * (1 if (i + n) % 2 else -1)
                value = (pose[0] + pulse * 0.22,
                         pose[1] * strength + pulse * 0.45 * math.sin(i * 1.8 + n),
                         pose[2] * strength + pulse)
            keys[round(t, 4)] = value
            interval = 0.115 if t < FULL else 0.082
            t, i = t + interval, i + 1
        keys[FULL] = pose
        keys[WAIT] = pose
        p.flow(bone, keys, 0, channel)

    # Keep the rear claws planted while their body mounts rise with the shell.
    # Front claws follow their rotated bones and hang clear of the ground.
    for bone in ("leg_back_left2", "leg_back_right2"):
        keys = {0.0: (0, 0, 0), 0.12: (0, -8.0 * ramp(0.12), 0)}
        t = IN
        while t < WAIT - 0.1:
            breath = 1.0 + (0.28 * math.sin(t * 3.0) if t > FULL else 0.0)
            lift = 8.0 * ramp(t) * breath
            keys[round(t, 4)] = (0, -lift, 0)
            t += 0.10
        keys[FULL] = (0, -8.0, 0)
        keys[WAIT] = (0, -8.0, 0)
        p.flow(bone, keys, 0, "move")
    return p


def release():
    p = model(OUT)
    for bone, (pose, _, _, channel) in POSES.items():
        p.flow(bone, {0: pose, OUT: (0, 0, 0)}, 0, channel)
    for bone in ("leg_back_left2", "leg_back_right2"):
        p.flow(bone, {0: (0, -8.0, 0), OUT: (0, 0, 0)}, 0, "move")
    return p


if __name__ == "__main__":
    release().write(CLIP, "animation.companions_metagross.release")
    p = hold()
    p.write(CLIP, "animation.companions_metagross.hold")
    print("Wrote hold and release to", CLIP.relative_to(ROOT))
    if len(sys.argv) > 1:
        out = Path(sys.argv[1])
        out.mkdir(parents=True, exist_ok=True)
        p.stage(eye=(-10, -0.4, 2.8), look=(0, 0, 1.25), width=420, height=420)
        for label, frame in (("before", 0), ("half", 20), ("full", 40)):
            p.shoot(frame, str(out / f"metagross_{label}.png"))
        rel = release()
        rel.stage(eye=(-10, -0.4, 2.8), look=(0, 0, 1.25), width=420, height=420)
        rel.shoot(3, str(out / "metagross_release.png"))
        full = hold()
        full.stage(eye=(7.5, -8.0, 6.0), look=(0, 0, 1.2), width=420, height=420)
        full.shoot(40, str(out / "metagross_full_rear_high.png"))
