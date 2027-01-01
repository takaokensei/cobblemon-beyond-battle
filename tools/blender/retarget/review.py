"""Review exported motion, never the unquantized working poses."""
import argparse
import json
from pathlib import Path
from zipfile import ZipFile

from cohort import digest


def read_clip(folder, row):
    path = folder/f"{row['folder']}-{row['variant']}.json"
    if digest(path.read_bytes()) != row["sha"]:
        raise ValueError(f"stale clip {path}")
    return json.loads(path.read_bytes())


def pack(folder, rows, variant):
    # Minecraft 1.21.1, disposable comparisons only. Keep A stock.
    clips = {}
    for row in rows:
        if row["variant"] != variant or "error" in row or row["rejected"]:
            continue
        species = row["folder"].split("_", 1)[1]
        clips["animation.companions_surf_generated."+species] = read_clip(folder,row)
    if not clips:
        raise ValueError("no candidates passed, keep the baseline")
    with ZipFile(folder/f"surf-{variant}.zip", "x") as z:
        z.writestr("pack.mcmeta", json.dumps({"pack":{"pack_format":34,"description":"Surf comparison "+variant}}))
        z.writestr("assets/companions/bedrock/animations/companions_surf_generated.animation.json",
                   json.dumps({"format_version":"1.8.0", "animations":clips}, sort_keys=True))


def preview(folder, row):
    import sys
    sys.path.insert(0,str(Path(__file__).resolve().parents[1]))
    from anatomy import load
    from mathutils import Vector
    from pokemon import WORLD
    from pokemon import bpy

    rig,_ = load(row)
    p = rig.p
    clip = read_clip(folder,row)
    p.stage(width=200,height=200)
    camera = p.scene.camera
    camera.data.type = "ORTHO"
    points = [v for _,v,_ in rig.points(rig.base)]
    low = Vector(map(min, zip(*points)))
    high = Vector(map(max, zip(*points)))
    mid = (low+high)/2
    camera.data.ortho_scale = max(high-low)*1.55
    p.scene.cycles.samples = 2
    for tick in (0,5,8,14,34,40):
        state = rig.playback(clip["bones"],tick/20)
        for name,bone in p.bones.items():
            frame,place = state[name]
            parent, origin = state.get(rig.parent(name), (WORLD.to_3x3(), Vector()))
            bone.location = parent.inverted() @ ((place-origin)*16)
            bone.rotation_euler = (parent.inverted() @ frame).to_euler()
        bpy.context.view_layer.update()
        for view,axis in (("side",Vector((1,0,.12))),("rear",Vector((.35,-1,.5)))):
            camera.location = mid+axis*max(3.,camera.data.ortho_scale*2)
            camera.rotation_euler = (-axis).to_track_quat("-Z","Y").to_euler()
            p.scene.render.filepath = str((folder/f"{row['capture']}-{view}-{tick:02}.png").resolve())
            bpy.ops.render.render(write_still=True)


if __name__ == "__main__":
    cli = argparse.ArgumentParser()
    cli.add_argument("folder",type=Path)
    mode = cli.add_mutually_exclusive_group(required=True)
    mode.add_argument("--pack",choices="BCD")
    mode.add_argument("--preview",metavar="FOLDER")
    args = cli.parse_args()
    rows = json.loads((args.folder/"results.json").read_text())["rows"]
    if args.pack:
        pack(args.folder,rows,args.pack)
    else:
        for row in rows:
            if row["folder"] == args.preview and "sha" in row:
                preview(args.folder,row)
