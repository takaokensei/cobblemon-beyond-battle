"""Run blender -b -P tools/blender/flying_hold.py -- /tmp/birds to preview the airborne charges."""
import json
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).parent))
from charge_rig import hold, release
from pokemon import FPS, Pokemon

ROOT = Path(__file__).resolve().parents[2]
OUT = ROOT / "src/main/resources/assets/companions/bedrock/animations"


def wings(lift, sweep, tip, segment):
    # Sweep from the shoulder and bend the outer feathers after it. Leave flapping to the poser.
    turns = {}
    for side, sign in (("left", 1), ("right", -1)):
        arm = "wing_open_" + side
        turns[arm] = ((0, sign * lift, sign * sweep), 0.08, (0, sign * 2, 0))
        turns[arm + str(segment)] = ((0, sign * tip, 0), 0.32, (0, sign * 3, 0))
    return turns


# Pitch the chest back against the wind and keep the beak trained forward.
BIRDS = {
    "0144_articuno": {
        "body": ((19, 0, 0), 0, (2, 0, 0)),
        "neck": ((9, 0, 0), 0.12, (1, 0, 0)),
        "head": ((-23, 0, 0), 0.23, (2, 0, 0)),
        **wings(20, 1, -17, 3),
        **{f"tail{i}": ((-8, 0, 0), i / 20, (2, 0, 3)) for i in (2, 5, 8, 11, 14)},
    },
    "0145_zapdos": {
        "body": ((-16, 0, 0), 0, (2, 0, 0)),
        "neck": ((23, 0, 0), 0.10, (2, 0, 0)),
        "head": ((-12, 0, 0), 0.16, (3, 0, 0)),
        **wings(26, 6, 8, 2),
        "tail": ((-26, 0, 0), 0.18, (4, 0, 0)),
    },
    "0146_moltres": {
        "body": ((19, 0, 0), 0, (2, 0, 0)),
        "neck": ((-17, 0, 0), 0.12, (2, 0, 0)),
        "neck2": ((-19, 0, 0), 0.2, (1, 0, 0)),
        "head": ((16, 0, 0), 0.26, (3, 0, 0)),
        "head_fire2": ((-18, 0, 0), 0.34, (5, 0, 0)),
        **wings(23, 6, 17, 4),
        "tail": ((-23, 0, 0), 0.16, (3, 0, 0)),
        "tail4": ((-17, 0, 0), 0.34, (5, 0, 0)),
    },
}


def export(rig, turns, preview):
    for action in (release, hold):
        p = Pokemon(ROOT / "local/cobblemon.jar", rig, "air_fly")
        group = "companions_" + p.name
        assert turns.keys() <= p.bones.keys()
        action(p, turns).write(OUT / f"{group}.animation.json", f"animation.{group}.{action.__name__}_flying")
    if not preview:
        return

    # Preview the same exported deltas against both native poses. The game supplies the hover beat.
    clips = json.loads((OUT / f"{group}.animation.json").read_text())["animations"]
    for action in ("hold", "release"):
        clip = clips[f"animation.{group}.{action}_flying"]
        for pose in ("air_idle", "air_fly"):
            p = Pokemon(ROOT / "local/cobblemon.jar", rig, pose)
            for bone, channels in clip["bones"].items():
                for t, angles in channels["rotation"].items():
                    p.key(bone, float(t), turn=angles, ease="LINEAR")
            render(p, preview, action, pose)


def render(p, preview, action, pose):
    p.bones["wings_closed"].scale = (0, 0, 0)
    height = {"moltres": 2.6, "articuno": 1.9, "zapdos": 1.6}[p.name]
    p.stage(eye=(-7, 8, 4), look=(0, 0, height), width=432, height=288)
    p.scene.camera.data.type = "ORTHO"
    p.scene.camera.data.ortho_scale = {"moltres": 14, "articuno": 13, "zapdos": 10}[p.name]
    frames = (0, FPS, 2 * FPS, 4 * FPS) if action == "hold" else (0, 3, 7)
    if "--film" in sys.argv and pose == "air_fly":
        frames = range(113) if action == "hold" else range(1, 8)
    for f in frames:
        p.shoot(f, str(preview / f"{pose}-{p.name}-{action}-{f:03}.png"))


if __name__ == "__main__":
    args = sys.argv[sys.argv.index("--") + 1:] if "--" in sys.argv else []
    for rig, turns in BIRDS.items():
        export(rig, turns, Path(args[0]) if args else None)
