"""Lopunny bounces twice, swings its ears, and drives one paw into Pound.

Run with Blender's Python, or inside Blender:
    python tools/blender/strike_lopunny_pound.py [path for review pictures]
"""
import subprocess
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).parent))
from charge_rig import corners, fold, lowest
from pokemon import FPS, Pokemon
from mathutils import Vector

JAR = Path(__file__).resolve().parents[2] / "local/cobblemon.jar"
IMPACT = 1.25
SECONDS = 2.15

# The two clear peaks at 0.30 s and 0.78 s are separate bounces before the Pound hit.
# Movement values are model pixels; turns are degrees in the model space.
BODY = {
    0.00: (0, 0, 0),
    0.06: (0, -0.5, -1.6),
    0.18: (0, -0.7, 4.5),
    0.30: (0, -1.2, 6.4),
    0.43: (0, 0.4, -0.5),
    0.52: (0, 0.1, -1.8),
    0.67: (0, -0.4, 4.9),
    0.80: (0, 0.3, 5.8),
    0.94: (0, 0.0, -0.4),
    1.04: (0, -2.8, -1.8),
    1.25: (0, 5.4, 1.4),
    1.42: (0, 1.2, -0.8),
    1.72: (0, 0.0, 0.0),
    SECONDS: (0, 0, 0),
}

POSES = {
    "torso": {
        0.00: (0, 0, 0), 0.06: (-6, 0, 0), 0.30: (14, 0, 0), 0.43: (-5, 0, 0),
        0.52: (-8, 0, 0), 0.80: (16, 0, 0), 0.94: (-4, 0, 0), 1.04: (-14, 0, -8),
        1.25: (26, 0, 12), 1.42: (-8, 0, -4), 1.72: (0, 0, 0), SECONDS: (0, 0, 0),
    },
    "neck": {
        0.00: (0, 0, 0), 0.30: (-8, 0, 0), 0.43: (4, 0, 0), 0.80: (-10, 0, 0),
        0.94: (4, 0, 0), 1.04: (12, 0, 6), 1.25: (-14, 0, -8), 1.42: (5, 0, 2),
        1.72: (0, 0, 0), SECONDS: (0, 0, 0),
    },
    "head": {
        0.00: (0, 0, 0), 0.30: (-4, 0, 0), 0.43: (2, 0, 0), 0.80: (-5, 0, 0),
        0.94: (2, 0, 0), 1.04: (5, 0, 3), 1.25: (-5, 0, -2), 1.42: (2, 0, 0),
        1.72: (0, 0, 0), SECONDS: (0, 0, 0),
    },
    "tail": {
        0.00: (0, 0, 0), 0.30: (12, 0, 8), 0.43: (-6, 0, -4), 0.80: (14, 0, -10),
        0.94: (-5, 0, 5), 1.04: (-12, 0, -8), 1.25: (18, 0, 10), 1.42: (-6, 0, -4),
        1.72: (0, 0, 0), SECONDS: (0, 0, 0),
    },
}

for side, sign in (("left", -1), ("right", 1)):
    POSES[f"leg_{side}"] = {
        0.00: (0, 0, 0), 0.06: (-10, 0, 0), 0.18: (22, 0, 0), 0.30: (28, 0, 0),
        0.43: (-8, 0, 0), 0.52: (-12, 0, 0), 0.67: (26, 0, 0), 0.80: (30, 0, 0),
        0.94: (-8, 0, 0), 1.04: (-16, 0, sign * 8), 1.25: (22, 0, -sign * 10),
        1.42: (-8, 0, sign * 4), 1.72: (0, 0, 0), SECONDS: (0, 0, 0),
    }
    POSES[f"leg_{side}2"] = {
        0.00: (0, 0, 0), 0.18: (-20, 0, 0), 0.30: (-24, 0, 0), 0.43: (8, 0, 0),
        0.67: (-22, 0, 0), 0.80: (-26, 0, 0), 0.94: (8, 0, 0), 1.04: (18, 0, 0),
        1.25: (-16, 0, 0), 1.42: (6, 0, 0), 1.72: (0, 0, 0), SECONDS: (0, 0, 0),
    }
    POSES[f"arm_{side}"] = {
        0.00: (0, 0, 0), 0.18: (-12, 0, sign * 10), 0.30: (-20, 0, sign * 14),
        0.43: (8, 0, -sign * 4), 0.67: (-16, 0, sign * 12), 0.80: (-24, 0, sign * 16),
        0.94: (8, 0, -sign * 4), 1.04: (12, 0, -sign * 32),
        1.25: ((-34, 0, 42) if side == "right" else (18, 0, -20)),
        1.42: (10, 0, -sign * 10), 1.72: (0, 0, 0), SECONDS: (0, 0, 0),
    }
    POSES[f"arm_{side}2"] = {
        0.00: (0, 0, 0), 0.30: (-12, 0, sign * 6), 0.43: (8, 0, -sign * 4),
        0.80: (-14, 0, sign * 8), 0.94: (8, 0, -sign * 4), 1.04: (4, 0, -sign * 18),
        1.25: ((-25, 0, 25) if side == "right" else (8, 0, -12)),
        1.42: (8, 0, -sign * 6), 1.72: (0, 0, 0), SECONDS: (0, 0, 0),
    }
    POSES[f"ear_{side}"] = {
        0.00: (0, 0, 0), 0.06: (-8, 0, sign * 5), 0.18: (22, 0, -sign * 8),
        0.30: (32, 0, -sign * 14), 0.43: (-18, 0, sign * 8),
        0.52: (-10, 0, sign * 4), 0.67: (26, 0, -sign * 10),
        0.80: (38, 0, -sign * 18), 0.94: (-20, 0, sign * 10),
        1.04: (-34, 0, sign * 20), 1.25: (48, 0, -sign * 28),
        1.42: (-20, 0, sign * 14), 1.72: (0, 0, 0), SECONDS: (0, 0, 0),
    }
    POSES[f"ear_{side}2"] = {
        0.00: (0, 0, 0), 0.30: (18, 0, -sign * 8), 0.43: (-14, 0, sign * 6),
        0.80: (22, 0, -sign * 10), 0.94: (-16, 0, sign * 8),
        1.04: (-24, 0, sign * 12), 1.25: (30, 0, -sign * 18),
        1.42: (-12, 0, sign * 8), 1.72: (0, 0, 0), SECONDS: (0, 0, 0),
    }

VIEWS = {
    # Lopunny's long ears need more room than the default charge preview framing.
    "side": ((5.6, 4.1, 2.3), (0, 0.1, 1.45)),
    "behind": ((-4.0, -6.1, 3.1), (0, 0.1, 1.45)),
    "front": ((0.15, 6.9, 2.9), (0, 0.1, 1.45)),
}


def make():
    p = fold(Pokemon(JAR, "0428_lopunny", "ground_idle"))
    p.seconds = SECONDS
    p.flow("body", BODY, what="move")
    for bone, poses in POSES.items():
        p.flow(bone, poses)
    return p


def render(out):
    p = make()
    out = Path(out)
    out.mkdir(parents=True, exist_ok=True)
    p.stage(width=300, height=300)
    p.scene.cycles.samples = 8
    names = []
    frames = [0.0, 0.30, 0.43, 0.80, IMPACT, 1.48, SECONDS]
    for view, (eye, look) in VIEWS.items():
        p.scene.camera.location = eye
        p.scene.camera.rotation_euler = (Vector(look) - Vector(eye)).to_track_quat("-Z", "Y").to_euler()
        for i, seconds in enumerate(frames):
            path = out / f"lopunny_pound_{view}_{i}.png"
            p.shoot(seconds * FPS, str(path))
            names.append(str(path))
    subprocess.run(["montage", *names, "-geometry", "300x300+4+4", "-tile", "7x", "-quality", "85",
                    str(out / "strike_lopunny_pound.jpg")], check=True)


if __name__ == "__main__":
    p = make()
    print("strike floor", [f"{z:.3f} {bone}" for z, bone in
                           (lowest(p, t * FPS) for t in (0, 0.30, 0.43, 0.80, IMPACT, 1.48, SECONDS))])
    idle = corners(p, 0)
    size = max(max(v[i] for v in idle) - min(v[i] for v in idle) for i in range(3))
    for label, seconds in (("first bounce", 0.30), ("second bounce", 0.80), ("hit", IMPACT)):
        pose = corners(p, seconds * FPS)
        moved = sum((a - b).length for a, b in zip(idle, pose)) / len(idle) / size
        print(f"strike {label} moves the body {100 * moved:.0f}% of its size",
              "TOO WEAK" if moved < 0.12 else "")
    if len(sys.argv) > 1:
        render(sys.argv[1])
    clip = Path(__file__).resolve().parents[2] / \
        "src/main/resources/assets/companions/bedrock/animations/companions_lopunny.animation.json"
    make().write(clip, "animation.companions_lopunny.pound")
