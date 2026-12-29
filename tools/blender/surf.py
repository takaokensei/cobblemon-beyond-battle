"""Export additive Surf clips. Optional argument is a directory for side previews."""
import sys
from pathlib import Path
from pokemon import Pokemon

ROOT = Path(__file__).resolve().parents[2]
OUT = ROOT / "src/main/resources/assets/companions/bedrock/animations"


def surf(folder, generic=False):
    species = folder.split("_")[1]
    p = Pokemon(ROOT / "local/cobblemon.jar", folder)
    p.seconds = 2.0  # 8 ticks gathering, 20 riding, 12 sliding out

    def bank(bone, crouch, launch, carve, late=0):
        p.flow(bone, {0: (0, 0, 0), .31: crouch, .48: launch, .82: carve,
                      1.17: (carve[0], -carve[1], -carve[2]), 1.43: crouch,
                      1.67: tuple(v * .32 for v in launch), 2: (0, 0, 0)}, late)

    if generic:
        # The common body pivot lets even a wingless or limbless swimmer bank with the wave.
        bank("body", (9, 0, 0), (-13, 0, 0), (4, 9, 13))
        bank("head", (-6, 0, 0), (8, 0, 0), (-3, -7, -9), .05)
        bank("tail", (-14, 0, 0), (12, 0, 0), (5, 15, 0), .09)
        species = "surf"
    elif species == "lapras":
        bank("torso", (8, 0, 0), (-13, 0, 0), (-4, 6, 12))
        bank("neck2", (13, 0, 0), (-14, 0, 0), (9, -6, -7), .04)
        bank("neck3", (-9, 0, 0), (11, 0, 0), (4, -5, -6), .07)
        bank("head", (-10, 0, 0), (12, 0, 0), (-8, 5, 1), .09)
        bank("tail", (-14, 0, 0), (16, 0, 0), (-9, 18, 0), .08)
        bank("tail2", (-9, 0, 0), (11, 0, 0), (4, 13, 0), .14)
        for side, sign in (("left", -1), ("right", 1)):
            bank("leg_front_" + side, (9, 8*sign, 0), (-26, -19*sign, 25*sign), (-17, 0, 14), .04)
            bank("leg_back_" + side, (-8, 0, 0), (12, 0, 12*sign), (9, 0, 8), .07)
    else:
        bank("torso", (18, 0, 0), (-14, 0, 0), (9, 16, 11))
        bank("head", (-15, 0, 0), (12, 0, 0), (-8, -15, -8), .03)
        bank("tail_base", (-12, 0, 0), (16, 0, 0), (4, 17, 0), .07)
        for side, sign in (("left", -1), ("right", 1)):
            p.flow("arm_" + side, {0: (0, 0, 0), .3: (-18, 0, 8*sign),
                   .5: (-32, 0, 60*sign), .84: (-17, 12, 42*sign+18),
                   1.2: (-24, -12, 42*sign-18), 1.45: (-37, 0, 18*sign), 2: (0, 0, 0)}, .03)
            bank("leg_" + side, (-24, 8*sign, 0), (6, 0, 0), (-16, 4, 0))
            bank("knee_" + side, (32, 0, 0), (-4, 0, 0), (21, 0, 0))
    group = "companions_" + species
    p.write(OUT / (group + ".animation.json"), "animation." + group + ".surf")
    if len(sys.argv) > 1:
        p.stage(eye=(-6, 5, 3), look=(0, 0, 1.3), width=300, height=240)
        for frame in (0, 6, 10, 17, 24, 29):
            p.shoot(frame, str(Path(sys.argv[1]) / f"{species}-{frame:02}.png"))


if __name__ == "__main__":
    surf("0131_lapras")
    surf("0009_blastoise")
    surf("0131_lapras", generic=True)
