"""Run with ~/bpy/bin/python tools/blender/retarget/run.py dev"""
import argparse
import json
import random
import sys
import time
from pathlib import Path

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE.parent))
from cohort import ROOT, DOC, JAR, ART, digest, SEED
from pokemon import bpy
from anatomy import load
from motion import match, decision
from solve import bake, references, validate

GENERIC = ART/"companions_surf.animation.json"
OUT = ROOT/"build/surf"
SOURCE = "0062_poliwrath"


def encode(data):
    return json.dumps(data, sort_keys=True, allow_nan=False, separators=(",", ":"))+"\n"


def inputs():
    return digest(b"".join(p.read_bytes() for p in [
        *sorted(HERE.glob("*.py")), HERE.parent/"charge_rig.py", HERE.parent/"pokemon.py",
        GENERIC, DOC/"cohort.json"]))


def source_track(rows):
    rig,_ = load(next(row for row in rows if row["folder"] == SOURCE and row["split"] == "dev"))
    clip,_ = bake(rig,0)
    frames = [rig.descriptors(rig.playback(clip["bones"], i/20)) for i in range(9)]
    return {role:[f[role] for f in frames] for role in rig.roles}


def batch(row, source, generic, dest):
    folder = row["folder"]
    order = list("ABCD")
    random.Random(SEED+folder).shuffle(order)
    rig = None
    baseline = None
    ref = dict(gain=0)
    failure = None
    for variant in "ABCD":
        start = time.monotonic()
        result = dict(**row, variant=variant, capture=f"{folder}-{order.index(variant)+1}",
                      visual=None, manual_edits=0, playing_clip=None)
        path = dest/f"{folder}-{variant}.json"
        try:
            if failure:
                raise ValueError(failure)
            if variant == "A":
                rig, clips = load(row)
            result["profile"] = rig.profile
            if variant == "C":
                ref = match(source, references(rig, clips))
            result["match"] = ref
            if variant == "D":
                result["reference_used"] = bool(ref["gain"])
            result["effective"] = "B" if variant == "C" and not ref["gain"] else variant
            if variant == "A":
                clip = generic
            elif variant == "C" and not ref["gain"]:
                clip = baseline
            else:
                clip, result["min_scale"] = bake(rig, ref["gain"], variant == "D", ref.get("response"))
                if variant == "B":
                    baseline = clip
            metrics = validate(rig,clip,variant=="A")
            result.update(metrics=metrics, rejected=decision(metrics))
            data = encode(clip)
            result.update(bytes=len(data), sha=digest(data.encode()))
            path.write_text(data)
        except (ValueError, KeyError, ArithmeticError) as exc:
            if rig is None or (variant == "B" and baseline is None):
                failure = str(exc)
            result.update(rejected=["error"], error=f"{type(exc).__name__}: {exc}")
        result["seconds"] = round(time.monotonic()-start,3)
        print(folder,variant,result.get("error",result["rejected"]),flush=True)
        yield result


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("split", choices=("dev","test"))
    parser.add_argument("--only")
    parser.add_argument("--out",type=Path,default=OUT)
    args = parser.parse_args()
    manifest = json.loads((DOC/"cohort.json").read_text())
    if bpy.app.version != (5,3,1) or digest(JAR.read_bytes()) != manifest["jar"]:
        sys.exit("Expected bpy 5.3.1 and the pinned JAR")
    fingerprint = inputs()
    if args.split == "test":
        freeze = json.loads((DOC/"freeze.json").read_text())
        if freeze["inputs"] != fingerprint or args.only or freeze["primary"] not in ("B","C","D"):
            sys.exit("Evaluation requires the full frozen pipeline")
    rows = manifest["rows"]
    source = source_track(rows)
    generic = json.loads(GENERIC.read_text())["animations"]["animation.companions_surf.surf"]
    dest = args.out/args.split
    dest.mkdir(parents=True,exist_ok=False)
    results = []
    for row in rows:
        if row["split"] == args.split and (not args.only or args.only == row["folder"]):
            results.extend(batch(row,source,generic,dest))
    if not results:
        sys.exit("No matching rigs")
    (dest/"results.json").write_text(encode(dict(inputs=fingerprint,rows=results)))
    print(fingerprint)


if __name__ == "__main__":
    main()
