"""Offline actor pass. Use bpy 5.3.1 with the locally verified 1.8.4 JAR."""
import ctypes as ct
import hashlib
import json
import math
import re
import sys
import traceback
from zipfile import ZipFile

from pathlib import Path
from catalog import ROOT, OUT, JAR, ART, catalog

sys.path.insert(0,str(ROOT/"tools/blender"))
from pokemon import Pokemon, bpy, FPS, Vector
from charge_rig import Charge, fold, spin, smooth, WORLD
import numpy as np

SIZE = 192
N = 24
shade = ct.CDLL(str(OUT/"shade.so")).shade
shade.argtypes = [ct.c_int,ct.c_void_p,ct.c_int,ct.c_void_p,ct.c_int,ct.c_int,ct.c_void_p]
shade.restype = None


def model(pack, actor):
    folder = next(p.split("/")[-2] for p in sorted(pack.NameToInfo)
                  if p.endswith(".geo.json") and p.split("/")[-2].endswith("_"+actor))
    base = "assets/cobblemon/bedrock/pokemon/"
    models = base+"models/"+folder+"/"
    available = sorted(n[len(models):-9] for n in pack.NameToInfo if n.startswith(models) and n.endswith(".geo.json"))
    stem = next((actor+s for s in ("","_male","_midday","_amped","_a","_meadow") if actor+s in available),available[0])
    tex = "assets/cobblemon/textures/pokemon/"+folder+"/"
    skin = next(n for n in (actor,stem,actor+"_1",actor+"1",stem+"_1",actor+"_male",actor+"_meadow")
                if tex+n+".png" in pack.NameToInfo)
    animations = base+"animations/"+folder+"/"
    key = stem if animations+stem+".animation.json" in pack.NameToInfo else actor
    clips = json.loads(pack.read(animations+key+".animation.json"))["animations"]
    idle = next((n for n in ("ground_idle","air_idle","water_idle","idle","ground_idle_old","ground_idle_placeholder","battle_idle")
                 if "animation."+key+"."+n in clips),None)
    fallback = next(n.split(".")[-1] for n in clips if n.startswith("animation."+key+"."))
    p = Pokemon(JAR,folder,idle=idle or fallback,model=stem,texture=skin)
    if not idle:
        p.idle = {}
    return fold(p)


def family(move):
    for kind, group in {
        "cut":"scratch dragonclaw shadowclaw xscissor aerialace",
        "bite":"bite crunch icefang firefang poisonfang thunderfang hyperfang superfang lick leechlife",
        "punch":"icepunch bulletpunch drainpunch thunderpunch firepunch closecombat playrough pound seismictoss",
        "dash":"quickattack tackle frustration return flamewheel flamecharge hornattack horndrill pursuit suckerpunch bodyslam",
        "sky":"thunder thundershock thunderbolt thunderwave blizzard icywind gust hurricane powdersnow",
        "quake":"stomp earthquake bulldoze rockslide rockthrow eruption lavaplume",
        "mind":"confusion psychic hypnosis kinesis moonblast psybeam lightscreen amnesia swordsdance reflect nastyplot protect",
        "scatter":"spore powder ragepowder poisonpowder sleeppowder stunspore fairywind smokescreen haze mist sandattack",
        "song":"sing growl supersonic disarmingvoice sonicboom screech",
        "tail":"tailwhip leafstorm razorleaf magicalleaf leafage",
        "orb":"aurasphere shadowball waterpulse eggbomb seedbomb mudbomb sludgebomb pyroball watershuriken",
    }.items():
        if move in group.split():
            return kind
    return "cast"


def body(p,row):
    move = row["move"]
    kind = row["kind"] = family(move)
    if row["group"]=="pilot":
        meta = json.loads(Path(__file__).with_name("surf.json").read_text())[p.name]
        data = (ROOT/"build/pilot"/meta["file"]).read_bytes()
        assert hashlib.sha256(data).hexdigest()==meta["sha"]
        clip = json.loads(data)
    elif row["authored"]:
        group = "companions_"+p.name
        clip = json.loads((ART/(group+".animation.json")).read_text())["animations"]["animation."+group+"."+move]
    if row["authored"] or row["group"]=="pilot":
        for name,tracks in clip["bones"].items():
            if name not in p.bones:
                continue
            for key,channel in tracks.items():
                if key not in ("rotation","position","scale"):
                    continue
                for stamp,value in channel.items():
                    p.key(name,float(stamp),ease="LINEAR",**{dict(rotation="turn",position="move",scale="scale")[key]:value})
        row["end"] = max(clip["animation_length"],row["hit"]+.58)
        return

    rig = Charge(p,{})
    names = list(p.bones)
    root = next((n for n in ("body","torso","chest") if n in names),names[0])
    contact = kind in ("bite","punch","dash","cut")
    hit = row["hit"]
    strike = hit if contact or kind=="quake" else min(row["release"],hit-.06)
    strike = row["drive"] = max(.21,strike)
    end = row["end"] = round(max(hit+.64,strike+.9),2)
    # name -> (gather, snap, delay). Limb and trunk turn in actor space.
    controls = {}
    def set_turn(n,a,b,lag=0):
        if n in names and n not in controls:
            controls[n] = a,b,lag

    legs = [n for n in names if re.match(r"(leg|foot|paw).*?(left|right)$",n)]
    broad = len(legs)>=4
    power = .64 if broad else 1.
    twist = 26 if kind in ("cut","punch","tail") else 7 if contact else 0
    pitch = 19 if kind in ("sky","mind","song") else 14
    set_turn(root,(pitch*power,0,twist),(-17*power,0,-twist*.84))
    for n in ("torso","chest","waist"):
        if n in names and n!=root:
            set_turn(n,(8,0,twist*.45),(-12,0,-twist*.52),.02)
            break
    set_turn("neck",(9,0,0),(-12,0,0),.02)
    set_turn("head",(7,0,-twist*.5),(-14 if kind=="bite" else -6,0,6),.04)
    for n in ("jaw","jaw_lower","lower_jaw"):
        set_turn(n,(-6,0,0),(20 if kind=="bite" else -19,0,0),.04)
    for n in names:
        side = -1 if "left" in n else 1
        if re.fullmatch(r"(wing|arm|flipper)_(left|right)1?|(left|right)_(wing|arm)",n):
            if "wing" in n:
                set_turn(n,(5,side*34,side*14),(-13,-side*29,-side*20),.045)
            elif kind in ("punch","cut"):
                set_turn(n,(28,side*31,side*24),(-62,-side*14,-side*20),.015 if side==1 else .11)
            else:
                set_turn(n,(-28,side*22,side*8),(13,-side*15,0),.05)
        if re.fullmatch(r"tail[1-5]?",n):
            i = int(n[-1]) if n[-1].isdigit() else 1
            sweep = 32 if kind=="tail" else 12
            set_turn(n,(-8,0,-sweep/i),(8,0,sweep/i),.035*i)
        if n.startswith("leg") and n in legs:
            set_turn(n,(-pitch*power,0,-twist),(17*power,0,twist*.84))
    row["roles"] = list(controls)
    samples = {n: [] for n in controls}
    for frame in range(math.ceil(end*FPS)+1):
        t = frame/FPS
        for n,(a,b,lag) in controls.items():
            u = t-lag
            wind = smooth(u/max(.07,strike-.16))*(1-smooth((u-strike+.16)/.16))
            snap = smooth((u-strike+.16)/.16)*(1-smooth((u-strike-.07)/.49))
            settle = .16*math.sin(12*max(0,u-strike-.19))*smooth((end-t)/.32)
            matrix = spin(a,wind+settle) @ spin(b,snap)
            parent = rig.parent(n)
            basis = rig.base[parent][0] if parent else WORLD.to_3x3()
            rest = rig.still[n]
            e = (basis.inverted() @ matrix @ basis @ rest[1]).to_euler("XYZ",p._euler(rest[2]).to_euler())
            angles = [math.degrees(v)-v0 for v,v0 in zip(e,rest[2])]
            samples[n].append(angles if 0<t<end else (0,0,0))
    # Near gimbal lock a world swing can switch Euler branches. Shrink only
    # the offending chain until both ends and the snap survive quantization.
    for n,keys in samples.items():
        peak = max(abs(a-b) for u,v in zip(keys,keys[1:]) for a,b in zip(u,v))
        limit = 72/peak if peak > 90 else 1
        for frame,angles in enumerate(keys):
            p.key(n,frame/FPS,turn=[v*limit for v in angles],ease="LINEAR")
    p.write(OUT/(p.name+"-"+move+".animation.json"),"animation.companions_"+p.name+"."+move,math.ceil(end*FPS)/FPS)


def bake(pack,row):
    p = model(pack,row["actor"])
    body(p,row)
    p.pose(0)
    image = p.material.node_tree.nodes["Image Texture"].image
    tex = np.array(image.pixels[:],dtype=np.float32)
    cubes = []
    for o in p.scene.objects:
        if o.type!="MESH": continue
        data = o.data
        uv = data.uv_layers.active.data
        points = np.array([(*data.vertices[l.vertex_index].co,1) for l in data.loops],dtype=np.float32)
        cubes.append((o.parent,points, np.array([tuple(v.uv) for v in uv],dtype=np.float32)))
    width,height=image.size
    view = Vector((1,.46,.23)).to_track_quat("Z","Y").to_matrix().transposed()
    socket = next((n for n in ("locator_mouth","locator_special","jaw","muzzle","head","torso","body") if n in p.bones),next(iter(p.bones)))
    # Cache the world-space animation once, then fit a fixed camera to its whole sweep.
    frames = []
    for t in np.linspace(0,row["end"],N):
        p.pose(float(t)*FPS)
        mats = {n:np.array(view.to_4x4() @ b.matrix_world,dtype=np.float32) for n,b in p.bones.items()}
        verts = np.concatenate([np.column_stack((pts @ mats[b.name][:3].T,uv)) for b,pts,uv in cubes
                                if np.linalg.norm(mats[b.name][:3,0])>.00001])
        frames.append((verts,mats[socket][:3,3]))
    lo,hi = np.min([v[:,:2].min(0) for v,_ in frames],0),np.max([v[:,:2].max(0) for v,_ in frames],0)
    scale = SIZE*.91/max(hi-lo)
    center = (hi+lo)/2
    row["socket"] = []
    output = np.zeros((N,SIZE,SIZE,4),dtype=np.uint8)
    for i,(v,pt) in enumerate(frames):
        v[:,:2] = (v[:,:2]-center)*[scale,-scale]+SIZE/2
        v[:,2] *= scale
        v = np.ascontiguousarray(v,dtype=np.float32)
        row["socket"].append([int(x) for x in ((pt[:2]-center)*[scale,-scale]+SIZE/2).round()])
        shade(SIZE,output[i].ctypes.data,len(v)//4,v.ctypes.data,width,height,tex.ctypes.data)
    if not np.all((output[:,:,:,3]>0).sum((1,2))>30):
        raise ValueError("empty render")
    return output


if __name__=="__main__":
    assert bpy.app.version==(5,3,1)
    pin=json.loads((ROOT/"reference/test-deps.json").read_text())["main"]["cobblemon.jar"]
    assert hashlib.sha512(JAR.read_bytes()).hexdigest()==pin["sha512"]
    failed = False
    with ZipFile(JAR) as pack:
        for i,row in enumerate(catalog()):
            if sys.argv[1:] and i not in map(int,sys.argv[1:]): continue
            try:
                (OUT/f"{i}.json").unlink(missing_ok=True)
                pixels=bake(pack,row)
                np.save(OUT/f"{i}.npy",pixels)
                (OUT/f"{i}.json").write_text(json.dumps(row))
                print(i,row["actor"],row["move"],flush=True)
            except Exception:
                failed = True
                print("FAILED",i,row["actor"],row["move"],flush=True)
                traceback.print_exc()
    if failed:
        sys.exit(1)
