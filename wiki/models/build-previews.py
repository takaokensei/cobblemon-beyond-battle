"""Bake Blender poses into one vertex-painted, Meshopt-packed GLB per species."""
import argparse
import hashlib
import json
import math
import os
from pathlib import Path
import struct
import subprocess
import tempfile
import sys
import traceback
import zipfile

from collections import defaultdict
from partners import paint

WIKI = Path(__file__).resolve().parents[1]
ROOT = WIKI.parent
sys.path.insert(0, str(ROOT / "tools/blender"))
from pokemon import Pokemon, bpy, FPS, Vector

JAR = ROOT / "local/cobblemon.jar"
SOURCE = ROOT / "src/main/resources/assets/companions/bedrock/animations"
# The name that the page looks for. One bite serves eight moves.
SHARED = "shared_bite"
SHARED_MOVES = json.loads((WIKI / "src/data/shared-moves.json").read_text())
BITES = json.loads((SOURCE / "companions_bite.animation.json").read_text())["animations"]


def model(pack, name):
    folder = next(k.split("/")[-2] for k in sorted(pack) if k.endswith(".geo.json")
                  and k.split("/")[-2].endswith("_" + name))
    geo = f"assets/cobblemon/bedrock/pokemon/models/{folder}/"
    skin = f"assets/cobblemon/textures/pokemon/{folder}/"
    stem = next(name+s for s in ("", "_male", "_midday", "_amped", "_redstripe", "_two_segment") if geo+name+s+".geo.json" in pack)
    tex = next((s for s in (name, stem, name+"1", name+"_1", name+"_male") if skin+s+".png" in pack), None) \
        or next(Path(k).stem for k in sorted(pack) if k.startswith(skin) and k.endswith(".png")
                and not any(w in k for w in ("alpha", "shiny", "female", "emissive")))
    idle = {"banette":"ground_idle_placeholder", "haxorus":"ground_idle_placeholder",
            "empoleon":"ground_idle_old", "cubone":"idle", "growlithe":"idle", "magneton":"air_idle"}
    # Otherwise the same idle that the shared bite was fitted to.
    with zipfile.ZipFile(JAR) as jar:
        base = geo.replace("/models/", "/animations/")
        path = next(base+s+".animation.json" for s in (stem, name) if base+s+".animation.json" in pack)
        prefix = "animation."+Path(path).name.split(".")[0]+"."
        clips = [k.removeprefix(prefix) for k, v in json.loads(jar.read(path))["animations"].items()
                 if k.startswith(prefix) and v.get("bones")]
    wanted = idle.get(name), "ground_idle", "water_idle", "air_idle", "battle_idle"
    rest = next((k for k in wanted if k in clips), None) or next((k for k in clips if "idle" in k), None) \
        or next(k for k in clips if k.startswith("blink"))
    actor = Pokemon(JAR, folder, idle=rest, model=stem, texture=tex)
    return actor


def sample(keys, time):
    # Pre/post samples allow discrete eye and mouth changes.
    previous = None
    for stamp, value in keys.items():
        t = float(stamp)
        if t > time:
            end = value["pre"] if isinstance(value, dict) and "pre" in value else value
            if isinstance(end, dict):
                end = end["post"]
            return previous.lerp(Vector(end), (time-start)/(t-start)) if previous is not None else Vector(end)
        previous = Vector(value["post"] if isinstance(value, dict) else value)
        start = t
    return previous


def transforms(actor):
    # Match Blender's glTF +Y-up local basis, including an unscaled rotation
    # for hidden bones that grow from zero scale.
    for bone in actor.bones.values():
        x, y, z = bone.location
        yield (bone.name, 'translation'), (x, z, -y)
        w, x, y, z = bone.rotation_euler.to_quaternion()
        yield (bone.name, 'rotation'), (x, z, -y, w)
        x, y, z = bone.scale
        yield (bone.name, 'scale'), (x, z, y)


def battle_pose(actor, clip, t):
    # Sample numeric Bedrock channels before the Blender coordinate conversion.
    def vector(value):
        if isinstance(value, dict):
            return {k: vector(v) for k,v in value.items() if k in ("pre","post")}
        return value if isinstance(value,list) else [value]*3

    def channel(keys):
        if not isinstance(keys, dict): return vector(keys)
        ordered = {k: vector(keys[k]) for k in sorted(keys,key=float)}
        return list(sample(ordered,t))

    actor.idle = {name: {k: channel(v) for k,v in props.items() if k in ("position","rotation","scale")}
                  for name,props in clip["bones"].items()}
    actor.pose(0)


def shared_clip(actor, move):
    """The shared motion moved in time as RetimedClips.kt does it, with the blow or the release on the tick of the move."""
    info = SHARED_MOVES["moves"][move]
    group, beat = "companions_" + info["kind"], SHARED_MOVES["beats"][info["kind"]] / 20
    clip = json.loads((SOURCE / (group + ".animation.json")).read_text())["animations"][f"animation.{group}.{actor.name}"]
    tick = info["tick"] / 20

    def at(t):
        return t * tick / beat if t <= beat else t - beat + tick
    bones = {bone: {channel: {str(round(at(float(t)), 4)): v for t, v in keys.items()} if isinstance(keys, dict) else keys
                    for channel, keys in props.items()} for bone, props in clip["bones"].items()}
    return dict(clip, animation_length=at(clip["animation_length"]), bones=bones)


def bake(actor, track, original=None):
    stem = 'companions_' + ('habit_' if track == 'habit' else '') + actor.name
    if track == SHARED:
        clip = BITES["animation.companions_bite." + actor.name]
    elif original is None and track in SHARED_MOVES["shown"].get(actor.name, "").split():
        clip = shared_clip(actor, track)
    elif original is None:
        clips = json.loads((SOURCE / (stem + '.animation.json')).read_text())['animations']
        clip = next(c for k, c in clips.items() if k.endswith('.' + track))
    else:
        clip = original
    duration = clip['animation_length']
    count = max(1, round(duration * 30))
    times = [duration * i / count for i in range(count + 1)]
    channels = defaultdict(list)
    for t in times:
        if original is not None:
            battle_pose(actor, clip, t)
            for key, value in transforms(actor):
                channels[key].append(value)
            continue
        actor.pose(t * FPS)
        for name, props in clip['bones'].items():
            bone = actor.bones[name]
            if 'rotation' in props:
                for axis, deg in enumerate(sample(props['rotation'], t)):
                    bone.rotation_euler[axis] += math.radians(deg)
            if 'position' in props:
                bone.location += actor._point(sample(props['position'], t))
            if 'scale' in props:
                bone.scale = sample(props['scale'], t)
        for key, value in transforms(actor):
            channels[key].append(value)
    return times, channels


def read(path):
    data = path.read_bytes()
    end = 20 + struct.unpack_from('<I', data, 12)[0]
    return json.loads(data[20:end]), bytearray(data[end+8:])


def write(path, doc, buf):
    header = json.dumps(doc, separators=(',', ':')).encode()
    header += b' ' * (-len(header) % 4)
    path.write_bytes(struct.pack('<4sIII4s', b'glTF', 2, 28+len(header)+len(buf), len(header), b'JSON')
                     + header + struct.pack('<I4s', len(buf), b'BIN\0') + buf)


def export(actor, tracks, tmp, supplied):
    src, packed = tmp/'paint.glb', tmp/'packed.glb'
    actor.pose(0)
    rest = dict(transforms(actor))
    paint(actor)
    bpy.ops.export_scene.gltf(filepath=str(src), export_format='GLB', export_materials='NONE',
                              export_active_vertex_color_when_no_material=True, export_animations=False)
    doc, buf = read(src)
    indices = {node.get('name'): i for i, node in enumerate(doc['nodes'])}
    doc['animations'] = []

    def accessor(rows, fmt, **limits):
        data = b''.join(struct.pack('<'+'f'*len(row), *row) for row in rows)
        doc['accessors'].append(dict(bufferView=len(doc['bufferViews']), componentType=5126,
                                     count=len(rows), type=fmt, **limits))
        doc['bufferViews'].append(dict(buffer=0, byteOffset=len(buf), byteLength=len(data)))
        buf.extend(data)
        return len(doc['accessors'])-1

    for track in tracks:
        times, channels = bake(actor, track, supplied.get(track))
        clock = accessor([(t,) for t in times], 'SCALAR', min=[0], max=[times[-1]])
        anim = dict(name=track, samplers=[], channels=[])
        for (name, prop), values in channels.items():
            if all(v == rest[name, prop] for v in values):
                continue
            output = accessor(values, 'VEC4' if prop == 'rotation' else 'VEC3')
            anim['channels'].append(dict(sampler=len(anim['samplers']), target=dict(node=indices[name], path=prop)))
            anim['samplers'].append(dict(input=clock, output=output))
        assert anim['channels'], track
        doc['animations'].append(anim)
    doc['buffers'][0]['byteLength'] = len(buf)
    write(src, doc, buf)
    subprocess.run([os.getenv('GLTFPACK','gltfpack'), '-i', src, '-o', packed,
                    '-cc','-kn','-km','-kv','-vc','10','-vp','14','-af','30'], check=True)
    final, data = read(packed)
    assert sorted(a['name'] for a in final['animations']) == sorted(tracks)
    assert not final.get('images')
    assert {k for k in indices if k and k.startswith('locator_')} <= {n.get('name') for n in final['nodes']}
    final['asset']['copyright'] = 'Adapted from Cobblemon 1.8.4 contributors, CC BY-NC 3.0 https://creativecommons.org/licenses/by-nc/3.0/'
    target = ROOT/'build/battle-reference' if args.battle else WIKI/'public/previews'
    out = target/f'{actor.name}.glb'
    out.parent.mkdir(exist_ok=True,parents=True)
    write(out, final, data)
    print(actor.name, tracks, out.stat().st_size, flush=True)


if __name__ == '__main__':
    parser = argparse.ArgumentParser()
    parser.add_argument('--battle',action='store_true',help='Local comparison bake only')
    parser.add_argument('--species', nargs='+')
    parser.add_argument('--part',type=int,default=0,help='Which share of the species, for parallel runs')
    parser.add_argument('--parts',type=int,default=1)
    args = parser.parse_args()
    assert bpy.app.version[:3] == (5, 3, 1)
    pin = json.loads((ROOT/'reference/test-deps.json').read_text())
    with JAR.open('rb') as f:
        assert hashlib.file_digest(f, 'sha512').hexdigest() == pin['main']['cobblemon.jar']['sha512']
    records = json.loads(subprocess.check_output(['node','--input-type=module','-e',
        "import {previews,sharedBites,SHARED_BITE} from './src/data/mod.mjs';"
        "console.log(JSON.stringify([...previews,...sharedBites.map(b=>({id:b.id,track:SHARED_BITE}))]))"], cwd=WIKI))
    library = defaultdict(list)
    for row in records:
        library[row['id']].append(row['track'])
    archive = zipfile.ZipFile(JAR)
    pack = set(archive.namelist())
    supplied = defaultdict(dict)
    for row in json.loads((WIKI/'src/data/battle.json').read_text()).values():
        if not args.battle or 'animation' not in row: continue
        name, track = row['id'], row['track']
        if track in supplied[name]: continue
        library[name].append(track)
        supplied[name][track] = json.loads(archive.read(row['animation']))['animations'][row['clip']]
    failures = []
    with tempfile.TemporaryDirectory() as folder:
        names = args.species or sorted(library)
        for name in names[args.part::args.parts]:
            try:
                export(model(pack, name), library[name], Path(folder), supplied[name])
            except Exception:
                failures.append(name)
                traceback.print_exc()
    if failures:
        sys.exit(str(failures))
