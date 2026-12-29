"""Eevee crouches, banks three times, springs back and lifts its chin."""
from pathlib import Path
import sys
from pokemon import Pokemon, FPS
from charge_rig import fold, hold, release, lowest

ROOT = Path(__file__).resolve().parents[2]
FILE = ROOT / "src/main/resources/assets/companions/bedrock/animations/companions_eevee.animation.json"
NAME = "animation.companions_eevee."


def make():
    return fold(Pokemon(ROOT / "local/cobblemon.jar", "0133_eevee", model="eevee_male"))


def ready():
    turns = {
        "body": ((-9, 0, 0), 0, (1, 0, 0)),
        "head": ((12, 0, -7), .08, (2, 0, 2)),
        "tail1": ((-24, 0, 18), .12, (4, 0, 8)),
        "tail2": ((-14, 0, 8), .25, (4, 0, 9)),
    }
    plants = []
    for side, sign in (("left", 1), ("right", -1)):
        turns["ear_" + side] = ((32, 10 * sign, 0), .16, (4, sign, 0))
        plants.append(("frontpaw_" + side, ("front_leg_" + side, "elbow_" + side),
                       (0, .035, 0), True))
        plants.append(("backpaw_" + side, ("back_leg_" + side, "knee_" + side, "ankle_" + side),
                       (0, 0, 0), True))
    for clip in hold, release:
        clip(make(), turns, {"body": ((0, -.035, -.065), 0)}, plants).write(FILE, NAME + clip.__name__)


def attack():
    p = make()
    p.seconds = 41 / FPS

    def turn(bone, keys, lag=0):
        p.flow(bone, {0: (0, 0, 0), **{t / FPS: v for t, v in keys.items()}, p.seconds: (0, 0, 0)}, lag / FPS)

    # Foot plants match the corners in QuickAttackPath. The head anticipates each turn.
    turn("body", {6: (10, 0, 0), 8: (-9, 22, 14), 11: (9, -8, -13), 13: (-8, -29, -18),
                  16: (10, 9, 14), 18: (-10, 29, 18), 21: (13, -6, -14), 24: (-9, -13, -6),
                  27: (6, 0, 0), 29: (-18, 0, 0), 33: (12, 0, 0), 36: (-6, 0, 0), 39: (-5, 0, 0)})
    turn("head", {6: (-14, 14, -8), 10: (-6, -19, 10), 15: (-6, 19, -10), 20: (-7, -16, 8),
                  24: (2, 0, 0), 27: (9, 0, 0), 30: (-8, 0, 0), 33: (7, 0, 0),
                  36: (-21, 9, -7), 39: (-14, 7, -5)})
    for i in range(1, 5):
        turn(f"tail{i}", {6: (-11, -6, 0), 10: (12, -12, 0), 15: (8, 17, 0), 20: (12, -16, 0),
                          25: (15, 6, 0), 28: (-10, 0, 0), 33: (8, 0, 0), 36: (9, 12, 0),
                          38: (6, -9, 0)}, i * .45)
    for side, sign in (("left", 1), ("right", -1)):
        turn("ear_" + side, {6: (-14, 0, sign * 8), 9: (-51, 0, sign * 10), 12: (-25, 0, 0),
                             17: (-45, 0, 0), 22: (-31, 0, 0), 26: (-57, 0, 0), 29: (12, 0, 0),
                             33: (-25, 0, 0), 36: (8, 0, -sign * 12), 39: (0, 0, -sign * 8)}, .4 * sign)
        for bone, reach, tuck in (("front_leg_", -48, 26), ("back_leg_", 44, -27),
                                  ("elbow_", 10, -35), ("knee_", -8, 25)):
            stride = {t: (reach, 0, 0) for t in (8, 13, 18, 25)}
            stride.update({t: (tuck, 0, 0) for t in (6, 10, 15, 20, 29)})
            stride.update({t: (0, 0, 0) for t in (11, 16, 21, 27, 33)})
            turn(bone + side, stride, .25 * sign)

    # Lift only enough to keep the lowest paw above the ground through each bank.
    ground = lowest(p, 0)[0]
    lifts = [ground - lowest(p, f)[0] for f in range(42)]
    for f, lift in enumerate(lifts):
        p.key("body", f / FPS, move=(0, lift * 16, 0))
    p.write(FILE, NAME + "quickattack")
    return p


if __name__ == "__main__":
    ready()
    actor = attack()
    if len(sys.argv) > 1:
        actor.stage(eye=(-3.2, 1.3, 1.3), look=(0, 0, .53), width=240, height=200)
        actor.scene.cycles.samples = 3
        for frame in (0, 6, 8, 11, 13, 18, 25, 27, 29, 33, 36, 39):
            actor.shoot(frame, str(Path(sys.argv[1]) / f"eevee{frame:02}.png"))
