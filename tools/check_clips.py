"""Run python3 tools/check_clips.py to inspect Bedrock clips without Blender.

Rank by mean peak excursion per animated bone, relative to its first pose.
A quarter turn, a block of travel and a unit scale change each count as one.
This local transform score is a viewing shortlist, not a mesh visibility test.
"""
import ast
import json
import math
import re
import sys
from bisect import bisect_right
from pathlib import Path
from zipfile import ZipFile

ROOT = Path(__file__).resolve().parents[1]
TICK = 1 / 20
UNITS = {"rotation": 90, "position": 16, "scale": 1}
SHARED = {"body", "dance", "flight", "joy", "mood", "solar"}
PARTIAL = {"hold", "release", "hold_flying", "release_flying", "start", "gallop", "brake",
           "takeoff", "boost", "landing"}


def metadata(script):
    """Read the generator's constants without importing bpy or executing scripts."""
    hits, model = [], None
    # These two older generators predate strike(). The Thunderbolt generator
    # documents contact at 1.3 s. Close Combat records each punch separately.
    if not script.exists() and script.name.startswith("strike_"):
        script = script.with_name(script.name.removeprefix("strike_"))
        if script.name == "pikachu_thunderbolt.py":
            hits = [1.3]
    if script.exists():
        for node in ast.walk(ast.parse(script.read_text(encoding="utf8"))):
            if isinstance(node, ast.Assign):
                names = {t.id for t in node.targets if isinstance(t, ast.Name)}
                if "IMPACT" in names and script.name.startswith("strike_"):
                    hits = [float(ast.literal_eval(node.value))]
                elif "PUNCHES" in names:
                    hits = [peak for peak, _, _ in ast.literal_eval(node.value)]
            if isinstance(node, ast.keyword) and node.arg == "model" and isinstance(node.value, ast.Constant):
                model = node.value.value
    return hits, model


def model_bones(jar, species, model):
    folder = re.compile(r"assets/cobblemon/bedrock/pokemon/models/\d+_" + re.escape(species) + r"/")
    paths = [p for p in jar.namelist() if folder.match(p) and p.endswith(".geo.json")]
    exact = [p for p in paths if p.endswith(f"/{model or species}.geo.json")]
    # Older clips can have sex variants without an explicit generator model.
    selected = exact if model or exact else paths
    if not selected:
        raise ValueError(f"missing model for {model or species}")
    return {bone["name"] for path in selected for geo in json.loads(jar.read(path))["minecraft:geometry"]
            for bone in geo["bones"]}


def vector(value):
    if isinstance(value, dict):
        value = value["post"]
    return tuple(map(float, value if isinstance(value, list) else [value] * 3))


def samples(track, duration):
    """Sample sparse numeric export keys on the game clock, including a partial last tick."""
    if not isinstance(track, dict):
        track = {0: track}
    keys = sorted((float(t), vector(v)) for t, v in track.items())
    times, values = zip(*keys)
    for frame in range(math.ceil(duration * 20) + 1):
        t = min(frame / 20, duration)
        i = bisect_right(times, t)
        if i == 0 or i == len(times):
            yield t, values[max(0, i - 1)]
        else:
            u = (t - times[i - 1]) / (times[i] - times[i - 1])
            yield t, tuple(a + u * (b - a) for a, b in zip(values[i - 1], values[i]))


def inspect_clip(clip, check, hits=(), bones=None):
    errors, peaks = [], []
    for bone, channels in clip["bones"].items():
        if check and bones is not None and bone not in bones:
            errors.append(f"{bone} absent from model")
        peak = 0
        for channel, track in channels.items():
            frames = list(samples(track, clip["animation_length"]))
            first = frames[0][1]
            peak = max(peak, max(math.dist(first, pose) for _, pose in frames) / UNITS[channel])
            if not check:
                continue
            if math.dist(first, frames[-1][1]) > 1e-6:
                errors.append(f"{bone}.{channel} ends at {frames[-1][1]}, starts at {first}")
            if channel == "rotation":
                for (start, a), (end, b) in zip(frames, frames[1:]):
                    # The three-tick snap in Strike.write_strike ends at impact.
                    if any(end > hit - 3 * TICK + 1e-9 and start < hit for hit in hits):
                        continue
                    jump = max(abs(x - y) for x, y in zip(a, b))
                    if jump > 90 + 1e-6:
                        errors.append(f"{bone} jumps {jump:.2f} degrees at {end:g}s")
        peaks.append(peak)
    return sum(peaks) / max(1, len(peaks)), errors


def scan(root, jar):
    scores, errors = [], []
    for path in sorted((root / "src").rglob("*.animation.json")):
        try:
            animations = json.loads(path.read_text(encoding="utf8"))["animations"]
        except (ValueError, KeyError) as exc:
            errors.append(f"{path.name}: {exc}")
            continue
        for name, clip in animations.items():
            try:
                group, action = name.removeprefix("animation.companions_").rsplit(".", 1)
                species = group.removeprefix("habit_")
                habit = action == "habit"
                script = f"habit_{species}" if habit else f"strike_{species}_{action}"
                generator = root / "tools/blender" / f"{script}.py"
                hits, model = metadata(generator)
                check = habit or (group not in SHARED and action not in PARTIAL)
                bones = None
                if check and jar:
                    try:
                        bones = model_bones(jar, species, model)
                    except ValueError as exc:
                        errors.append(f"{name}: {exc}")
                score, issues = inspect_clip(clip, check, () if habit else hits, bones)
                scores.append((score, name))
                errors.extend(f"{name}: {issue}" for issue in issues)
            except (KeyError, ValueError, TypeError, SyntaxError) as exc:
                errors.append(f"{name}: {exc}")
    return sorted(scores), errors


def main(root=ROOT):
    source = root / "local/cobblemon.jar"
    if source.is_file():
        with ZipFile(source) as jar:
            scores, errors = scan(root, jar)
    else:
        print("No local/cobblemon.jar. Skipping model bone checks.")
        scores, errors = scan(root, None)
    print(f"Least motion among {len(scores)} clips (mean peak per bone):")
    for score, name in scores[:30]:
        print(f"{score:8.4f}  {name}")
    for error in errors:
        print(error, file=sys.stderr)
    return int(bool(errors) or not scores)


if __name__ == "__main__":
    sys.exit(main())
