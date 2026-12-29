"""Blender 5.3.1, background mode. Reuse two beats of the shared shake for a ten-tick wake."""
import json
from math import degrees, radians
from pathlib import Path

import bpy

ROOT = Path(__file__).resolve().parents[2]
ANIMATIONS = ROOT / "src/main/resources/assets/companions/bedrock/animations"


def bake():
    source = json.loads((ANIMATIONS / "companions_joy.animation.json").read_text())
    shake = source["animations"]["animation.companions_joy.shake"]["bones"]
    scene = bpy.context.scene
    scene.render.fps = 40
    scene.frame_start, scene.frame_end = 1, 21
    bones = {}
    # Use the established additive rotations. Ease out early, with the tail settling last.
    for name, data in shake.items():
        pivot = bpy.data.objects.new(name, None)
        scene.collection.objects.link(pivot)
        for time, key in data["rotation"].items():
            t = float(time)
            if t > 0.5:
                break
            end = 0.5 if name == "tail" else 0.47
            gain = max(0, min(1, (end - t) / 0.13))
            pivot.rotation_euler = [radians(angle * gain) for angle in key["post"]]
            pivot.keyframe_insert(data_path="rotation_euler", frame=1 + t * scene.render.fps)
        samples = {}
        for frame in range(21):
            scene.frame_set(frame + 1)
            angles = [round(degrees(angle), 2) for angle in pivot.rotation_euler]
            samples[f"{frame / scene.render.fps:g}"] = {"post": angles, "lerp_mode": "catmullrom"}
        bones[name] = {"rotation": samples}

    clip = {"animation_length": 0.5, "bones": bones}
    result = {"format_version": "1.8.0", "animations": {"animation.companions_wake.shake": clip}}
    (ANIMATIONS / "companions_wake.animation.json").write_text(json.dumps(result, separators=(",", ":")) + "\n")


if __name__ == "__main__":
    bake()
