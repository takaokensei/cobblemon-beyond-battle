"""Run with bpy from the project root: python tools/blender/squirtle_watergun.py [preview-directory]."""
import json
import sys
from math import radians, sin
from pathlib import Path

from pokemon import Pokemon, thin
from mathutils import Euler, Vector

ROOT = Path(__file__).resolve().parents[2]
OUTPUT = ROOT / "src/main/resources/assets/companions/bedrock/animations/companions_squirtle.animation.json"
GROUP = "animation.companions_squirtle."
PREVIEW = Path(sys.argv[1]) if len(sys.argv) > 1 else None
IMPACT = 31  # FieldLab official start move=watergun impact=31 end=45


def ramp(frame, start, end):
    x = max(0, min(1, (frame - start) / (end - start)))
    return x*x*(3 - 2*x)


def beats(clip, frame, lag=0):
    """Pressure, forward thrust and recoil. Delay only the extremities."""
    f = frame - lag
    if clip == "hold":
        load = ramp(f, 0, 40 - lag)
        # The shell breathes under pressure while the hands tremble at a different rate.
        pulse = ramp(f, 40, 47) * (1 - ramp(frame, 106, 112))
        return load + pulse * (.043*sin(f*.46) + .016*sin(f*1.71)), 0, 0
    if clip == "release":
        return 1 - ramp(f, 0, 7 - lag), 0, 0
    inhale = ramp(f, 1, IMPACT-8) - ramp(f, IMPACT-7, IMPACT+1)
    drive = .35*ramp(f, IMPACT-8, IMPACT-5) + .65*ramp(f, IMPACT-3, IMPACT) - ramp(f, IMPACT+10, IMPACT+17)
    recoil = ramp(f, IMPACT, IMPACT+3) - ramp(f, IMPACT+3, IMPACT+10)
    settle = ramp(f, IMPACT+12, IMPACT+17) - ramp(f, IMPACT+17, IMPACT+22)
    return inhale - .17*(ramp(f, 0, 3) - ramp(f, 3, 7)), drive, recoil + .25*settle


def animate(p, clip, frame):
    t = frame / 20
    breath, drive, kick = beats(clip, frame)
    pitch = -14*breath + 12*drive - 18*kick
    p.key("torso", t, (pitch, 0, 0), (0, .36*breath - .55*drive, .55*breath - .75*drive + 1.25*kick))
    air, jet, recoil = beats(clip, frame, .65)
    p.key("head", t, (-.75*pitch - 5*air + 3*jet, 0, 0),
          (0, -.42*air - .52*jet, .35*air - 1.1*jet + .55*recoil))
    p.key("mouth", t, move=(0, -.12*air - .19*jet, -.18*air - .25*jet))
    p.key("lips", t, move=(0, -.23*air, -.04*air - .09*jet))
    for side, sign, delay in (("left", 1, 1.25), ("right", -1, 1.85)):
        a, d, k = beats(clip, frame, delay)
        p.key("arm_"+side, t, (6*a + 11*d, sign*(20*a - 29*d + 13*k),
                             sign*(-27*a - 32*d + 10*k) + 5*a - 4*d),
              (0, -.38*a - .24*d, 0))
        a, d, k = beats(clip, frame, delay + .9)
        # The rig pivots at the back corner of the elbow. Rotate about the joint centre.
        angles = (0, sign*(18*a - 12*d), sign*(-12*a + 8*k))
        centre = Vector((0, 1.5, -1.5))
        offset = centre - Euler(tuple(map(radians, angles))).to_matrix() @ centre
        p.key("elbow_"+side, t, angles, (offset.x, -offset.y, offset.z))
        a, d, k = beats(clip, frame, delay + 1.45)
        p.key("fingers_"+side, t, (0, sign*7*a, sign*(8*k - 6*d)))
    a, d, k = beats(clip, frame, 2.5)
    p.key("tail", t, (-pitch + 8*a + 9*d, 10*a - 12*k, 0))
    a, d, k = beats(clip, frame, 3.4)
    p.key("tail_bend", t, (10*a - 7*d + 14*k, 13*a - 16*d, 0))
    # Squirtle has one cheek band (lips) and a shared shell/belly mesh.
    return {"torso": (1+.09*breath, 1+.035*breath, 1+.13*breath),
            "lips": (1+.12*air, 1+.05*air, 1+.018*air),
            "head_rotation": (1+.078*air, 1, 1+.025*air)}


def bake(clip, last, shots):
    p = Pokemon(ROOT / "local/cobblemon.jar", "0007_squirtle", "ground_idle")
    scales = [animate(p, clip, f) for f in range(last+1)]
    if PREVIEW:
        PREVIEW.mkdir(exist_ok=True, parents=True)
        p.stage(eye=(-2.6, 1.8, 1.05), look=(0, 0, .62), width=360, height=310)
        p.scene.cycles.samples = 5
    meshes = [o for o in p.scene.objects if o.type == "MESH"]
    lowest = (100, "", 0)
    for f, scale in enumerate(scales):
        for bone, value in scale.items():
            p.bones[bone].scale = value
        p.pose(f)
        for obj in meshes:
            bottom = min((obj.matrix_world @ v.co).z for v in obj.data.vertices) * 16
            lowest = min(lowest, (bottom, obj.parent.name, f))
        if PREVIEW and f in shots:
            cam = p.scene.camera
            for view, eye in (("side", (-2.95, .64, .94)), ("front", (-.8, 2.95, .91))):
                cam.location = eye
                cam.rotation_euler = (Vector((0, 0, .62)) - cam.location).to_track_quat("-Z", "Y").to_euler()
                p.shoot(f, str(PREVIEW / f"{clip}-{f}-{view}.png"))
    print(clip, "minimum", lowest)
    assert lowest[0] >= 0, lowest
    p.write(OUTPUT, GROUP+clip, last / 20)
    data = json.loads(OUTPUT.read_text())
    bones = data["animations"][GROUP+clip]["bones"]
    for bone in scales[0]:
        samples = {str(f/20): [round(x, 4) for x in scale[bone]] for f, scale in enumerate(scales)}
        bones.setdefault(bone, {})["scale"] = thin(samples, .001)
    OUTPUT.write_text(json.dumps(data, indent=1) + "\n")


if __name__ == "__main__":
    bake("hold", 112, [0, 20, 40, 83])
    bake("release", 7, [0, 4])
    bake("watergun", IMPACT+26, [IMPACT-5, IMPACT, IMPACT+3, IMPACT+9, IMPACT+18])

    clips = json.loads(OUTPUT.read_text())["animations"]
    held = clips[GROUP+"hold"]["bones"]
    release = clips[GROUP+"release"]["bones"]
    for name, channels in held.items():
        for channel, keys in channels.items():
            first = release[name][channel]["0.0"]
            assert keys["5.6"] == first, (name, channel, "discontinuous release")
            neutral = [1, 1, 1] if channel == "scale" else [0, 0, 0]
            assert release[name][channel]["0.35"] == neutral, (name, channel, "residual offset")
