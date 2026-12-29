"""Dragon Breath. Run in a fresh background bpy process with a field trace and a preview folder."""
from pathlib import Path
import re
import sys
import bpy
from mathutils import Vector
from pokemon import Pokemon, FPS

ROOT = Path(__file__).resolve().parents[2]
CLIP = ROOT / "src/main/resources/assets/companions/bedrock/animations/companions_dragonair.animation.json"


def build(folder, trace, jar=ROOT / "local/cobblemon.jar"):
    match = re.search(r"official start move=dragonbreath impact=(\d+) end=(\d+)", trace.read_text())
    if not match or tuple(map(int, match.groups())) != (30, 44):
        raise ValueError("Check the installed Dragon Breath timeline before exporting")
    impact, end = map(int, match.groups())
    p = Pokemon(jar, "0148_dragonair")
    p.seconds = end / FPS

    def flow(name, poses, channel="turn", delay=0):
        values = {0: (0, 0, 0), p.seconds: (0, 0, 0)}
        values.update({tick / FPS: xyz for tick, xyz in poses})
        p.flow(name, values, late=delay / FPS, what=channel)

    # Compress into an S, gather over the rear coil, extend through the five-tick flight.
    # Counter-pitch at the skull keeps the snout aimed while the throat straightens.
    for bone, coil, strike, lean, delay in [
        ("neck", -27, 28, 9, 0),
        ("neck2", 13, 16, -14, 0.35),
        ("neck3", 21, -8, -5, 0.65),
        ("neck4", -15, -10, 7, 0.9),
        ("head", -7, -25, 3, 0.1),
    ]:
        flow(bone, [
            (5, (-coil * 0.18, 0, -lean * 0.25)),
            (15, (coil * 0.72, 0, lean)),
            (23, (coil, 0, lean * 0.55)),
            (25, (coil * 0.63, 0, lean * 0.25)),
            (impact - delay, (strike, 0, -lean * 0.22)),
            (32, (strike * 0.65, 0, 0)),
            (35, (strike * 0.8, 0, lean * 0.16)),
            (37, (strike * 0.68, 0, 0)),
            (41, (coil * 0.12, 0, -lean * 0.15)),
        ], delay=delay)
    flow("body", [(10, (0, -0.45, 0.4)), (23, (0, 0.2, 1)),
                  (30, (0, -0.32, -1.7)), (34, (0, 0, -0.9)), (40, (0, 0, 0.25))], "move")
    flow("muzzle", [(19, (0, 0, 0)), (25, (-9, 0, 0)), (30, (-13, 0, 0)),
                    (36, (-9, 0, 0)), (39, (1, 0, 0))])
    p.snap("muzzle", {0: (0, 0, 0), 23 / FPS: (0, 0, 0.32), 38 / FPS: (0, 0, 0)})
    for side, sign in [("left", 1), ("right", -1)]:
        flow("wing_" + side, [(20, (12, sign * -18, sign * 12)), (28, (-16, sign * 25, sign * -18)),
                              (33, (9, sign * -9, 0)), (38, (-6, sign * 6, sign * -4))], delay=1.2)

    # Alternating bends propagate from the base to the tip, with the largest kick at the free end.
    for index in range(1, 12):
        amp = 2 + 0.65 * index
        flow(f"segment{index}", [
            (12, (0, 0, amp * 0.32)), (21, (0, 0, -amp * 0.4)),
            (26, (amp * 0.5, 0, amp)), (30, (-amp, 0, -amp * 1.45)),
            (34, (amp * 0.55, 0, amp * 0.6)), (36, (0, 0, -amp * 0.18)),
        ], delay=index * 0.58)
    p.write(CLIP, "animation.companions_dragonair.dragonbreath")

    # Hide alternate faces and folded-away wing meshes in the preview only.
    for name, bone in p.bones.items():
        if "ditto" in name or name.startswith(("wing_open", "eyelid_")):
            for child in bone.children_recursive:
                child.hide_render = True
    p.stage(width=336, height=270)
    camera = p.scene.camera
    camera.data.type = "ORTHO"
    camera.data.ortho_scale = 4.4
    folder.mkdir(parents=True, exist_ok=True)
    for label, eye in [("side", (8, 1, 3)), ("front", (1, 8, 3))]:
        camera.location = eye
        camera.rotation_euler = (Vector((0, -0.45, 1.25)) - camera.location).to_track_quat("-Z", "Y").to_euler()
        for frame in [0, 15, 23, 26, impact, 33, 36, 40, end]:
            p.shoot(frame, str(folder / f"{label}_{frame:02}.png"))


if __name__ == "__main__":
    build(Path(sys.argv[1]), Path(sys.argv[2]))
