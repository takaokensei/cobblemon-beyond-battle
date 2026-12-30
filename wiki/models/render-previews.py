"""Bake the active mod tracks with Blender, rasterize the posed meshes with EGL."""
import argparse
import hashlib
import json
import math
import os
from pathlib import Path
import subprocess
import sys
import traceback
import zipfile

import moderngl as gl
import numpy as np
from PIL import Image

WIKI = Path(__file__).resolve().parents[1]
ROOT = WIKI.parent
sys.path.insert(0, str(ROOT / "tools/blender"))
from pokemon import Pokemon, bpy, FPS, Vector

JAR = ROOT / "local/cobblemon.jar"
SOURCE = ROOT / "src/main/resources/assets/companions/bedrock/animations"
CACHE = ROOT / "local/wiki-preview-cache"
SIZE = 640


def context():
    try:
        return gl.create_standalone_context(backend="egl")
    except ModuleNotFoundError as error:
        # Minimal CPython builds without ctypes cannot run glcontext's library search.
        if error.name != "_ctypes":
            raise
        import glcontext
        from glcontext import egl
        glcontext.get_backend_by_name = lambda _: lambda **kw: egl.create_context(
            mode="standalone", glversion=330, libgl="libGL.so.1", libegl="libEGL.so.1")
        return gl.create_standalone_context(backend="egl")


def model(pack, name):
    folder = next(k.split("/")[-2] for k in pack if k.endswith(".geo.json")
                  and k.split("/")[-2].endswith("_" + name))
    geo = f"assets/cobblemon/bedrock/pokemon/models/{folder}/"
    skin = f"assets/cobblemon/textures/pokemon/{folder}/"
    stem = next(name+s for s in ("", "_male", "_midday", "_amped") if geo+name+s+".geo.json" in pack)
    tex = next(s for s in (name, stem, name+"1", name+"_1", name+"_male") if skin+s+".png" in pack)
    idle = {"banette":"ground_idle_placeholder", "haxorus":"ground_idle_placeholder",
            "empoleon":"ground_idle_old", "cubone":"idle", "growlithe":"idle", "magneton":"air_idle"}
    actor = Pokemon(JAR, folder, idle=idle.get(name,"ground_idle"), model=stem, texture=tex)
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


def geometry(actor, clip, frames):
    objects = [o for o in actor.scene.objects if o.type == "MESH" and len(o.data.vertices)]
    vertices, uv, indices = [], [], []
    for i, obj in enumerate(objects):
        mesh = obj.data
        for tri in mesh.loop_triangles:
            for v, loop in zip(tri.vertices, tri.loops):
                vertices.append((*mesh.vertices[v].co, 1))
                uv.append(mesh.uv_layers.active.data[loop].uv[:])
                indices.append(i)
    local = np.array(vertices, dtype='f4')
    # The camera looks down on the front of the body from a fixed three-quarter angle.
    view = Vector((.94, 1, .42)).to_track_quat('Z', 'Y').to_matrix().transposed()
    view = np.array(view, dtype='f4')
    poses = []
    for frame in range(frames):
        time = frame * clip["animation_length"] / frames
        actor.pose(time * FPS)
        for name, channels in clip["bones"].items():
            bone = actor.bones.get(name)
            if bone is None:
                raise ValueError("Unknown bone " + name)
            if "rotation" in channels:
                for j, deg in enumerate(sample(channels["rotation"], time)):
                    bone.rotation_euler[j] += math.radians(deg)
            if "position" in channels:
                bone.location += actor._point(sample(channels["position"], time))
            if "scale" in channels:
                bone.scale = sample(channels["scale"], time)
        bpy.context.view_layer.update()
        matrices = np.array([o.matrix_world for o in objects], dtype='f4')
        points = np.einsum("ijk,ik->ij", matrices[indices, :3], local)
        poses.append(points @ view.T)
    poses = np.array(poses)
    lo, hi = poses.min(axis=(0,1)), poses.max(axis=(0,1))
    poses -= (lo+hi)/2
    poses *= 1.79 / max((hi-lo)[:2])
    poses[:,:,2] *= -.1
    return poses, np.array(uv, dtype='f4')


def render(ctx, actor, clip, out):
    count = max(2, round(clip["animation_length"] * 18))
    poses, uv = geometry(actor, clip, count)
    skin = Image.open(actor.material.node_tree.nodes["Image Texture"].image.filepath).convert('RGBA')
    texture = ctx.texture(skin.size, 4, skin.tobytes())
    texture.filter = gl.NEAREST, gl.NEAREST
    texture.use()
    program = ctx.program(vertex_shader="""#version 330
        in vec3 position;
        in vec2 uv;
        out vec2 st;
        void main(){
            gl_Position=vec4(position.x,-position.y,position.z,1.);
            st=vec2(uv.x,1.-uv.y);
        }""",fragment_shader="""#version 330
        uniform sampler2D skin;
        in vec2 st;
        out vec4 color;
        void main(){
            vec4 c=texture(skin,st);
            if(c.a<0.45) discard;
            vec3 p=vec3(gl_FragCoord.xy, gl_FragCoord.z*6400.);
            vec3 n=normalize(cross(dFdx(p),dFdy(p)));
            float l=dot(n,normalize(vec3(.42,.75,.55)));
            color=vec4(c.rgb*(.81+.27*l),1.);
        }""")
    buf = ctx.buffer(reserve=poses[0].nbytes)
    coords = ctx.buffer(uv)
    vao = ctx.vertex_array(program, [(buf,'3f','position'),(coords,'2f','uv')])
    target = ctx.simple_framebuffer((SIZE,SIZE))
    target.use()
    ctx.enable(gl.DEPTH_TEST)
    out.parent.mkdir(parents=True, exist_ok=True)
    tmp = out.with_suffix(".tmp.mp4")
    cmd = ["ffmpeg","-loglevel","error","-y","-f","rawvideo","-pix_fmt","rgb24","-s",f"{SIZE}x{SIZE}",
           "-r",str(count/clip["animation_length"]),"-i","-","-vf","scale=320:320:flags=lanczos",
           "-an","-c:v","libx264","-threads","2","-crf","24","-pix_fmt","yuv420p","-movflags","+faststart",str(tmp)]
    with subprocess.Popen(cmd, stdin=subprocess.PIPE) as ff:
        for pose in poses:
            target.clear(.102,.173,.208)
            buf.write(pose)
            vao.render()
            ff.stdin.write(target.read(components=3))
    for resource in (texture,vao,buf,coords,program,target):
        resource.release()
    if ff.returncode or tmp.stat().st_size < 1500:
        raise RuntimeError("Invalid encode")
    tmp.replace(out)


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--species", nargs="+")
    parser.add_argument("--track")
    parser.add_argument("--dry-run", action="store_true")
    args = parser.parse_args()
    assert bpy.app.version[:3] == (5,3,1)
    records = json.loads(subprocess.check_output(["node","--input-type=module","-e",
        "import {previews} from './src/data/mod.mjs'; console.log(JSON.stringify(previews))"], cwd=WIKI))
    CACHE.mkdir(exist_ok=True)
    pin = json.loads((ROOT/"reference/test-deps.json").read_text())
    with JAR.open("rb") as f:
        digest = hashlib.file_digest(f, "sha512").hexdigest()
    assert digest == pin['main']['cobblemon.jar']['sha512']
    version = digest.encode()+Path(__file__).read_bytes()+(ROOT/"tools/blender/pokemon.py").read_bytes()
    ctx = context()
    pack = set(zipfile.ZipFile(JAR).namelist())
    failures = []
    actor = None
    for row in records:
        name, track = row['id'], row['track']
        if args.species and name not in args.species or args.track and track != args.track:
            continue
        stem = "companions_" + ("habit_" if track=="habit" else "") + name
        clips = json.loads((SOURCE/(stem+".animation.json")).read_text())["animations"]
        clip = next(c for k,c in clips.items() if k.endswith("."+track))
        out = WIKI/"public"/row["path"]
        key = CACHE/(name+"."+track)
        fingerprint = hashlib.sha256(version+json.dumps(clip).encode()).hexdigest()
        if args.dry_run:
            print(row["path"])
            continue
        if out.exists() and key.exists() and key.read_text()==fingerprint:
            continue
        try:
            if actor is None or actor.name != name:
                actor = model(pack, name)
            render(ctx, actor, clip, out)
            key.write_text(fingerprint)
            print(name, track, out.stat().st_size, flush=True)
        except Exception:
            failures.append(row["path"])
            traceback.print_exc()
    if failures:
        sys.exit(str(failures))


if __name__ == "__main__":
    main()
