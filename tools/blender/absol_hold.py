"""Absol gathers a charge, raises its crescent horn and braces on four paws."""
import sys
import subprocess
from pathlib import Path

sys.path.insert(0, str(Path(__file__).parent))
from charge_rig import hold, lowest, release
from pokemon import Pokemon, curves

JAR = Path(__file__).resolve().parents[2] / "local/cobblemon.jar"
CLIP = Path(__file__).resolve().parents[2] / "src/main/resources/assets/companions/bedrock/animations/companions_absol.animation.json"

# An omen-like rise: the chest comes up, the head tracks the target, and the
# crescent horn turns into view while Absol keeps its four paws planted.
TURNS = {
    "torso": ((16, 0, -8), 0.00, (1.6, 0, 1.8)),
    "torso2": ((12, 0, -8), 0.10, (1.4, 0, 1.6)),
    "neck": ((7, 0, 5), 0.18, (1.5, 0, 2.0)),
    "head": ((5, 0, 12), 0.28, (2.0, 0, 2.6)),
    "horn": ((-12, 0, -22), 0.46, (1.4, 0, 1.8)),
    "hair": ((-6, 0, -18), 0.34, (1.7, 0, 2.4)),
    "hair2": ((-12, 6, 18), 0.44, (2.4, 1.5, 2.8)),
    "hair3": ((-10, -6, 14), 0.52, (2.0, 1.3, 2.5)),
    "chest_fluff": ((-10, 0, 5), 0.22, (1.8, 0, 1.5)),
    "chest_fluff2": ((-7, 0, 3), 0.30, (1.6, 0, 1.3)),
    "chest_fluff3": ((-6, 0, -3), 0.38, (1.4, 0, 1.4)),
    "tail": ((-20, 0, 20), 0.30, (2.4, 0, 3.2)),
    "leg_back_left": ((-8, -5, -3), 0.10, (0.8, 0.6, 0.6)),
    "leg_back_right": ((-8, 5, 3), 0.14, (0.8, 0.6, 0.6)),
}

MOVES = {"body": ((0, -0.12, 0), 0.0)}
PLANTS = (
    ("foot_front_left", ("leg_front_left", "leg_front_left2"), (0.12, 0, 0.02), True),
    ("foot_front_right", ("leg_front_right", "leg_front_right2"), (-0.12, 0, 0.02), True),
    ("foot_back_left", ("leg_back_left", "leg_back_left2", "leg_back_left3"), (0.06, 0, 0.02), True),
    ("foot_back_right", ("leg_back_right", "leg_back_right2", "leg_back_right3"), (-0.06, 0, 0.02), True),
)

VIEWS = {
    "side": ((6.0, 4.0, 2.4), (0, 0, 1.5)),
    "behind": ((-4.0, -6.0, 4.2), (0, 0, 1.5)),
}


def keep_claws_above_floor(p):
    """The idle pose dips a claw by 0.003 blocks; lift the overlay by 0.1 model pixel."""
    body = p.keys["body"]
    for curve in curves(body):
        if curve.data_path == "location" and curve.array_index == 1:
            for point in curve.keyframe_points:
                point.co.y += 0.12
                point.handle_left.y += 0.12
                point.handle_right.y += 0.12
            curve.update()


def make_hold():
    p = Pokemon(JAR, "0359_absol", "ground_idle")
    hold(p, TURNS, MOVES, PLANTS)
    keep_claws_above_floor(p)
    p.write(CLIP, "animation.companions_absol.hold")
    return p


def make_release():
    p = Pokemon(JAR, "0359_absol", "ground_idle")
    release(p, TURNS, MOVES, PLANTS)
    keep_claws_above_floor(p)
    p.write(CLIP, "animation.companions_absol.release")
    return p


if __name__ == "__main__":
    args = sys.argv[sys.argv.index("--") + 1:] if "--" in sys.argv else []
    out = Path(args[0]) if args else Path("/tmp/absol-hold")
    out.mkdir(parents=True, exist_ok=True)
    p = make_hold()
    floors = [lowest(p, frame)[0] for frame in range(113)]
    print(f"Hold floor range: {min(floors):.4f}..{max(floors):.4f} blocks")
    p.stage(eye=VIEWS["side"][0], look=VIEWS["side"][1], width=360, height=360)
    p.scene.cycles.samples = 8
    for label, frame in (("before", 0), ("half", 20), ("full", 40), ("later", 86)):
        p.shoot(frame, str(out / f"absol_side_{label}.png"))
    p.stage(eye=VIEWS["behind"][0], look=VIEWS["behind"][1], width=360, height=360)
    p.scene.cycles.samples = 8
    p.shoot(40, str(out / "absol_behind_full.png"))

    r = make_release()
    release_floors = [lowest(r, frame)[0] for frame in range(8)]
    print(f"Release floor range: {min(release_floors):.4f}..{max(release_floors):.4f} blocks")
    r.stage(eye=VIEWS["side"][0], look=VIEWS["side"][1], width=360, height=360)
    r.scene.cycles.samples = 8
    r.shoot(3, str(out / "absol_side_release.png"))

    proof = Path(__file__).resolve().parents[2] / "docs/experiments/absol-hold/absol-hold.jpg"
    proof.parent.mkdir(parents=True, exist_ok=True)
    subprocess.run([
        "montage", "-label", "%t",
        str(out / "absol_side_before.png"), str(out / "absol_side_half.png"),
        str(out / "absol_side_full.png"), str(out / "absol_side_release.png"),
        str(out / "absol_behind_full.png"), "-geometry", "360x360+4+4",
        "-tile", "5x", "-quality", "86", str(proof),
    ], check=True)
