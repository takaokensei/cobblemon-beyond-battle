"""Build the wiki's 3D scenes: python build.py OUT_DIR [scene ...]. Needs bpy 5.x."""
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from kit import *  # noqa: F403


def grove():
    # Sheltered evergreen on the ridge and a spreading crown over the water.
    for x, y, pine in [(-2.6, 2, True), (2.25, .35, False)]:
        trunk = Part("trunk", (x, y, 0))
        trunk.box((0, 0, 1.2), (.46, .46, 2.4), "#714733", taper=.68)
        for i in range(5):
            a = i * math.tau / 5
            trunk.box((.32*math.cos(a), .32*math.sin(a), .12), (.72, .21, .24),
                      "#624631", rot=(0, 18, i*72), taper=.72)
        trunk.done()
        crown = Part("sway_leaves", (x, y, 2.4))
        if pine:
            for i, width in enumerate([2.52, 2.15, 1.7, 1.24, .72]):
                z = -.65 + i*.61
                for angle in (0, 90):
                    crown.box((0, 0, z), (width, width*.61, .86),
                              ["#1b624c", "#247b59", "#319460", "#53ac61", "#8cc768"][i],
                              rot=(0, 0, angle), taper=.63)
        else:
            for i in range(12):
                a = i * 2.4
                r = 1.02 - .074*i
                crown.box((r*math.cos(a), r*math.sin(a), i*.146),
                          (1.12, .98, .9), ["#327951", "#519b4c", "#80b94c", "#bbd55a"][i//3],
                          bevel=.075)
        crown.done()
    p = Part("undergrowth")
    for x, y in [(-3, 1), (-3, -1), (-2, -3), (-1, 3), (2, 2), (3, 1), (1, -3)]:
        for i in range(5):
            h = rng.uniform(.18, .59)
            p.box((x+rng.uniform(-.4,.4), y+rng.uniform(-.4,.4), h/2),
                  (.13,.16,h), rng.choice(["#548d41","#85b548","#267855"]),
                  rot=(0,rng.uniform(-28,28),0), bevel=0, taper=.45)
        p.box((x, y, .09), (.43,.34,.28), "#818a80", rot=(0,0,28), bevel=.06)
    for x, y in [(-2,-3), (-1,-4), (1,-4), (-3,-2)]:
        for i in range(3):
            h = rng.uniform(.35,1.05)
            p.box((x+.23*i-.22,y-.5,-h/2), (.18,.08,h), "#468349", bevel=0)
    p.done()


def home():
    pond = {(2, -2), (3, -2), (2, -1), (3, -1), (2, -3), (4, -2)}
    path = {(x, 0): "#d9b97c" for x in range(-1, 2)}
    # Broad patches follow the bank rather than alternating grid cells.
    for x in range(-4, 5):
        for y in range(-4, 5):
            if (x, y) not in path:
                path[x, y] = rng.choice(("#599c51", "#639e48", "#669e45") if y > 0 or x < -2
                                        else ("#85bb52", "#8bc55c", "#76b557"))
    island(4, holes=pond, paint=path, depth=3)
    bank = Part("bank")
    for x, y in [(-3, 1), (-3, -1), (-2, -2), (-1, -3), (1, -3), (3, 1), (0, 3), (-1, 2)]:
        bank.box((x, y, .024), (.94, .87, .11), path[x,y], bevel=.045, taper=.88)
        for i in range(5):
            bank.box((x+rng.uniform(-.35,.35),y+rng.uniform(-.32,.32),.1),
                     (.12,.11,rng.uniform(.06,.22)),rng.choice(("#8cbb46","#478541","#8e9987")),
                     bevel=.02, taper=.7)
    for x, y in [(-2,-2),(-1,-3),(1,-2),(2,0)]:
        bank.box((x,y,-1.21),(.8,.82,1.04),"#76533d",taper=1.32)
    bank.done()
    w = Part("ripple_pond", mat="water")
    for x, y in pond:
        w.box((x, y, -0.32), (1, 1, 0.28), "#409bcc" if x>2 else "#67e4d6", bevel=0, vary=0.02)
    w.done()
    grove()
    # An overhanging bough and a sheltered landing at the edge of the pond.
    branch = Part("sway_bough", (2.25, .35, 2.45))
    branch.box((-.24, -.68, .04), (.18, 1.42, .17), "#795233", rot=(0, 0, -18))
    branch.box((-.46, -1.23, .12), (.84, .85, .68), "#89bb44", bevel=.09)
    branch.box((-.73, -1.43, .32), (.48, .5, .45), "#bfd451", bevel=.06)
    branch.done()
    reeds = Part("reeds")
    for i in range(6):
        h = .45 + .12 * (i % 3)
        reeds.box((2.07 + .065*i, -3.36, h/2-.24), (.07, .14, h), "#689e40", bevel=0)
    reeds.done()
    campfire((0, -2.4, 0))
    ember((-1.54, -0.65, 0), -36)
    tide((3.16, -1.52, -0.21), 136)
    moss((1.15, 1.25, 0), -60)
    gust((-0.6, 0.6, 3.9), -20)
    p = Part("plants")
    for x, y, c in ((-3.2, -0.6, "#ff9fc0"), (-3, -1.4, "#ffd166"), (-1.8, -2.6, "#ffffff"), (3, 1.6, "#ff8f8a"), (2.6, 2.4, "#ffd166"), (-3.5, 0.6, "#c9a7ff")):
        flower(p, x, y, c)
    grass_tufts(p, ((-2, -2), (-3, 0), (3, 1), (-1, 2), (1, -3), (-2, -3), (2, 2), (-1, 3)))
    p.done()


def ring(at, r, color, name="spin_ring", n=16, mat="glow"):
    p = Part(name, at, mat)
    for i in range(n):
        a = 2 * math.pi * i / n
        p.box((r * math.cos(a), r * math.sin(a), 0), (0.12, 0.3 * r / 1.2, 0.07), color, rot=(0, 0, math.degrees(a)), bevel=0, vary=0)
    p.done()


def ore(p, x, y, color, h=1.0):
    p.box((x, y, h / 2), (0.96, 0.96, h), rng.choice(STONE), bevel=0.06)
    for dx, dy, z, sx, sy in ((0.48, 0.15, 0.62, 0.05, 0.24), (0.48, -0.22, 0.32, 0.05, 0.2), (0.1, -0.48, 0.65, 0.24, 0.05), (-0.24, -0.48, 0.34, 0.2, 0.05), (0.12, 0.1, 1, 0.24, 0.24)):
        p.box((x + dx, y + dy, z * h), (sx, sy, 0.2 if z < 1 else 0.05), color, bevel=0.015)


def moves():
    island(3)
    ember((-1.7, 0, 0), 0)
    for i in range(7):
        x, w = -0.35 + i * 0.36, 0.16 + i * 0.055
        Part(f"flame_jet_{i + 1}", (x, 0.04 * (-1) ** i, 0.78 - i * 0.06), "glow", turn=i * 25).box((0, 0, 0), w * 1.5, ("#fff0a8", "#ffd34d", "#ffb02e", "#ff8a1f")[min(3, i // 2)], bevel=0.03, vary=0).done()
    anchor = bpy.data.objects.new("target_flame", None)
    bpy.context.collection.objects.link(anchor)
    anchor.location = (2.1, 0, 0.14)
    ring((2.1, 0, 0.05), 0.85, "#ffb347")
    flames((2.1, 0, 0.02), 1.3, 6, 0.4, name="flame_impact")
    p = Part("rocks")
    p.box((0.3, 2.1, 0.35), (0.9, 0.8, 0.7), STONE[0], rot=(0, 0, 20), bevel=0.12)
    p.box((-0.4, 2.4, 0.2), 0.45, STONE[2], rot=(0, 0, 50), bevel=0.08)
    grass_tufts(p, ((-2, 1), (-1, -2), (1, -2), (2, 2), (-2, -1)))
    flower(p, -1.2, -1.7, "#ffd166")
    flower(p, 1.3, 1.8, "#ff9fc0")
    p.done()


def species():
    p = Part("stands")
    for y, h, c in ((-1.9, 0.5, "#4fb8c9"), (0, 0.9, "#ef6b32"), (1.9, 0.35, "#6bb655")):
        p.box((0, y, h / 2), (1.8, 1.7, h), "#e8edf2", bevel=0.09, vary=0)
        p.box((0.9, y, h / 2), (0.06, 1.3, h * 0.45), c, bevel=0.02)
    p.box((0, 0, -0.15), (3, 6.4, 0.3), "#3d5170", bevel=0.1)
    p.done()
    tide((0, -1.9, 0.5), 12)
    ember((0, 0, 0.9), 0)
    moss((0, 1.9, 0.35), -12)


def field_work():
    island(3, paint={(1, 1): "#b9a58a", (2, 1): "#b9a58a", (2, 0): "#b9a58a", (1, 2): "#b9a58a"})
    p = Part("quarry")
    ore(p, 2, 1, "#5fe3dc")
    ore(p, 1, 2, "#ff9d5c")
    ore(p, 2, 0, "#ffd84d", 0.8)
    p.box((1.05, 1.1, 0.42), (0.8, 0.8, 0.84), "#6d7585", bevel=0.07)
    p.box((1.05, 0.68, 0.36), (0.5, 0.06, 0.4), "#2a1c1a", bevel=0.02)
    for i, (x, y, z) in enumerate(((-2, -1.5, 0.18), (-2, -1.12, 0.18), (-2, -1.3, 0.5))):
        p.box((x, y, z), (1.3, 0.34, 0.34), "#7a5136", bevel=0.05)
        for s in (-1, 1):
            p.box((x + s * 0.65, y, z), (0.03, 0.24, 0.24), "#d9b382", bevel=0)
    p.box((-0.7, -2, 0.2), (0.62, 0.62, 0.4), "#7a5136", bevel=0.05)
    p.box((-0.7, -2, 0.41), (0.5, 0.5, 0.03), "#d9b382", bevel=0)
    grass_tufts(p, ((-2, 0), (0, -2), (-1, 1)))
    p.done()
    flames((1.05, 0.62, 0.22), 0.5, 4, 0.1)
    tree((-1.7, 1.6, 0), 2)
    ember((0.1, 0.1, 0), -35)


def farm_team():
    soil = {(x, y): "#6b4a33" if (x + y) % 2 else "#74513a" for x in range(-1, 3) for y in range(-1, 2)}
    island(3, holes={(0, 0)}, paint=soil)
    w = Part("ripple_water", mat="water")
    w.box((0, 0, -0.32), (1, 1, 0.28), "#409bcc" if x>2 else "#67e4d6", bevel=0)
    w.done()
    for n, (x, y) in enumerate(c for c in soil if c != (0, 0)):
        p = Part(f"sway_wheat_{n}", (x, y, 0))
        ripe = x > -1
        for i in range(5):
            h = rng.uniform(0.55, 0.75) if ripe else rng.uniform(0.25, 0.35)
            a, b = rng.uniform(-0.32, 0.32), rng.uniform(-0.32, 0.32)
            p.box((a, b, h / 2), (0.06, 0.06, h), "#d8b148" if ripe else "#6dbb4f", bevel=0)
            if ripe:
                p.box((a, b, h), (0.13, 0.13, 0.26), "#f2cc5a", bevel=0.03)
        p.done()
    tide((-1.9, -0.9, 0), 15)
    moss((0.4, 2.35, 0), -90)
    p = Part("crate", (1.6, -2.1, 0), turn=12)
    p.box((0, 0, 0.32), (0.9, 0.7, 0.64), "#a9784d", bevel=0.05)
    for z in (0.12, 0.52):
        p.box((0, 0, z), (0.96, 0.76, 0.1), "#83583a", bevel=0.02)
    for i in range(5):
        p.box((-0.28 + i * 0.14, rng.uniform(-0.15, 0.15), 0.74), (0.12, 0.12, 0.3), "#f2cc5a", rot=(rng.uniform(-25, 25), 0, 0), bevel=0.03)
    p.done()


def life():
    island(3)
    p = Part("camera", (2.2, -0.2, 0), turn=180)
    for a in (0, 120, 240):
        r = math.radians(a)
        p.box((0.3 * math.cos(r), 0.3 * math.sin(r), 0.55), (0.09, 0.09, 1.2), "#6b4530", rot=(-28 * math.sin(r), 28 * math.cos(r), 0), bevel=0.02)
    p.box((0, 0, 1.4), (0.5, 0.86, 0.6), "#34466f", bevel=0.07)
    p.box((0.3, 0, 1.4), (0.24, 0.42, 0.42), "#e8edf2", bevel=0.06)
    p.box((0.43, 0, 1.4), (0.06, 0.28, 0.28), "#1d2433", bevel=0.03)
    p.box((0, 0.2, 1.76), (0.3, 0.26, 0.16), "#ffd23f", bevel=0.04)
    p.done()
    ember((-0.9, -0.1, 0), 0)
    tide((-1.2, -1.6, 0), 24)
    moss((-1.4, 1.5, 0), -22)
    for i, (y, z, c) in enumerate(((-0.1, 2.25, "#ff6f91"), (1.5, 2.15, "#ff9fc0"))):
        h = Part(f"hover_heart_{i}", (-0.8, y, z), "glow")
        for dy, dz, w, t in ((0, 0, 0.42, 0.16), (-0.13, 0.13, 0.16, 0.14), (0.13, 0.13, 0.16, 0.14), (0, -0.13, 0.26, 0.12), (0, -0.23, 0.12, 0.1)):
            h.box((0, dy, dz), (0.12, w, t), c, bevel=0, vary=0)
        h.done()
    p = Part("plants")
    for x, y, c in ((0.6, 1.9, "#ffd166"), (0.4, -2.1, "#ffffff"), (1.6, 1.6, "#c9a7ff")):
        flower(p, x, y, c)
    grass_tufts(p, ((1, 2), (0, -2), (2, 1), (-2, 0)))
    p.done()


def orders():
    """The order wheel, standing on its edge around a creature."""
    island(2)
    ember((0.1, 0, 0), 0)
    colors = ("#ffb347", "#4fb8c9", "#6bb655", "#ff8f8a", "#c9a7ff", "#ffd23f", "#7bb6ff", "#8fdcc8")
    for i, c in enumerate(colors):
        a = math.pi * 2 * i / 8 + math.pi / 8
        p = Part(f"hover_slot_{i}", (-0.6, 1.7 * math.cos(a), 2.2 + 1.7 * math.sin(a)))
        p.box((0, 0, 0), (0.24, 0.92, 0.92), "#22324d", bevel=0.12, vary=0)
        p.box((0.13, 0, 0), (0.08, 0.46, 0.46), c, rot=(0, 0, 0) if i % 2 else (45, 0, 0), bevel=0.05, vary=0)
        p.done()


def install():
    """A chest that opens with the mod inside."""
    island(2)
    p = Part("chest", (0, 0, 0))
    p.box((0, 0, 0.42), (1.3, 1.7, 0.84), "#a9784d", bevel=0.07)
    p.box((0, 0, 0.84), (1.06, 1.46, 0.04), "#3a271c", bevel=0)
    for y in (-0.62, 0.62):
        p.box((0, y, 0.42), (1.36, 0.16, 0.9), "#6b4530", bevel=0.03)
    p.box((-0.72, 0, 1.3), (0.3, 1.7, 1.1), "#b98658", rot=(0, -14, 0), bevel=0.07)
    p.box((0.67, 0, 0.66), (0.12, 0.3, 0.34), "#ffd23f", bevel=0.04)
    p.done()
    p = Part("hover_gift", (0.05, 0, 1.65))
    p.box((0, 0, 0), 0.72, "#4fb8c9", rot=(0, 0, 30), bevel=0.1)
    p.box((0, 0, 0), (0.76, 0.2, 0.76), "#d8f6f0", rot=(0, 0, 30), bevel=0.04)
    p.box((0, 0, 0), (0.2, 0.76, 0.76), "#d8f6f0", rot=(0, 0, 30), bevel=0.04)
    p.done()
    ring((0.05, 0, 0.95), 0.5, "#ffe58a", n=10)
    tide((0.6, -1.75, 0), 40)


def voice():
    island(2)
    p = Part("microphone", (0.9, 0.55, 0), turn=200)
    p.box((0, 0, 0.08), (0.9, 0.9, 0.16), "#34466f", bevel=0.06)
    p.box((0, 0, 0.65), (0.12, 0.12, 1.1), "#99a1b0", bevel=0.03)
    p.box((0.05, 0, 1.4), (0.42, 0.42, 0.5), "#22324d", rot=(0, 18, 0), bevel=0.09)
    p.box((0.14, 0, 1.75), (0.54, 0.54, 0.46), "#c4ccd8", rot=(0, 18, 0), bevel=0.16)
    p.box((0.09, 0, 1.55), (0.56, 0.56, 0.08), "#ffd23f", rot=(0, 18, 0), bevel=0.03)
    p.done()
    moss((-0.8, -0.3, 0), 20)
    for i, h in enumerate((0.3, 0.62, 0.95, 0.55, 0.28)):
        Part(f"flame_sound_{i + 1}", (-1.3 + i * 0.32, -0.3, 1.95), "glow").box((0, 0, h / 2), (0.14, 0.14, h), "#8ff0dc", bevel=0.03, vary=0).done()


def commands():
    island(2)
    p = Part("board", (-0.5, 0.35, 0), turn=0)
    for y in (-0.9, 0.9):
        p.box((0, y, 0.6), (0.2, 0.2, 1.2), "#6b4530", bevel=0.03)
    p.box((0, 0, 1.6), (0.24, 2.5, 1.7), "#1d2740", bevel=0.1, vary=0)
    p.box((0.1, 0, 2.3), (0.1, 2.3, 0.2), "#4fb8c9", bevel=0.03)
    p.done()
    g = Part("text", (-0.5, 0.35, 0), "glow")
    for z, parts in ((1.95, ((-0.95, 0.16, "#ffd23f"), (-0.35, 0.8, "#8ff0dc"))), (1.62, ((-0.75, 0.55, "#f4efe0"), (0.1, 0.8, "#ff9d5c"))), (1.29, ((-0.6, 0.85, "#8ff0dc"),))):
        for y, w, c in parts:
            g.box((0.15, y, z), (0.03, w, 0.12), c, bevel=0, vary=0)
    g.done()
    Part("blink_cursor", (-0.33, 0.35 + 0.05, 1.29), "glow").box((0, 0, 0), (0.03, 0.12, 0.17), "#ffffff", bevel=0, vary=0).done()
    ember((0.75, -1.1, 0), 20)


def servers():
    """Three small islands joined by bridges."""
    p = Part("land")
    spots = ((0, 0, 0), (2.9, 1.4, -0.5), (1.2, -2.9, -0.3))
    for cx, cy, cz in spots:
        for x in range(-1, 2):
            for y in range(-1, 2):
                if abs(x) + abs(y) == 2 and rng.random() < 0.4:
                    continue
                p.box((cx + x * 0.9, cy + y * 0.9, cz - 0.15), (0.9, 0.9, 0.3), rng.choice(GRASS), bevel=0.05)
                p.box((cx + x * 0.9, cy + y * 0.9, cz - 0.6), (0.88, 0.88, 0.6), rng.choice(DIRT))
                if not (x and y):
                    p.box((cx + x * 0.75, cy + y * 0.75, cz - 1.25), (0.8, 0.8, 0.7), rng.choice(STONE), bevel=0.06)
    for (ax, ay, az), (bx, by, bz) in ((spots[0], spots[1]), (spots[0], spots[2])):
        turn = math.degrees(math.atan2(by - ay, bx - ax))
        for i in range(5):
            k = 0.4 + i * 0.05
            p.box((ax + (bx - ax) * k, ay + (by - ay) * k, az + (bz - az) * k + 0.02), (0.13, 0.6, 0.08), "#a9784d", rot=(0, 0, turn), bevel=0.02)
    p.done()
    ember((0, 0.1, 0), -30)
    tide((2.9, 1.4, -0.5), 200)
    moss((1.2, -2.9, -0.3), 80)


def data_packs():
    p = Part("table")
    p.box((0, 0, -0.12), (3.4, 4, 0.24), "#3d5170", bevel=0.1)
    p.done()
    for i, (x, y, z, c, t) in enumerate(((0.4, -0.95, 0.5, "#ef6b32", 8), (0.3, 0.95, 0.5, "#4fb8c9", -10), (-0.1, 0, 1.45, "#6bb655", 24))):
        p = Part(f"crate_{i}", (x, y, z), turn=t)
        p.box((0, 0, 0), 0.98, c, bevel=0.08)
        for a in (-0.42, 0.42):
            p.box((0, a, 0), (1.04, 0.2, 1.04), "#f4efe0", bevel=0.03)
        p.box((0.5, 0, 0), (0.06, 0.4, 0.4), "#f4efe0", rot=(45, 0, 0), bevel=0.02)
        p.done()
    p = Part("hover_block", (-0.1, 0, 2.7))
    p.box((0, 0, 0), 0.6, "#ffd23f", rot=(0, 0, 20), bevel=0.09)
    p.done()
    ring((-0.1, 0, 2.05), 0.55, "#ffe58a", n=10)


def help():
    island(2)
    p = Part("signpost", (-0.3, 0.3, 0))
    p.box((0, 0, 1.2), (0.22, 0.22, 2.4), "#6b4530", bevel=0.04)
    for z, turn, c in ((2.0, 14, "#d9b382"), (1.45, -18, "#c79c69")):
        p.box((0.12, 0, z), (0.12, 1.5, 0.42), c, rot=(0, 0, turn), bevel=0.05)
        p.box((0.2, 0, z), (0.03, 0.9, 0.08), "#6b4530", rot=(0, 0, turn), bevel=0)
    p.box((0, 0.75, 2.42), (0.14, 1.3, 0.12), "#6b4530", bevel=0.03)
    p.done()
    l = Part("lamp", (-0.3, 1.5, 0))
    l.box((0, 0, 2.17), (0.42, 0.42, 0.1), "#34466f", bevel=0.03)
    l.box((0, 0, 1.68), (0.42, 0.42, 0.1), "#34466f", bevel=0.03)
    l.done()
    flames((-0.3, 1.5, 1.74), 0.42, 1, 0)
    moss((0.9, -0.9, 0), 10)


def mascot():
    """Only for the logo of the site."""
    ember((0, 0, 0), 0)


SCENES = {f.__name__.replace("_", "-"): f for f in (home, moves, species, field_work, farm_team, life, orders, install, voice, commands, servers, data_packs, help, mascot)}

if __name__ == "__main__":
    out, names = os.path.abspath(sys.argv[1]), sys.argv[2:] or list(SCENES)
    for name in names:
        reset()
        SCENES[name]()
        export(f"{out}/{name}.glb")
        print("built", name, os.path.getsize(f"{out}/{name}.glb") // 1024, "KB", flush=True)
