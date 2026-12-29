"""Reusable takeoff, boost, and landing clips for every flying Pokémon archetype in Cobblemon.

    ~/bpy/bin/python tools/blender/flight_archetypes.py [folder for preview pictures]

Writes 21 additive clips (7 archetypes × takeoff/boost/landing) into:
    src/main/resources/assets/companions/bedrock/animations/companions_flight.animation.json

Every clip drives `body` cleanly (221/223 modeled flyers have it), and winged archetypes add
conservative bone motions for Cobblemon's bird (`wing_open_*`), simple (`wing_left/right`), and
membrane (`wing_*_base` / `wing_base_*`) rigs.
"""
import json
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).parent))
from pokemon import Pokemon

ROOT = Path(__file__).resolve().parents[2]
JAR = ROOT / "local/cobblemon.jar"
OUT = ROOT / "src/main/resources/assets/companions/bedrock/animations/companions_flight.animation.json"

# (archetype, representative model folder, optional geo basename, idle for takeoff, idle for air, eye)
ARCHETYPES = [
    ("winged_bird", "0164_noctowl", None, "ground_idle", "air_fly", (-6.8, 3.0, 2.2)),
    ("winged_membrane", "0380_latias", None, "ground_idle", "ground_idle", (-7.6, 3.2, 2.2)),
    ("winged_simple", "0012_butterfree", "butterfree_male", "air_idle", "air_fly", (-5.2, 2.2, 1.4)),
    ("levitate_psychic", "0151_mew", None, "ground_idle", "ground_idle", (-4.8, 2.0, 1.3)),
    ("levitate_ghost", "0093_haunter", None, "ground_idle", "ground_idle", (-5.8, 2.5, 1.8)),
    ("levitate_tech", "0081_magnemite", None, "air_idle", "air_fly", (-4.2, 1.8, 1.0)),
    ("levitate_float", "0110_weezing", None, "ground_idle", "air_fly", (-6.4, 2.8, 1.8)),
]

POSES = {
    "winged_bird": {
        "takeoff": (1.0, (0.14, 0.34, 0.46, 0.72), {
            ("body", "move", 0): ((0, -0.4, 0), (0, -3.2, 1.5), (0, 3.4, -1.8), (0, 1.1, -0.5)),
            ("body", "turn", 0): ((3, 0, 0), (18, 0, 0), (-14, 0, 0), (-4, 0, 0)),
            ("wing_open_*1", "turn", 0): ((0, 0, 0), (0, 0, 26), (6, -8, -42), (0, 0, -10)),
            ("wing_open_*", "turn", 0): ((0, 0, 0), (0, 0, 26), (6, -8, -42), (0, 0, -10)),
            ("wing_open_*2", "turn", 0.03): ((0, 0, 0), (0, 0, 14), (0, -6, -22), (0, 0, -6)),
            ("wing_closed_*1", "turn", 0): ((0, 0, 0), (-12, 14, 8), (8, -8, -6), (0, 0, 0)),
            ("wing_closed_*", "turn", 0): ((0, 0, 0), (-12, 14, 8), (8, -8, -6), (0, 0, 0)),
            ("tail", "turn", 0.03): ((-2, 0, 0), (-14, 0, 0), (14, 0, 0), (4, 0, 0)),
        }),
        "boost": (1.6, (0.20, 0.36, 0.56, 1.12), {
            ("body", "move", 0): ((0, 2.0, 2.4), (0, -1.4, -4.4), (0, -0.4, -2.8), (0, 0, -1.5)),
            ("body", "turn", 0): ((-12, 0, 0), (14, 0, 0), (16, 0, 0), (9, 0, 0)),
            ("wing_open_*1", "turn", 0): ((0, 10, 36), (6, -12, -46), (-4, 14, -20), (-2, 10, -14)),
            ("wing_open_*", "turn", 0): ((0, 10, 36), (6, -12, -46), (-4, 14, -20), (-2, 10, -14)),
            ("wing_open_*2", "turn", 0.03): ((0, 6, 16), (0, -8, -22), (0, 8, -8), (0, 6, -6)),
            ("tail", "turn", 0.03): ((8, 0, 0), (-10, 0, 0), (-4, 0, 0), (-3, 0, 0)),
        }),
        "landing": (1.0, (0.16, 0.34, 0.56, 0.80), {
            ("body", "move", 0): ((0, 1.0, 1.0), (0, 2.0, 1.8), (0, -1.6, 0.9), (0, -1.2, 0)),
            ("body", "turn", 0): ((-22, 0, 0), (-42, 0, 0), (-36, 0, 0), (-12, 0, 0)),
            ("wing_open_*1", "turn", 0): ((0, -8, 22), (-4, -16, 32), (4, -10, -24), (0, 0, 8)),
            ("wing_open_*", "turn", 0): ((0, -8, 22), (-4, -16, 32), (4, -10, -24), (0, 0, 8)),
            ("wing_open_*2", "turn", 0.03): ((0, -6, 10), (0, -12, 14), (0, -6, -12), (0, 0, 4)),
            ("tail", "turn", 0.02): ((10, 0, 0), (20, 0, 0), (12, 0, 0), (4, 0, 0)),
        }),
    },
    "winged_membrane": {
        "takeoff": (1.0, (0.14, 0.34, 0.46, 0.72), {
            ("body", "move", 0): ((0, -0.5, 0), (0, -4.0, 1.6), (0, 3.4, -1.8), (0, 1.0, -0.5)),
            ("body", "turn", 0): ((2, 0, 0), (16, 0, 0), (-14, 0, 0), (-4, 0, 0)),
            ("wing_*_base", "turn", 0): ((0, 0, -6), (0, 10, 36), (0, -6, -42), (0, 0, -10)),
            ("wing_base_*", "turn", 0): ((0, 0, -6), (0, 10, 36), (0, -6, -42), (0, 0, -10)),
            ("wing_*", "turn", 0.03): ((0, -4, 0), (0, -18, 0), (0, 24, 0), (0, 6, 0)),
        }),
        "boost": (1.6, (0.20, 0.38, 0.56, 1.15), {
            ("body", "move", 0): ((0, 2.2, 2.4), (0, -1.5, -4.6), (0, -0.3, -2.8), (0, 0, -1.6)),
            ("body", "turn", 0): ((-14, 0, 0), (14, 0, 0), (16, 0, 0), (9, 0, 0)),
            ("wing_*_base", "turn", 0): ((0, 6, 34), (0, -8, -42), (-4, 6, -14), (-2, 4, -10)),
            ("wing_base_*", "turn", 0): ((0, 6, 34), (0, -8, -42), (-4, 6, -14), (-2, 4, -10)),
        }),
        "landing": (1.0, (0.16, 0.34, 0.56, 0.80), {
            ("body", "move", 0): ((0, 1.0, 1.0), (0, 2.0, 2.0), (0, -1.8, 0.9), (0, -1.4, 0)),
            ("body", "turn", 0): ((-22, 0, 0), (-40, 0, 0), (-34, 0, 0), (-12, 0, 0)),
            ("wing_*_base", "turn", 0): ((0, 0, 20), (0, -8, 30), (0, -6, -24), (0, 0, 8)),
            ("wing_base_*", "turn", 0): ((0, 0, 20), (0, -8, 30), (0, -6, -24), (0, 0, 8)),
        }),
    },
    "winged_simple": {
        "takeoff": (1.0, (0.14, 0.34, 0.46, 0.72), {
            ("body", "move", 0): ((0, -0.5, 0), (0, -3.6, 1.5), (0, 3.6, -1.8), (0, 1.1, -0.5)),
            ("body", "turn", 0): ((2, 0, 0), (14, 0, 0), (-12, 0, 0), (-4, 0, 0)),
            # Pure Y sweep on wing_left/right so flat insect/bat/dragon wings never twist open.
            ("wing_*", "turn", 0): ((0, 4, 0), (0, -24, 0), (0, 34, 0), (0, 10, 0)),
            ("wing_*2", "turn", 0.02): ((0, 2, 0), (0, -12, 0), (0, 18, 0), (0, 5, 0)),
        }),
        "boost": (1.6, (0.20, 0.36, 0.56, 1.12), {
            ("body", "move", 0): ((0, 2.0, 2.2), (0, -1.4, -4.2), (0, -0.3, -2.5), (0, 0, -1.4)),
            ("body", "turn", 0): ((-10, 0, 0), (12, 0, 0), (14, 0, 0), (8, 0, 0)),
            ("wing_*", "turn", 0): ((0, -24, 0), (0, 34, 0), (0, 14, 0), (0, 8, 0)),
            ("wing_*2", "turn", 0.02): ((0, -12, 0), (0, 18, 0), (0, 7, 0), (0, 4, 0)),
        }),
        "landing": (1.0, (0.16, 0.34, 0.56, 0.80), {
            ("body", "move", 0): ((0, 1.0, 1.0), (0, 2.0, 1.8), (0, -1.8, 0.8), (0, -1.2, 0)),
            ("body", "turn", 0): ((-20, 0, 0), (-38, 0, 0), (-32, 0, 0), (-10, 0, 0)),
            ("wing_*", "turn", 0): ((0, 16, 0), (0, 26, 0), (0, -18, 0), (0, 6, 0)),
            ("wing_*2", "turn", 0.02): ((0, 9, 0), (0, 14, 0), (0, -10, 0), (0, 3, 0)),
        }),
    },
    # Wingless psychic levitators (Mew, Mewtwo, Abra, Unown, Chimecho, Metagross...): calm poise, telekinetic lean.
    "levitate_psychic": {
        "takeoff": (1.0, (0.16, 0.36, 0.56, 0.80), {
            ("body", "move", 0): ((0, -1.2, 0), (0, -2.8, 0.6), (0, 3.8, -0.8), (0, 1.4, -0.3)),
            ("body", "turn", 0): ((-2, 0, 0), (-6, 0, 0), (-10, 0, 0), (-3, 0, 0)),
        }),
        "boost": (1.6, (0.20, 0.42, 0.72, 1.22), {
            ("body", "move", 0): ((0, 1.2, 1.4), (0, 1.8, -3.6), (0, 0.8, -2.6), (0, 0.3, -1.2)),
            ("body", "turn", 0): ((-8, 0, 0), (20, 0, 0), (22, 0, 0), (10, 0, 0)),
        }),
        "landing": (1.0, (0.18, 0.40, 0.64, 0.86), {
            ("body", "move", 0): ((0, 1.2, 0.8), (0, 2.0, 1.2), (0, -0.8, 0.4), (0, -0.5, 0)),
            ("body", "turn", 0): ((-14, 0, 0), (-26, 0, 0), (-14, 0, 0), (-4, 0, 0)),
        }),
    },
    # Wingless spectral levitators (Gastly, Haunter, Gengar, Chandelure, Drifblim...): eerie sink, rolling swoop.
    "levitate_ghost": {
        "takeoff": (1.0, (0.16, 0.36, 0.54, 0.78), {
            ("body", "move", 0): ((0.4, -1.4, 0), (-0.4, -3.2, 1.0), (0.3, 4.0, -1.2), (0, 1.3, -0.4)),
            ("body", "turn", 0): ((2, 0, 4), (6, 0, -6), (-12, 0, 5), (-4, 0, -2)),
        }),
        "boost": (1.6, (0.22, 0.44, 0.74, 1.24), {
            ("body", "move", 0): ((-0.5, 1.4, 1.8), (0.6, 1.0, -4.2), (-0.4, 0.4, -2.8), (0, 0.2, -1.4)),
            ("body", "turn", 0): ((-10, 0, -6), (24, 0, 7), (26, 0, -6), (10, 0, 3)),
        }),
        "landing": (1.0, (0.18, 0.40, 0.64, 0.86), {
            ("body", "move", 0): ((0.3, 1.4, 1.0), (-0.4, 2.2, 1.4), (0.2, -1.2, 0.6), (0, -0.6, 0)),
            ("body", "turn", 0): ((-12, 0, 6), (-24, 0, -7), (-12, 0, 4), (-3, 0, 0)),
        }),
    },
    # Wingless magnetic/tech levitators (Magnemite, Magneton, Magnezone, Klinklang...): taut mechanical thrust.
    "levitate_tech": {
        "takeoff": (1.0, (0.12, 0.30, 0.44, 0.72), {
            ("body", "move", 0): ((0, -0.8, 0), (0, -1.8, 0), (0, 3.8, -0.4), (0, 2.0, -0.2)),
            ("body", "turn", 0): ((0, 0, 0), (-4, 0, 0), (6, 0, 0), (2, 0, 0)),
        }),
        "boost": (1.6, (0.16, 0.34, 0.68, 1.20), {
            ("body", "move", 0): ((0, 1.4, 1.2), (0, 0.6, -4.0), (0, 0.4, -3.0), (0, 0.2, -1.4)),
            ("body", "turn", 0): ((-6, 0, 0), (20, 0, 0), (20, 0, 0), (8, 0, 0)),
        }),
        "landing": (1.0, (0.16, 0.36, 0.62, 0.84), {
            ("body", "move", 0): ((0, 1.0, 0.8), (0, 1.6, 1.0), (0, -1.0, 0.3), (0, -0.4, 0)),
            ("body", "turn", 0): ((-12, 0, 0), (-22, 0, 0), (-8, 0, 0), (-2, 0, 0)),
        }),
    },
    # Wingless floaters (Weezing, Koffing, Porygon, Dragonair, Rayquaza...): buoyant puff-dip and smooth drift.
    "levitate_float": {
        "takeoff": (1.0, (0.16, 0.36, 0.56, 0.80), {
            ("body", "move", 0): ((0, -1.0, 0), (0, -2.6, 0.8), (0, 3.4, -0.8), (0, 1.2, -0.3)),
            ("body", "turn", 0): ((2, 0, 0), (8, 0, 0), (-10, 0, 0), (-3, 0, 0)),
        }),
        "boost": (1.6, (0.20, 0.42, 0.72, 1.22), {
            ("body", "move", 0): ((0, 1.4, 1.4), (0, 1.0, -3.4), (0, 0.4, -2.2), (0, 0.2, -1.0)),
            ("body", "turn", 0): ((-8, 0, 0), (18, 0, 0), (18, 0, 0), (8, 0, 0)),
        }),
        "landing": (1.0, (0.18, 0.40, 0.64, 0.86), {
            ("body", "move", 0): ((0, 1.0, 0.8), (0, 1.8, 1.2), (0, -1.0, 0.4), (0, -0.5, 0)),
            ("body", "turn", 0): ((-12, 0, 0), (-22, 0, 0), (-12, 0, 0), (-3, 0, 0)),
        }),
    },
}


def main():
    preview_dir = Path(sys.argv[1]) if len(sys.argv) > 1 else None
    if preview_dir:
        preview_dir.mkdir(parents=True, exist_ok=True)
    OUT.parent.mkdir(parents=True, exist_ok=True)
    if OUT.exists():
        OUT.unlink()

    combined = {"format_version": "1.8.0", "animations": {}}
    tmp_path = OUT.with_suffix(".tmp.json")

    for archetype, folder, model_name, idle_ground, idle_air, eye in ARCHETYPES:
        for phase in ("takeoff", "boost", "landing"):
            seconds, times, poses = POSES[archetype][phase]
            idle = idle_ground if phase == "takeoff" else idle_air
            p = Pokemon(JAR, folder, idle, model=model_name)
            # Author every bone in the archetype definition into the JSON, even if the preview species
            # uses a slightly different bone variant (e.g., wing_open_* vs wing_open_*1).
            real_bones = set(p.bones.keys())
            authored = {}
            for (bone, what, late), values in poses.items():
                for side, s in (("right", 1), ("left", -1)) if "*" in bone else (("", 1),):
                    bname = bone.replace("*", side)
                    keys = {0.0: [0.0, 0.0, 0.0]}
                    for t, (x, y, z) in zip(times, values):
                        tk = round(min(t + late, seconds - 0.05), 3)
                        keys[tk] = [round(float(x), 3), round(float(y * s), 3), round(float(z * s), 3)]
                    keys[round(float(seconds), 3)] = [0.0, 0.0, 0.0]
                    channel = "position" if what == "move" else "rotation"
                    authored.setdefault(bname, {})[channel] = {
                        f"{k:.3f}".rstrip("0").rstrip(".") or "0": v for k, v in sorted(keys.items())
                    }
                    if bname in real_bones:
                        p.key(bname, 0, **{what: (0, 0, 0)})
                        for t, (x, y, z) in zip(times, values):
                            p.key(bname, min(t + late, seconds - 0.05), **{what: (x, y * s, z * s)})
                        p.key(bname, seconds, **{what: (0, 0, 0)})
            clip_name = f"animation.companions_flight.{archetype}_{phase}"
            combined["animations"][clip_name] = {
                "animation_length": seconds,
                "bones": authored,
            }
            print("Authored", clip_name, f"({len(authored)} bones)")
            if preview_dir:
                p.stage(eye=eye, look=(0, 0.05, 1.0))
                frames = (0, 6, 10, 14) if phase != "boost" else (0, 6, 12, 22)
                for f in frames:
                    p.shoot(f, str(preview_dir / f"{archetype}_{phase}_{f:03d}.png"))

    tmp_path.write_text(json.dumps(combined, indent=2) + "\n", encoding="utf8")
    tmp_path.replace(OUT)
    print("Wrote", OUT.relative_to(ROOT), f"({len(combined['animations'])} clips)")


if __name__ == "__main__":
    main()
