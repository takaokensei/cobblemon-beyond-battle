"""Dragonite draws a deep breath, fires Hyper Beam and rocks back on planted feet.

    python tools/blender/strike_dragonite_hyperbeam.py [preview folder]
"""
import sys

from charge_rig import smooth, strike
from dragonite_hold import SCALE_PEAKS, export_scales, model
from pokemon import FPS

IMPACT = 1.6
SECONDS = 2.5
TURNS = {
    "chest": ((21, 0, 0), (-29, 0, 0)),
    "chest2": ((12, 0, 0), (-16, 0, 0)),
    "neck": ((9, 0, 0), (14, 0, 0)),
    "head": ((-13, 0, 0), (30, 0, 0)),
    "tail1": ((-6, 0, 6), (-20, 0, -8)),
    "tail2": ((-5, 0, 9), (-7, 0, -6)),
    "tail3": ((-7, 0, 8), (-3, 0, -5)),
}
MOVES = {"body": ((0, -.22, -.09), (0, .33, -.16))}
STAY = ((0, 0, 0), (0, 0, 0))
REACHES = []
for side, sign in (("left", 1), ("right", -1)):
    TURNS[f"wing_{side}"] = ((-26, 19 * sign, -21 * sign), (-12, 6 * sign, 12 * sign))
    TURNS[f"wing_{side}2"] = ((0, 12 * sign, -15 * sign), (0, -10 * sign, -16 * sign))
    TURNS[f"arm_{side}"] = ((8, 38 * sign, 12 * sign), (-35, 18 * sign, -15 * sign))
    TURNS[f"arm_{side}2"] = ((16, 10 * sign, 0), (6, 0, 0))
    TURNS[f"antenna_{side}"] = ((-14, 0, 8 * sign), (32, 0, -6 * sign))
    REACHES.append((f"foot_{side}", [f"leg_{side}", f"leg_{side}2", f"leg_{side}3"], STAY, True))

VIEWS = {
    "side": ((7.6, 3.7, 2.9), (0, -.2, 1.6)),
    "behind": ((-2.6, -7.4, 5.2), (0, -.35, 1.6)),
}


def prepare():
    p = model()
    p.seconds = SECONDS
    # Kick back after the beam leaves, then ease off the heels.
    p.flow("torso", {0: (0, 0, 0), IMPACT: (0, 0, 0), IMPACT + .2: (-18, 0, 0),
                     IMPACT + .55: (-5, 0, 0), SECONDS: (0, 0, 0)})
    for frame in range(round(SECONDS * FPS) + 1):
        t = frame / FPS
        breath = smooth(t / 1.1) * smooth((IMPACT + .05 - t) / .2)
        opening = smooth((t - .25) / .55) * smooth((2.25 - t) / .2)
        scales = {"mouth_open": (opening,) * 3, "mouth_closed": (0, 0, 0)}
        for name, peak in SCALE_PEAKS.items():
            scales[name] = tuple(1 + (v - 1) * breath for v in peak)
        for name, scale in scales.items():
            p.bones[name].scale = scale
            p.bones[name].keyframe_insert(data_path="scale", frame=frame)
    return p


if __name__ == "__main__":
    actor = prepare()
    strike(__file__, lambda: actor, IMPACT, TURNS, MOVES, REACHES, views=VIEWS,
           out=(sys.argv[1:] or [None])[0], seconds=SECONDS)
    export_scales(actor, "animation.companions_dragonite.hyperbeam", SECONDS)
