"""Loads a Cobblemon model into Blender, plays its idle pose, and writes a new clip back as a Bedrock animation.

The model, texture and idle clip are read from the Cobblemon jar on this machine. Nothing of it is saved in the
repository. Run it with Blender's Python (`pip install bpy`), or inside Blender.
"""
import ast, atexit, io, json, math, os, re, shutil, sys, tempfile, zipfile
import bpy
from mathutils import Matrix, Vector

FPS = 20
# Minecraft's model space (x right, y down, z back) to Blender (z up, the model faces +y).
WORLD = Matrix(((-1, 0, 0, 0), (0, 0, -1, 0), (0, -1, 0, 0), (0, 0, 0, 1)))

_FUNCS = {
    "sin": lambda a: math.sin(math.radians(a)),
    "cos": lambda a: math.cos(math.radians(a)),
    "abs": abs,
}


def _eval_node(node, t):
    if isinstance(node, ast.Expression):
        return _eval_node(node.body, t)
    if isinstance(node, ast.Constant) and isinstance(node.value, (int, float)):
        return float(node.value)
    if isinstance(node, ast.Name) and node.id == "T":
        return float(t)
    if isinstance(node, ast.UnaryOp):
        v = _eval_node(node.operand, t)
        if isinstance(node.op, ast.UAdd):
            return v
        if isinstance(node.op, ast.USub):
            return -v
    if isinstance(node, ast.BinOp):
        a, b = _eval_node(node.left, t), _eval_node(node.right, t)
        if isinstance(node.op, ast.Add):
            return a + b
        if isinstance(node.op, ast.Sub):
            return a - b
        if isinstance(node.op, ast.Mult):
            return a * b
        if isinstance(node.op, ast.Div):
            return a / b
    if (
        isinstance(node, ast.Call)
        and isinstance(node.func, ast.Attribute)
        and isinstance(node.func.value, ast.Name)
        and node.func.value.id == "math"
        and node.func.attr in _FUNCS
        and len(node.args) == 1
        and not node.keywords
    ):
        return float(_FUNCS[node.func.attr](_eval_node(node.args[0], t)))
    raise ValueError(f"Unsupported MoLang expression node: {type(node).__name__}")


def number(value, t):
    """A MoLang value at the time t, for the simple math that idle clips use."""
    if isinstance(value, (int, float)):
        return float(value)
    text = value.lower().replace("q.anim_time", "T").replace("query.anim_time", "T")
    if re.sub(r"math\.(sin|cos|abs)|T", "", text).strip("0123456789.+-*/() "):
        return 0.0
    try:
        return _eval_node(ast.parse(text, mode="eval"), t)
    except (SyntaxError, ValueError, ZeroDivisionError):
        return 0.0


def sample(channel, t):
    if channel is None:
        return [0.0, 0.0, 0.0]
    if isinstance(channel, dict):
        first = channel[min(channel, key=float)] if channel else [0, 0, 0]
        channel = first.get("post", [0, 0, 0]) if isinstance(first, dict) else first
    if not isinstance(channel, list):
        channel = [channel] * 3
    return [number(v, t) for v in channel]


class Pokemon:
    def __init__(self, jar, number_name, idle="ground_idle", model=None, texture=None):
        """Some species keep one model per sex or numbered texture frames. Pass their file stem if needed."""
        self.name = number_name.split("_", 1)[1]
        pack = zipfile.ZipFile(jar)
        base = "assets/cobblemon/bedrock/pokemon/"
        geo = json.loads(pack.read(f"{base}models/{number_name}/{model or self.name}.geo.json"))["minecraft:geometry"][0]
        animation = f"{base}animations/{number_name}/{model or self.name}.animation.json"
        if model is None or animation not in pack.namelist():
            animation = f"{base}animations/{number_name}/{self.name}.animation.json"
        animation_name = os.path.basename(animation).removesuffix(".animation.json")
        clips = json.loads(pack.read(animation))["animations"]
        self.idle = clips[f"animation.{animation_name}.{idle}"]["bones"]
        self.size = geo["description"]["texture_width"], geo["description"]["texture_height"]
        bpy.ops.wm.read_factory_settings(use_empty=True)
        self.scene = bpy.context.scene
        self.scene.render.fps = FPS
        texture_path = f"assets/cobblemon/textures/pokemon/{number_name}/{texture or self.name}.png"
        try:
            image = pack.read(texture_path)
        except KeyError:
            if model is None:
                raise
            image = pack.read(f"assets/cobblemon/textures/pokemon/{number_name}/{model}.png")
        self.material = self._material(image)
        self.bones, self.rest = {}, {}
        self.scaled = set()
        root = bpy.data.objects.new("root", None)
        root.matrix_world = WORLD @ Matrix.Scale(1 / 16, 4)
        self.scene.collection.objects.link(root)
        pivots = {b["name"]: self._point(b.get("pivot", [0, 0, 0])) for b in geo["bones"]}
        for b in geo["bones"]:
            bone = bpy.data.objects.new(b["name"], None)
            bone.empty_display_size = 0.5
            bone.rotation_mode = "XYZ"
            self.scene.collection.objects.link(bone)
            parent = b.get("parent")
            bone.parent = self.bones.get(parent, root)
            place = pivots[b["name"]] - (pivots[parent] if parent in pivots else Vector())
            self.bones[b["name"]] = bone
            self.rest[b["name"]] = place, b.get("rotation", [0, 0, 0])
            for cube in b.get("cubes", []):
                self._cube(cube, bone, pivots[b["name"]])
        self.keys = {}

    @staticmethod
    def _point(p):
        return Vector((p[0], -p[1], p[2]))

    def _material(self, png):
        tmp_dir = tempfile.mkdtemp(prefix="companions-blender-")
        atexit.register(shutil.rmtree, tmp_dir, ignore_errors=True)
        path = os.path.join(tmp_dir, "texture.png")
        with open(path, "wb") as out:
            out.write(png)
        m = bpy.data.materials.new("skin")
        m.use_nodes = True
        nodes, links = m.node_tree.nodes, m.node_tree.links
        image = nodes.new("ShaderNodeTexImage")
        image.image = bpy.data.images.load(path)
        image.interpolation = "Closest"
        shader = nodes["Principled BSDF"]
        shader.inputs["Roughness"].default_value = 1
        links.new(image.outputs["Color"], shader.inputs["Base Color"])
        links.new(image.outputs["Alpha"], shader.inputs["Alpha"])
        return m

    def _cube(self, cube, bone, pivot):
        o, s, grow = cube["origin"], cube["size"], cube.get("inflate", 0)
        x0, x1 = o[0] - grow, o[0] + s[0] + grow
        y0, y1 = o[1] - grow, o[1] + s[1] + grow
        z0, z1 = o[2] - grow, o[2] + s[2] + grow
        # Corners seen from outside: top left, top right, bottom right, bottom left. North is the front.
        faces = {
            "north": ((x1, y1, z0), (x0, y1, z0), (x0, y0, z0), (x1, y0, z0)),
            "south": ((x0, y1, z1), (x1, y1, z1), (x1, y0, z1), (x0, y0, z1)),
            "east": ((x0, y1, z0), (x0, y1, z1), (x0, y0, z1), (x0, y0, z0)),
            "west": ((x1, y1, z1), (x1, y1, z0), (x1, y0, z0), (x1, y0, z1)),
            "up": ((x0, y1, z1), (x1, y1, z1), (x1, y1, z0), (x0, y1, z0)),
            "down": ((x0, y0, z0), (x1, y0, z0), (x1, y0, z1), (x0, y0, z1)),
        }
        uv, areas = cube.get("uv", [0, 0]), {}
        if isinstance(uv, dict):
            areas = {k: (v["uv"][0], v["uv"][1], *v["uv_size"]) for k, v in uv.items()}
        else:
            (u, v), (w, h, d) = uv, (math.floor(n) for n in s)
            areas = {"east": (u, v + d, d, h), "north": (u + d, v + d, w, h), "west": (u + d + w, v + d, d, h),
                     "south": (u + d + w + d, v + d, w, h), "up": (u + d, v, w, d), "down": (u + d + w, v, w, d)}
        points, polygons, coords = [], [], []
        for side, corners in faces.items():
            if side not in areas:
                continue
            u, v, w, h = areas[side]
            polygons.append(tuple(range(len(points), len(points) + 4)))
            points += [self._point(c) for c in corners]
            spots = [(u, v), (u + w, v), (u + w, v + h), (u, v + h)]
            if cube.get("mirror") and not isinstance(uv, dict):
                spots = [spots[1], spots[0], spots[3], spots[2]]
            coords += [(a / self.size[0], 1 - b / self.size[1]) for a, b in spots]
        turn = cube.get("rotation", [0, 0, 0])
        middle = self._point(cube.get("pivot", [0, 0, 0]))
        spin = Matrix.Translation(middle) @ self._euler(turn) @ Matrix.Translation(-middle)
        mesh = bpy.data.meshes.new("cube")
        mesh.from_pydata([spin @ p - pivot for p in points], [], polygons)
        layer = mesh.uv_layers.new()
        for i, c in enumerate(coords):
            layer.data[i].uv = c
        mesh.materials.append(self.material)
        thing = bpy.data.objects.new("cube", mesh)
        thing.parent = bone
        self.scene.collection.objects.link(thing)

    @staticmethod
    def _euler(degrees):
        x, y, z = (math.radians(d) for d in degrees)
        return Matrix.Rotation(z, 4, "Z") @ Matrix.Rotation(y, 4, "Y") @ Matrix.Rotation(x, 4, "X")

    def key(self, bone, t, turn=None, move=None, scale=None, ease="BEZIER"):
        """Adds a turn in degrees, a move in model pixels, or an absolute bone scale as Blender keyframes."""
        assert bone in self.bones, bone
        control = self.keys.get(bone)
        if control is None:
            control = self.keys[bone] = bpy.data.objects.new("control " + bone, None)
            control.rotation_mode = "XYZ"
            self.scene.collection.objects.link(control)
            control.hide_render = True
        for path, value in (("rotation_euler", turn and [math.radians(v) for v in turn]), ("location", move),
                            ("scale", scale)):
            if value is None:
                continue
            if path == "scale":
                self.scaled.add(bone)
            setattr(control, path, value)
            control.keyframe_insert(path, frame=t * FPS)
            for curve in curves(control):
                if curve.data_path == path:
                    point = curve.keyframe_points[-1]
                    for point in curve.keyframe_points:
                        if abs(point.co.x - t * FPS) < 1e-3:
                            point.interpolation = ease
                            point.handle_left_type = point.handle_right_type = "AUTO_CLAMPED"

    # Seconds of the main poses, matched to `Timing`: 0.4 of charge, 1.2 of fire and 0.4 of rest.
    seconds, inhale_at, snap_at, settle_at, stop_at = 2.0, 0.32, 0.46, 0.66, 1.6

    def act(self, bone, inhale, snap, hold, late=0.0, what="turn", shake=0.0, beat=0.0):
        """The main poses of one bone. Bones farther from the chest get there [late], which makes the body flow."""
        def key(t, pose):
            self.key(bone, min(t, self.seconds), **{what: pose})
        key(0, (0, 0, 0))
        key(0.10 + late * 0.5, tuple(-v * 0.12 for v in inhale))
        key(self.inhale_at + late * 0.5, inhale)
        key(self.snap_at + late, snap)
        key(self.settle_at + late, tuple(h * 1.06 for h in hold))
        t, i = self.settle_at + late + 0.13, 0
        while t < self.stop_at - 0.1:
            sway = math.sin(i * 1.9 + beat)
            key(t, (hold[0] + shake * (1 if i % 2 else -1), hold[1] + shake * 0.7 * sway, hold[2] + shake * 0.5 * sway))
            t, i = t + 0.115, i + 1
        key(self.stop_at + late * 0.6, hold)
        key(min(1.80 + late * 0.6, 1.93), tuple(-h * 0.10 for h in hold))
        key(self.seconds, (0, 0, 0))

    def flow(self, bone, poses, late=0.0, what="turn"):
        """Free timing: [poses] as `seconds: (x, y, z)`. The first and the last one do not move with [late]."""
        times = sorted(poses)
        for t in times:
            shift = 0 if t in (times[0], times[-1]) else late
            self.key(bone, min(t + shift, self.seconds), **{what: poses[t]})

    def snap(self, bone, poses, what="move"):
        """Holds each pose until the next one, for eyelids and mouths that switch at once."""
        for t in sorted(poses):
            self.key(bone, t, ease="CONSTANT", **{what: poses[t]})

    def pose(self, frame):
        whole = math.floor(frame)
        self.scene.frame_set(whole, subframe=frame - whole)
        for name, bone in self.bones.items():
            place, rest = self.rest[name]
            still = self.idle.get(name, {})
            turn, move = sample(still.get("rotation"), frame / FPS), sample(still.get("position"), frame / FPS)
            control = self.keys.get(name)
            if control:
                turn = [a + math.degrees(b) for a, b in zip(turn, control.rotation_euler)]
                move = [a + b for a, b in zip(move, control.location)]
            scale = sample(still.get("scale", [1, 1, 1]), frame / FPS)
            if control and name in self.scaled:
                scale = list(control.scale)
            bone.location = place + self._point(move)
            bone.rotation_euler = [math.radians(a + b) for a, b in zip(rest, turn)]
            bone.scale = scale
        bpy.context.view_layer.update()

    def stage(self, eye=(-6.5, 2.2, 2.2), look=(0, 0.6, 1.4), width=480, height=360):
        s = self.scene
        s.render.engine = "CYCLES"
        s.cycles.samples = 6
        s.cycles.use_denoising = False
        s.cycles.max_bounces = 1
        s.cycles.transparent_max_bounces = 16
        s.render.resolution_x, s.render.resolution_y = width, height
        s.view_settings.view_transform = "Standard"
        s.world = bpy.data.worlds.new("sky")
        s.world.use_nodes = True
        s.world.node_tree.nodes["Background"].inputs[0].default_value = (0.55, 0.65, 0.8, 1)
        sun = bpy.data.objects.new("sun", bpy.data.lights.new("sun", "SUN"))
        sun.data.energy = 2
        sun.rotation_euler = (0.6, -0.5, 0)
        s.collection.objects.link(sun)
        camera = bpy.data.objects.new("camera", bpy.data.cameras.new("camera"))
        camera.location = eye
        camera.rotation_euler = (Vector(look) - Vector(eye)).to_track_quat("-Z", "Y").to_euler()
        s.collection.objects.link(camera)
        s.camera = camera

    def shoot(self, frame, path):
        self.pose(frame)
        self.scene.render.filepath = path
        bpy.ops.render.render(write_still=True)

    def write(self, path, clip, seconds=None):
        """Writes every control as one Bedrock clip, one key per tick."""
        bones = {}
        seconds = seconds or self.seconds
        frames = round(seconds * FPS)
        for name, control in sorted(self.keys.items()):
            turns, moves, scales = {}, {}, {}
            for f in range(frames + 1):
                self.scene.frame_set(f)
                stamp = f"{f / FPS:g}" if f % FPS else f"{f // FPS}.0"
                turns[stamp] = [round(math.degrees(v), 2) for v in control.rotation_euler]
                moves[stamp] = [round(v, 3) for v in control.location]
                if name in self.scaled:
                    scales[stamp] = [round(v, 3) for v in control.scale]
            bone = {}
            if any(any(v) for v in turns.values()):
                bone["rotation"] = thin(turns)
            if any(any(v) for v in moves.values()):
                bone["position"] = thin(moves, 0.03)
            if scales and any(any(abs(v - 1) > 1e-3 for v in values) for values in scales.values()):
                bone["scale"] = thin(scales, 0.005)
            if bone:
                bones[name] = bone
        # One file holds all our clips of a species. The others in it stay.
        old = json.loads(open(path).read())["animations"] if os.path.exists(path) else {}
        old[clip] = {"animation_length": seconds, "bones": bones}
        data = {"format_version": "1.8.0", "animations": old}
        with open(path, "w", newline="\n") as out:
            json.dump(data, out, indent=1)
            out.write("\n")


def curves(thing):
    """The animation curves of an object, in old and new versions of Blender."""
    data = thing.animation_data
    action = data and data.action
    if not action:
        return []
    if hasattr(action, "fcurves"):
        return list(action.fcurves)
    bag = action.layers[0].strips[0].channelbag(data.action_slot)
    return list(bag.fcurves) if bag else []


def thin(keys, slack=0.12):
    """Leaves out the keys that a straight line between their neighbours already gives."""
    stamps = sorted(keys, key=float)
    kept, start = [stamps[0]], 0
    for i in range(2, len(stamps)):
        a, b = keys[stamps[start]], keys[stamps[i]]
        for j in range(start + 1, i):
            q = (float(stamps[j]) - float(stamps[start])) / (float(stamps[i]) - float(stamps[start]))
            if any(abs(x + (y - x) * q - v) > slack for x, y, v in zip(a, b, keys[stamps[j]])):
                kept.append(stamps[i - 1]); start = i - 1
                break
    return {s: keys[s] for s in kept + [stamps[-1]]}
