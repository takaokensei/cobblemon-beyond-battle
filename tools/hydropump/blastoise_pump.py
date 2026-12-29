"""Bake an additive Hydro Pump clip and preview it against the installed idle pose."""
from pathlib import Path
import re
import sys

ROOT = Path(__file__).resolve().parents[2]
sys.path.insert(0, str(ROOT / "tools/blender"))
from pokemon import FPS, Pokemon

CLIP = ROOT / "src/main/resources/assets/companions/bedrock/animations/companions_blastoise.animation.json"


def build(folder, trace, jar=ROOT / "local/cobblemon.jar"):
    match = re.search(r"official start move=hydropump impact=(\d+) end=(\d+)", trace.read_text())
    if not match:
        raise ValueError("Capture a field Hydro Pump first")
    impact, end = map(int, match.groups())
    p = Pokemon(jar, "0009_blastoise")
    p.seconds = end / FPS

    def pose(bone, keys, channel="turn", lag=0):
        poses = {0: (0, 0, 0), p.seconds: (0, 0, 0)}
        poses.update({tick / FPS: xyz for tick, xyz in keys})
        p.flow(bone, poses, late=lag / FPS, what=channel)

    def pitch(bone, values, lag=0):
        pose(bone, [(tick, (value, 0, 0)) for tick, value in values], lag=lag)

    # Each foot lifts and stamps once, then stays under the load. Recoil is above the hips.
    for side, sign, lag in [("left", 1, 0), ("right", -1, 4)]:
        pose("leg_" + side, [(4, (0, 0, 0)), (7, (sign * 0.65, 1.45, 0)),
                             (9, (sign * 1.6, 0, sign * 1.1)), (44, (sign * 1.6, 0, sign * 1.1)),
                             (48, (sign * 0.8, 0.7, 0))], "move", lag)
        pitch("leg_" + side, [(7, -9), (10, 2), (15, 0)], lag)
        pitch("knee_" + side, [(7, 12), (10, -2), (15, 0)], lag)
        pose("arm_" + side, [
            (8, (-12, 0, sign * 8)), (21, (22, sign * 5, sign * -16)),
            (26, (30, 0, sign * -23)), (31, (-14, 0, sign * 20)),
            (36, (5, 0, sign * 8)), (42, (0, 0, sign * 12)), (49, (14, 0, sign * -6))
        ], lag=1 + lag / 4)
        # Extend the barrels, drive them back into their sockets and let them settle separately.
        pose("cannon_" + side, [(9, (0, 0, 1)), (20, (0, 0, -4)), (25, (0, 0, -6)),
                                (29, (0, 0, -2)), (33, (0, 0, -5)), (37, (0, 0, -4)),
                                (41, (0, 0, -5)), (47, (0, 0, -4))], "move", lag / 6)
        pose("cannon_" + side, [(9, (0, 0, 0)), (20, (-1, sign * 28, 0)),
                                (25, (-2, sign * 30, 0)), (impact, (6, sign * 13, 0)),
                                (36, (3, sign * 21, 0)), (44, (4, sign * 20, 0)),
                                (49, (-6, sign * 16, 0))], lag=lag / 8)
        pitch("shell_cannon_" + side, [(9, -7), (20, 5), (25, 3), (impact, 24),
                                       (35, 14), (39, 17), (44, 14), (49, 6)], lag / 8)
    pitch("torso", [(6, -8), (14, 6), (23, 13), (25, 16), (impact, -9),
                     (35, 3), (38, -1), (42, 2), (47, 8), (52, -3)])
    pose("torso", [(10, (0, -0.6, 0)), (24, (0, -1.8, -1.5)), (impact, (0, -1, 3.5)),
                   (35, (0, -1.4, 1)), (39, (0, -1.3, 2)), (43, (0, -1.1, 1)),
                   (49, (0, -0.3, -0.5))], "move")
    pitch("head", [(8, 6), (21, -10), (26, -12), (31, 13), (36, 0), (44, 3), (48, -5)], 0.6)
    pitch("tail_base", [(10, 9), (25, -14), (31, 19), (37, 5), (45, -7)], 1.8)
    pitch("tail_end", [(14, 12), (25, -16), (31, 15), (40, -8)], 3)
    p.write(CLIP, "animation.companions_blastoise.hydropump")

    folder.mkdir(parents=True, exist_ok=True)
    for name in ("glasses", "eyelid_left", "eyelid_right"):
        for child in p.bones[name].children_recursive:
            child.hide_render = True
    p.stage(width=320, height=280)
    camera = p.scene.camera
    camera.data.type = "ORTHO"
    camera.data.ortho_scale = 4.9
    from mathutils import Vector
    for label, eye in [("side", (8, 0.6, 2)), ("front", (1, 8, 2.6))]:
        camera.location = eye
        camera.rotation_euler = (Vector((0, 0, 1.6)) - camera.location).to_track_quat("-Z", "Y").to_euler()
        for frame in sorted(set(range(0, end + 1, 3)) | {impact, end}):
            p.shoot(frame, str(folder / f"{label}_{frame:02}.png"))


if __name__ == "__main__":
    build(Path(sys.argv[1]), Path(sys.argv[2]))
