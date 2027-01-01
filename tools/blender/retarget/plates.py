"""Keep a patch of ground that is part of a model on the floor, in shared clips that are already baked.

Hippowdon stands on a sheet of sand that hangs from its body, so every motion of the body lifts the sand too.
`breath.py` holds it while it fits. This does the same to the clips of the other motions, and leaves all other
tracks and species as they are: python plates.py [kind...]
"""
import json
import math
import sys
from pathlib import Path

from bite import ART, FPS, Vector, compact, load
from breath import ground_plates

SPECIES = "hippowdon"
KINDS = "bite", "slam", "ram", "fling"


def settle(rig, clip):
    bones = {n: c for n, c in clip["bones"].items() if n not in rig.ground}
    ticks = round(clip["animation_length"]*FPS)
    added = {n: {"rotation": {}, "position": {}} for n in rig.ground}
    last = {}
    for tick in range(ticks+1):
        state = rig.playback(bones, tick/FPS)
        for name in rig.ground:
            frame = state[rig.parent(name)][0]
            turn, at = rig.base[name]
            angles = rig.still[name][2]
            rot = (frame.inverted() @ turn).to_euler("XYZ", last.get(name, rig.p._euler(angles).to_euler()))
            last[name] = rot
            shift = frame.inverted() @ ((at-state[name][1])*16)
            edge = tick in (0, ticks)
            added[name]["rotation"][str(tick/FPS)] = [0, 0, 0] if edge else [math.degrees(a)-b for a, b in zip(rot, angles)]
            added[name]["position"][str(tick/FPS)] = [0, 0, 0] if edge else [shift.x, -shift.y, shift.z]
    return dict(clip, bones={**bones, **compact({"bones": added})["bones"]})


def drift(rig, clip):
    """The farthest that a corner of the sand goes from the floor, in pixels."""
    points = [(n, Vector(p)) for n in rig.ground for p in ((30, 0, 30), (-30, 0, 30), (30, 0, -30), (-30, 0, -30))]
    worst = 0.
    for i in range(round(clip["animation_length"]*FPS)*2+1):
        state = rig.playback(clip["bones"], i/2/FPS)
        for n, p in points:
            a, b = (x[n][1]+x[n][0] @ p/16 for x in (state, rig.base))
            worst = max(worst, (a-b).length*16)
    return round(worst, 2)


def main():
    rig = load("0450_hippowdon", SPECIES, "quadruped")
    rig.ground = ground_plates(rig)
    for kind in sys.argv[1:] or KINDS:
        path = Path(ART)/f"companions_{kind}.animation.json"
        text = path.read_text()
        key = f"animation.companions_{kind}.{SPECIES}"
        clip = json.loads(text)["animations"][key]
        fixed = settle(rig, clip)
        # Replace this clip alone, so that the rest of the file stays byte for byte.
        start = text.index(json.dumps(key)+":")+len(json.dumps(key))+1
        while text[start] == " ":
            start += 1
        _, end = json.JSONDecoder().raw_decode(text, start)
        path.write_text(text[:start]+json.dumps(fixed, separators=(",", ":"))+text[end:])
        print(kind, rig.ground, "before", drift(rig, clip), "after", drift(rig, fixed), flush=True)


if __name__ == "__main__":
    main()
