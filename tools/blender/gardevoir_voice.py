"""Bake Gardevoir's song, held breath and handoff from a fresh Blender process."""
from pathlib import Path
import math
import re
import sys
from pokemon import FPS, Pokemon
from mathutils import Vector

ROOT = Path(__file__).resolve().parents[2]
CLIP = ROOT / "src/main/resources/assets/companions/bedrock/animations/companions_gardevoir.animation.json"
ZERO = (0, 0, 0)


def scale(v, amount):
    return tuple(x * amount for x in v)


def build(folder, trace, jar=ROOT / "local/cobblemon.jar"):
    match = re.search(r"official start move=disarmingvoice impact=(\d+) end=(\d+)", trace.read_text())
    if not match:
        raise ValueError("Capture a field Disarming Voice first")
    impact, end = map(int, match.groups())
    folder.mkdir(parents=True, exist_ok=True)

    # Deltas over the model's relaxed, already bent elbows.
    gathered = {"chest": (6, -5, 0), "head": (3, 4, -5), "waist": (1, -4, 3)}
    open_arms = {"chest": (-8, 8, 2), "head": (-12, -6, 4), "waist": (-2, 6, -4)}
    for side, s in [("left", 1), ("right", -1)]:
        gathered["arm_" + side] = (-56, s * 8, -s * 12)
        gathered["arm_" + side + "2"] = (-5, s * 70, 0)
        gathered["hand_" + side] = (0, s * 12, s * 20)
        open_arms["arm_" + side] = (-82, s * 2, -s * (72 + s * 9))
        open_arms["arm_" + side + "2"] = (0, -s * 43, -s * 5)
        open_arms["hand_" + side] = (-12, s * 5, -s * 21)

    def render(p, label, frames):
        p.stage(width=310, height=278)
        camera = p.scene.camera
        camera.data.type = "ORTHO"
        camera.data.ortho_scale = 2.95
        for view, eye in [("front", (0, 8, 1.6)), ("side", (7, 3, 1.7))]:
            camera.location = eye
            camera.rotation_euler = (Vector((0, 0, 1.08)) - camera.location).to_track_quat("-Z", "Y").to_euler()
            for t in frames:
                p.shoot(t, str(folder / f"{view}_{label}_{t:02}.png"))

    # The release fades out exactly as the regular clip gathers in. No second arm gesture.
    for name, ticks in [("hold", 112), ("release", 10), ("disarmingvoice", end)]:
        p = Pokemon(jar, "0282_gardevoir")
        p.seconds = ticks / FPS

        def flow(bone, keys, lag=0, channel="turn"):
            p.flow(bone, {t / FPS: v for t, v in keys.items()}, late=lag / FPS, what=channel)

        for bone, rest in gathered.items():
            lift = open_arms[bone]
            lag = 1.4 if "hand" in bone else 0.8 if bone.endswith("2") else 0
            if name == "hold":
                keys = {0: ZERO, 9: rest}
                for t in range(15, ticks + 1, 7):
                    keys[t] = scale(rest, 1 + 0.032 * math.sin(t * 0.25))
                keys[ticks] = rest
            elif name == "release":
                keys = {0: rest, ticks: ZERO}
            else:
                keys = {0: ZERO, 10: rest, 17: scale(rest, 1.03), 22: rest,
                        31: scale(lift, 0.9), 37: scale(lift, 0.83), impact: lift,
                        48: scale(lift, 0.96), 54: scale(lift, 0.43), end: ZERO}
                if bone in ("chest", "head"):
                    keys[20] = (-6, -3, 3) if bone == "chest" else (-5, 3, -6)
                    keys[54] = (9, 0, 3)
            flow(bone, keys, lag)

        if name == "disarmingvoice":
            flow("torso", {0: ZERO, 9: (0, -0.45, 0), 22: (0, 0.6, 0), 32: (0, 1.8, 0),
                           impact: (0, 1.3, 0), 54: (0, -0.25, 0), end: ZERO}, channel="move")
            p.snap("mouth_open", {0: ZERO, 24 / FPS: (0, -0.1, -0.1), 49 / FPS: ZERO})
            for side in ("left", "right"):
                p.snap("eyelid_" + side, {0: ZERO, 11 / FPS: (0, 0, -0.1), 25 / FPS: ZERO})
        for side, s in [("left", 1), ("right", -1)]:
            for part, direction in [("front_", (-4, 0, -3 * s)), ("", (0, 0, -5 * s)),
                                    ("back_", (6, 0, -3 * s))]:
                for rank in range(3):
                    bone = "skirt_" + part + side + (str(rank + 1) if rank else "")
                    flare = scale(direction, 1 / (rank + 1))
                    if name == "disarmingvoice":
                        keys = {0: ZERO, 12: scale(flare, -0.23), 23: scale(flare, 0.2), 29: flare,
                                36: scale(flare, 0.55), 44: scale(flare, 0.92),
                                51: scale(flare, -0.19), ticks: ZERO}
                    elif name == "hold":
                        keys = {0: ZERO, 11: scale(flare, 0.24), 46: scale(flare, 0.56),
                                75: scale(flare, 0.44), ticks: scale(flare, 0.55)}
                    else:
                        keys = {0: scale(flare, 0.55), ticks: ZERO}
                    flow(bone, keys, 1 + 1.5 * rank + 0.5 * s)
        p.write(CLIP, "animation.companions_gardevoir." + name)
        if name == "disarmingvoice":
            render(p, "sing", sorted(set(range(0, end, 3)) | {impact, end}))
        else:
            render(p, name, [0, 6, ticks])


if __name__ == "__main__":
    build(Path(sys.argv[1]), Path(sys.argv[2]))
