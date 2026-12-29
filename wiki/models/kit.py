"""Bevelled blocks, small creatures and scenery for the wiki's 3D scenes. Every design here is original.

Names tell the page how to move an object: flame_, bob_, fly_, sway_, spin_, drop_ and blink_ (see Scene.astro).
"""
import math
import random

import bpy
from mathutils import Matrix, Vector

rng = random.Random(7)


def reset():
    bpy.ops.wm.read_factory_settings(use_empty=True)
    rng.seed(7)
    scene = bpy.context.scene
    scene.render.engine = "CYCLES"
    scene.cycles.samples = 24
    world = bpy.data.worlds.new("w")
    scene.world = world
    for name in ("toy", "glow", "water"):
        mat = bpy.data.materials.new(name)
        mat.use_nodes = True
        tree = mat.node_tree
        attr = tree.nodes.new("ShaderNodeVertexColor")
        attr.layer_name = "Col"
        tree.links.new(attr.outputs[0], tree.nodes["Principled BSDF"].inputs["Base Color"])


def linear(hex_, vary=0.0):
    v = [int(hex_[i : i + 2], 16) / 255 for i in (1, 3, 5)]
    k = 1 + rng.uniform(-vary, vary)
    v = [min(1, max(0, c * k)) for c in v]
    return [c / 12.92 if c <= 0.04045 else ((c + 0.055) / 1.055) ** 2.4 for c in v] + [1]


class Part:
    """Collects boxes into one object, so that a page draws few of them."""

    def __init__(self, name, at=(0, 0, 0), mat="toy", turn=0.0):
        self.name, self.at, self.mat, self.turn, self.objs = name, Vector(at), mat, turn, []

    def box(self, at, size, color, rot=(0, 0, 0), bevel=0.04, vary=0.04, taper=None):
        sx, sy, sz = size if isinstance(size, (tuple, list)) else (size,) * 3
        bpy.ops.mesh.primitive_cube_add(size=1)
        ob = bpy.context.object
        for v in ob.data.vertices:
            v.co = Vector((v.co.x * sx, v.co.y * sy, v.co.z * sz))
            if taper is not None and v.co.z > 0:
                v.co.x *= taper
                v.co.y *= taper
        ob.location, ob.rotation_euler = at, [math.radians(a) for a in rot]
        if bevel:
            mod = ob.modifiers.new("b", "BEVEL")
            mod.width, mod.segments, mod.harden_normals = min(bevel, min(sx, sy, sz) * 0.45), 2, True
            for f in ob.data.polygons:
                f.use_smooth = True
            bpy.ops.object.modifier_apply(modifier="b")
        layer = ob.data.color_attributes.new("Col", "FLOAT_COLOR", "CORNER")
        c = linear(color, vary)
        for d in layer.data:
            d.color = c
        self.objs.append(ob)
        return self

    def done(self):
        bpy.ops.object.select_all(action="DESELECT")
        for o in self.objs:
            o.select_set(True)
        bpy.context.view_layer.objects.active = self.objs[0]
        if len(self.objs) > 1:
            bpy.ops.object.join()
        bpy.ops.object.transform_apply(location=True, rotation=True, scale=True)
        ob = bpy.context.object
        ob.name = ob.data.name = self.name
        ob.data.materials.clear()
        ob.data.materials.append(bpy.data.materials[self.mat])
        ob.location, ob.rotation_euler = self.at, (0, 0, math.radians(self.turn))
        bpy.context.view_layer.update()
        return ob


# --- ground -------------------------------------------------------------------------------------------------------
GRASS, DIRT, STONE = ("#7cc45a", "#74bb54", "#86cc62"), ("#8a5a3b", "#7f5236", "#936242"), ("#8b93a3", "#7d8595", "#99a1b0")


def island(radius=4, holes=(), paint=None, depth=3, squash=1.0):
    """A floating piece of land. `paint` maps a (x, y) cell to a top colour; `holes` cells start one block lower."""
    p, paint = Part("land"), paint or {}

    def inside(x, y, r):
        return (x * x + (y / squash) ** 2) ** 0.5 <= r + 0.25

    size = radius + 1
    for level in range(depth + 1):
        r = radius - level * 0.95 - (0.5 if level > 1 else 0)
        for x in range(-size, size + 1):
            for y in range(-size, size + 1):
                if not inside(x, y, r):
                    continue
                edge = not all(inside(x + a, y + b, r) for a, b in ((1, 0), (-1, 0), (0, 1), (0, -1)))
                under = not inside(x, y, r - 1.5) or level == depth
                if level == 0 and (x, y) not in holes:
                    p.box((x, y, -0.15), (1, 1, 0.3), paint.get((x, y)) or rng.choice(GRASS), bevel=0.05)
                    if edge or any((x + a, y + b) in holes for a, b in ((1, 0), (-1, 0), (0, 1), (0, -1))):
                        p.box((x, y, -0.65), (0.98, 0.98, 0.7), rng.choice(DIRT))
                elif level and (edge or under or (x, y) in holes):
                    if level > 1 and rng.random() < 0.15:
                        continue
                    p.box((x, y, -0.5 - level), 0.98, rng.choice(DIRT if level == 1 else STONE))
    return p.done()


def tree(at, height=2, leaves=("#4f9c4a", "#5aaa52", "#468f43"), name="bob"):
    t = Part("trunk", at)
    for i in range(height):
        t.box((0, 0, i * 0.8 + 0.4), (0.5, 0.5, 0.8), "#7a5136")
    t.done()
    top = Part("sway_leaves", (at[0], at[1], at[2] + height * 0.8))
    for x, y, z, s in ((0, 0, 0.45, 1.7), (0.55, 0.3, 0.9, 1.05), (-0.55, -0.25, 0.95, 1.1), (0, 0.05, 1.45, 1.05), (-0.5, 0.6, 0.35, 0.8), (0.6, -0.6, 0.3, 0.8)):
        top.box((x, y, z), s, rng.choice(leaves), bevel=0.1)
    top.done()


def flower(p, x, y, color):
    p.box((x, y, 0.13), (0.06, 0.06, 0.26), "#4f9c4a", bevel=0)
    p.box((x, y, 0.3), 0.17, color, bevel=0.04)


def grass_tufts(p, cells):
    for x, y in cells:
        for _ in range(3):
            h = rng.uniform(0.16, 0.34)
            p.box((x + rng.uniform(-0.3, 0.3), y + rng.uniform(-0.3, 0.3), h / 2), (0.08, 0.08, h), "#5fae48", rot=(rng.uniform(-12, 12), rng.uniform(-12, 12), 0), bevel=0)


def flames(at, scale=1.0, n=5, spread=0.22, name="flame"):
    colors = ("#ff7a1f", "#ff9a2e", "#ffc145", "#ffe58a", "#ff6a1a")
    for i in range(n):
        a = i * 2.4
        r = spread * scale * (0 if i == 0 else 1)
        h = scale * (0.75 if i == 0 else rng.uniform(0.35, 0.55))
        w = scale * (0.3 if i == 0 else 0.22)
        Part(f"{name}_{i}", (at[0] + r * math.cos(a), at[1] + r * math.sin(a), at[2]), "glow", turn=rng.uniform(0, 80)).box(
            (0, 0, h / 2), (w, w, h), colors[(i + 2) % 5], bevel=0.03, vary=0, taper=0.35
        ).done()


def campfire(at):
    p = Part("campfire", at)
    for a in range(0, 360, 45):
        r = math.radians(a)
        p.box((0.55 * math.cos(r), 0.55 * math.sin(r), 0.1), (0.3, 0.3, 0.24), rng.choice(STONE), rot=(0, 0, a + rng.uniform(-15, 15)), bevel=0.07)
    for a in (20, 80, 140):
        p.box((0, 0, 0.16), (0.85, 0.15, 0.15), "#6b4530", rot=(0, 0, a))
    p.done()
    flames((at[0], at[1], at[2] + 0.18))


# --- creatures ----------------------------------------------------------------------------------------------------
def eyes(p, x, y, z, s=0.17, gap=0.27, color="#1d2433"):
    for side in (-1, 1):
        p.box((x, y + side * gap, z), (0.05, s * 0.8, s * 1.25), color, bevel=0.02, vary=0)
        p.box((x + 0.02, y + side * gap - 0.03, z + s * 0.32), (0.035, s * 0.34, s * 0.34), "#ffffff", bevel=0, vary=0)


def ember(at, turn=0, fire=False):
    """A stubby horned beast with a burning tail. Faces +X."""
    p = Part("bob_ember", at, turn=turn)
    o, d, c = "#ef6b32", "#c94a22", "#ffe0b0"
    for x in (-0.3, 0.28):
        for y in (-0.25, 0.25):
            p.box((x, y, 0.13), (0.24, 0.24, 0.28), d, bevel=0.06)
    p.box((-0.02, 0, 0.5), (0.98, 0.74, 0.58), o, bevel=0.14)
    p.box((0.06, 0, 0.3), (0.75, 0.55, 0.24), c, bevel=0.08)
    p.box((0.52, 0, 0.98), (0.78, 0.9, 0.72), o, bevel=0.16)
    p.box((0.9, 0, 0.8), (0.24, 0.5, 0.3), c, bevel=0.08)
    p.box((1.02, 0, 0.9), (0.05, 0.13, 0.08), "#5a2a1c", bevel=0.02)
    eyes(p, 0.9, 0, 1.08, gap=0.29)
    for s in (-1, 1):
        p.box((0.38, s * 0.36, 1.45), (0.2, 0.17, 0.34), "#ffd166", rot=(s * -14, -16, 0), taper=0.45)
        p.box((0.45, s * 0.47, 0.98), (0.3, 0.08, 0.2), d, bevel=0.03)
    for i, x in enumerate((-0.32, -0.08, 0.14)):
        p.box((x, 0, 0.84 + i * 0.03), (0.17, 0.15, 0.2), "#ffb347", taper=0.5)
    p.box((-0.58, 0, 0.62), (0.36, 0.22, 0.22), o, rot=(0, 35, 0), bevel=0.07)
    p.box((-0.78, 0, 0.84), (0.22, 0.2, 0.32), d, rot=(0, 10, 0), bevel=0.06)
    p.done()
    r = math.radians(turn)
    flames((at[0] - 0.8 * math.cos(r), at[1] - 0.8 * math.sin(r), at[2] + 0.98), 0.6, 4, 0.16, name="flame_tail")


def tide(at, turn=0, name="bob_tide"):
    """A river creature with coral gills. Faces +X."""
    p = Part(name, at, turn=turn)
    b, d, c, g = "#4fb8c9", "#2f8ba3", "#d8f6f0", "#ff8f8a"
    for x in (-0.28, 0.26):
        for y in (-0.27, 0.27):
            p.box((x, y, 0.1), (0.26, 0.24, 0.22), d, bevel=0.06)
    p.box((0, 0, 0.42), (0.95, 0.7, 0.52), b, bevel=0.15)
    p.box((0.08, 0, 0.24), (0.76, 0.52, 0.22), c, bevel=0.08)
    p.box((0.5, 0, 0.86), (0.72, 0.98, 0.66), b, bevel=0.17)
    p.box((0.83, 0, 0.72), (0.14, 0.66, 0.28), c, bevel=0.06)
    eyes(p, 0.87, 0, 0.95, gap=0.33)
    for s in (-1, 1):
        for i, (z, a) in enumerate(((1.12, 32), (0.92, 4), (0.72, -24))):
            p.box((0.3, s * 0.64, z), (0.13, 0.36, 0.13), g, rot=(s * a, 0, s * 20), bevel=0.05)
    p.box((-0.62, 0, 0.44), (0.5, 0.2, 0.3), b, bevel=0.08)
    p.box((-0.95, 0, 0.52), (0.36, 0.1, 0.56), d, rot=(0, -12, 0), bevel=0.05)
    p.box((-0.05, 0, 0.74), (0.6, 0.1, 0.2), d, bevel=0.04, taper=0.7)
    p.done()


def moss(at, turn=0):
    """A sturdy grazer with a garden on its back. Faces +X."""
    p = Part("bob_moss", at, turn=turn)
    w, d, g = "#e9d9b8", "#b9946a", ("#6bb655", "#5aa549", "#7cc45a")
    for x in (-0.32, 0.32):
        for y in (-0.27, 0.27):
            p.box((x, y, 0.15), (0.27, 0.26, 0.32), d, bevel=0.06)
    p.box((0, 0, 0.56), (1.1, 0.86, 0.62), w, bevel=0.15)
    for x in (-0.36, 0, 0.32):
        for y in (-0.24, 0.24):
            p.box((x, y, 0.9 + rng.uniform(0, 0.07)), (0.4, 0.46, 0.24), rng.choice(g), bevel=0.08)
    p.box((0.68, 0, 0.8), (0.56, 0.7, 0.58), w, bevel=0.14)
    p.box((0.96, 0, 0.7), (0.14, 0.42, 0.26), d, bevel=0.05)
    eyes(p, 0.95, 0, 0.92, gap=0.24, s=0.15)
    for s in (-1, 1):
        p.box((0.56, s * 0.46, 0.94), (0.26, 0.32, 0.1), g[0], rot=(s * 22, 0, 0), bevel=0.04)
        p.box((0.99, s * 0.17, 0.58), (0.09, 0.09, 0.2), "#fffaf0", bevel=0.03)
    p.box((-0.12, 0, 1.18), (0.08, 0.08, 0.4), "#4f9c4a", bevel=0)
    for a in range(0, 360, 72):
        r = math.radians(a)
        p.box((-0.12 + 0.15 * math.cos(r), 0.15 * math.sin(r), 1.42), (0.2, 0.15, 0.08), "#ff9fc0", rot=(0, 0, a), bevel=0.03)
    p.box((-0.12, 0, 1.45), 0.14, "#ffd166", bevel=0.04)
    p.done()


def gust(at, turn=0):
    """A small storm bird. Faces +X."""
    r = math.radians(turn)
    p = Part("fly_gust", at, turn=turn)
    n, y_ = "#34466f", "#ffd23f"
    p.box((0, 0, 0), (0.72, 0.5, 0.44), n, bevel=0.14)
    p.box((0.12, 0, -0.1), (0.5, 0.42, 0.28), "#f4efe0", bevel=0.09)
    p.box((0.42, 0, 0.26), (0.46, 0.5, 0.42), n, bevel=0.13)
    p.box((0.72, 0, 0.2), (0.24, 0.18, 0.13), y_, bevel=0.04, taper=0.8)
    eyes(p, 0.65, 0, 0.33, gap=0.17, s=0.12, color="#ffffff")
    for i in range(3):
        p.box((0.3 - i * 0.12, 0, 0.55 + i * 0.03), (0.09, 0.1, 0.24), y_, rot=(0, -35 - i * 12, 0), taper=0.5)
    p.box((-0.5, 0, 0.04), (0.42, 0.34, 0.08), y_, rot=(0, 14, 0), bevel=0.03)
    p.done()
    for s, name in ((1, "wingl_gust"), (-1, "wingr_gust")):
        w = Part(name, (0, 0, 0))
        w.box((0, s * 0.42, 0), (0.44, 0.6, 0.1), n, bevel=0.04)
        w.box((-0.06, s * 0.85, 0), (0.32, 0.4, 0.08), y_, bevel=0.03)
        ob = w.done()
        ob.parent = bpy.data.objects["fly_gust"]
        ob.location = (-0.02, s * 0.2, 0.12)


# --- export -------------------------------------------------------------------------------------------------------
def export(path):
    """Bake soft contact shadows into the colours and write the .glb."""
    meshes = [o for o in bpy.context.scene.objects if o.type == "MESH"]
    bpy.context.scene.world.light_settings.distance = 1.6
    solid = [o for o in meshes if o.data.materials[0].name == "toy"]
    for o in meshes:
        o.hide_render = o not in solid
    for o in solid:
        ao = o.data.color_attributes.new("AO", "FLOAT_COLOR", "CORNER")
        o.data.color_attributes.active_color = ao
        bpy.ops.object.select_all(action="DESELECT")
        o.select_set(True)
        bpy.context.view_layer.objects.active = o
        bpy.ops.object.bake(type="AO", target="VERTEX_COLORS")
        col = o.data.color_attributes["Col"]
        for c, a in zip(col.data, o.data.color_attributes["AO"].data):
            k = 0.35 + 0.65 * min(1, a.color[0] * 1.15)
            c.color = [c.color[0] * k, c.color[1] * k * (0.98 + 0.02 * k), c.color[2] * (k * 0.9 + 0.1), 1]
        o.data.color_attributes.remove(o.data.color_attributes["AO"])
    for o in meshes:
        o.data.color_attributes.active_color = o.data.color_attributes["Col"]
        o.data.color_attributes.render_color_index = 0
        for uv in list(o.data.uv_layers):
            o.data.uv_layers.remove(uv)
    from environment import animate_props
    animated = animate_props()
    bpy.ops.export_scene.gltf(
        filepath=path, export_format="GLB", export_animations=animated,
        export_animation_mode="SCENE", export_frame_range=True, export_force_sampling=True,
        export_vertex_color="MATERIAL", export_yup=True,
    )
