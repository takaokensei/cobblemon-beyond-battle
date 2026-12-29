"""Strong charge poses without sliding feet, for any species.

Every turn is a rotation in the space of the whole model, not in the odd local axes of a bone: x pitches up, y rolls,
z yaws to the left. The model faces +y, z is up and its left side is -x. Turns are degrees, distances are blocks.
Limbs in `plants` reach a place in the world: feet stay where they stand and hands find each other.
"""
import math
from pokemon import FPS, WORLD, sample  # First: it loads bpy, which brings mathutils.
from mathutils import Matrix, Quaternion, Vector

FULL, WAIT, OUT = 2.0, 5.6, 0.35


def spin(turn, strength=1.0):
    v = Vector([math.radians(a) for a in turn])
    return Quaternion(v.normalized(), v.length * strength).to_matrix() if v.length > 1e-9 else Matrix.Identity(3)


def smooth(u):
    u = max(0.0, min(1.0, u))
    return u * u * (3 - 2 * u)


def growth(t, late):
    """Half of the pose at one second, all of it at two, after a small move the other way."""
    dip = -0.05 * math.sin(math.pi * min(1.0, t / 0.24)) if t < 0.24 else 0.0
    return dip + smooth((t - late * 0.5) / (FULL - late * 0.5))


class Charge:
    def __init__(self, p, turns, moves=None, plants=()):
        """turns: bone -> (turn, late, sway). moves: bone -> (blocks, late). plants: (tip, chain, blocks, keep_level)."""
        self.p, self.turns, self.moves, self.plants = p, turns, moves or {}, plants
        self.still = {}
        for name in p.bones:
            place, rest = p.rest[name]
            idle = p.idle.get(name, {})
            turn = [a + b for a, b in zip(rest, sample(idle.get("rotation"), 0))]
            move = sample(idle.get("position"), 0)
            self.still[name] = place + p._point(move), p._euler(turn).to_3x3(), turn, Vector(move)
        self.base = self.solve({}, {})

    def parent(self, name):
        q = self.p.bones[name].parent
        return q.name if q.name in self.still else None

    def solve(self, turn, move):
        """World rotation and place of every bone. `turn` is a matrix in the space of the model, `move` is in blocks."""
        done = {}
        for name, (place, local, _, _) in self.still.items():
            up = self.parent(name)
            spun, at = done[up] if up else (WORLD.to_3x3(), Vector())
            if name in turn:
                frame = self.base[up][0] if up else WORLD.to_3x3()
                local = frame.inverted() @ turn[name] @ frame @ local
            if name in move:
                place = place + spun.inverted() @ (move[name] * 16)
            done[name] = spun @ local, at + spun @ place / 16
        return done

    def reach(self, turn, move, g):
        for tip, chain, blocks, level in self.plants:
            goal = self.base[tip][1] + Vector(blocks) * g
            names = [n for n in self.still if n in chain or n == tip or self._above(n, tip)]
            for _ in range(24):
                now = self._chain(names, turn, move)
                miss = goal - now[tip][1]
                if miss.length < 0.004:
                    break
                # Each joint of the limb turns a little toward the goal, the ones near the tip first.
                for joint in reversed(chain):
                    now = self._chain(names, turn, move)
                    a, b = now[tip][1] - now[joint][1], goal - now[joint][1]
                    if a.length < 1e-5 or b.length < 1e-5:
                        continue
                    q = a.rotation_difference(b)
                    q = Quaternion().slerp(q, 0.6)
                    up = self.parent(joint)
                    frame, still = now[up][0], self.base[up][0]
                    extra = still @ frame.inverted() @ q.to_matrix() @ frame @ still.inverted()
                    turn[joint] = extra @ turn.get(joint, Matrix.Identity(3))
            if level:
                now = self._chain(names, turn, move)
                up = self.parent(tip)
                frame = self.base[up][0]
                local = now[up][0].inverted() @ self.base[tip][0]
                turn[tip] = frame @ local @ self.still[tip][1].inverted() @ frame.inverted()
        return turn

    def _above(self, name, tip):
        q = self.parent(tip)
        while q:
            if q == name:
                return True
            q = self.parent(q)
        return False

    def _chain(self, names, turn, move):
        done = {}
        for name in names:
            place, local, _, _ = self.still[name]
            up = self.parent(name)
            spun, at = done[up] if up else (WORLD.to_3x3(), Vector())
            if name in turn:
                frame = self.base[up][0] if up else WORLD.to_3x3()
                local = frame.inverted() @ turn[name] @ frame @ local
            if name in move:
                place = place + spun.inverted() @ (move[name] * 16)
            done[name] = spun @ local, at + spun @ place / 16
        return done

    def write_keys(self, seconds, grow, alive, back=False):
        """`back` starts from the last frame, which is the idle pose, so the angles unwind to exactly zero."""
        p, last = self.p, {}
        p.seconds = seconds
        frames = round(seconds * FPS)
        names = [n for n in self.still if n in self.turns or n in self.moves
                 or any(n in chain or (n == tip and level) for tip, chain, _, level in self.plants)]
        self.memory = {}
        for f in (range(frames, -1, -1) if back else range(frames + 1)):
            t = f / FPS
            turn, move = {}, {}
            for i, (name, (pose, late, sway)) in enumerate(self.turns.items()):
                wave = alive(t) * math.sin(t * (3.1 + 0.9 * alive(t)) * 1.6 + i * 0.9)
                turn[name] = spin([a * grow(t, late) + b * wave for a, b in zip(pose, sway)])
            for name, (blocks, late) in self.moves.items():
                breath = 1 + 0.05 * alive(t) * math.sin(t * 4.2)
                move[name] = Vector(blocks) * grow(t, late) * breath
            self.reach(turn, move, grow(t, 0.0))
            done = self.solve(turn, move)
            for name in names:
                place, still, start, offset = self.still[name]
                up = self.parent(name)
                spun = done[up][0] if up else WORLD.to_3x3()
                euler = (spun.inverted() @ done[name][0]).to_euler(
                    "XYZ", last.get(name) or self.p._euler(start).to_euler())
                last[name] = euler
                p.key(name, t, turn=self.follow(name, [math.degrees(e) - s for e, s in zip(euler, start)]))
                if name in move:
                    d = spun.inverted() @ (move[name] * 16)
                    p.key(name, t, move=(d.x, -d.y, d.z))
        return p

    @staticmethod
    def near(a):
        return (a + 180) % 360 - 180

    def follow(self, name, angles):
        """Keeps each angle within half a turn of the one before."""
        old = self.memory.get(name, (0, 0, 0))
        self.memory[name] = [b + self.near(a - b) for a, b in zip(angles, old)]
        return self.memory[name]


def hold(p, turns, moves=None, plants=()):
    def alive(t):
        return smooth((t - 1.2) / 0.8) * smooth((WAIT - t) / 0.4)
    return Charge(p, turns, moves, plants).write_keys(WAIT, growth, alive)


def release(p, turns, moves=None, plants=()):
    return Charge(p, turns, moves, plants).write_keys(OUT, lambda t, late: 1 - smooth(t / OUT), lambda t: 0.0, back=True)


def habit(script, make, turns, moves=None, plants=(), views=None, out=None, seconds=3.0):
    """One small gesture of a species at rest: into the pose, a moment of life in it, and back to the idle pose.

    It writes its own file, companions_habit_<species>.animation.json, so it never touches the attack clips.
    """
    import subprocess
    from pathlib import Path
    species = Path(script).stem.removeprefix("habit_")
    group = f"companions_habit_{species}"
    root = Path(script).resolve().parents[2]
    clip = root / f"src/main/resources/assets/companions/bedrock/animations/{group}.animation.json"

    def grow(t, late):
        return smooth((t - late * 0.5) / 0.55) * smooth((seconds - t) / 0.55)

    def alive(t):
        return smooth((t - 0.45) / 0.3) * smooth((seconds - 0.45 - t) / 0.3)

    p = fold(make())
    Charge(p, turns, moves, plants).write_keys(seconds, grow, alive).write(clip, f"animation.{group}.habit")
    last = round(seconds * FPS)
    frames = [round(last * k) for k in (0, 0.12, 0.3, 0.45, 0.6, 0.75, 0.9, 1)]
    print("habit floor", [f"{z:.3f} {bone}" for z, bone in (lowest(p, f) for f in frames)])
    if not out:
        return
    out = Path(out)
    out.mkdir(parents=True, exist_ok=True)
    p.stage(width=300, height=300)
    p.scene.cycles.samples = 8
    names = []
    for view, (eye, look) in views.items():
        p.scene.camera.location = eye
        p.scene.camera.rotation_euler = (Vector(look) - Vector(eye)).to_track_quat("-Z", "Y").to_euler()
        for i in (0, 2, 3, 4, 7):
            names.append(str(out / f"{group}_{view}_{i}.png"))
            p.shoot(frames[i], names[-1])
    subprocess.run(["montage", *names, "-geometry", "300x300+4+4", "-tile", "5x", "-quality", "85",
                    str(out / f"{group}.jpg")], check=False)


class Strike(Charge):
    """A blow in two poses: gather, then hit. Turns are bone -> (gather, hit), moves are bone -> (gather, hit) in blocks.

    `reaches` are (tip, chain, (gather, hit), keep_level): where a foot, hand, paw or claw goes, in blocks from its rest.
    """

    def __init__(self, p, turns, moves=None, reaches=(), scales=None):
        super().__init__(p, turns, moves, [(tip, chain, (0, 0, 0), level) for tip, chain, _, level in reaches])
        self.reaches = reaches
        self.scales = scales or {}

    def write_strike(self, impact, seconds):
        p, last = self.p, {}
        p.seconds = seconds
        self.memory = {}
        snap = 0.15  # From the gathered pose to the hit. A blow that takes longer looks weak.

        def gather(t):
            return smooth(t / (0.55 * impact)) * (1 - smooth((t - impact + snap) / snap))

        def hit(t):
            rise = smooth((t - impact + snap) / snap)
            shake = 0.12 * math.sin(max(0.0, t - impact) * 26) * math.exp(-9 * max(0.0, t - impact))
            return rise * (1 + shake * smooth((t - impact) / 0.05)) * smooth((seconds - t) / 0.55)

        frames = round(seconds * FPS)
        names = [n for n in self.still if n in self.turns or n in self.moves or n in self.scales
                 or any(n in chain or (n == tip and level) for tip, chain, _, level in self.plants)]
        # The way back starts from the idle pose too, so both ends are exactly the idle pose. Where the two meet a limb
        # may take another way round, so they meet inside the snap, in the one tick that nobody can follow.
        middle = round(impact * FPS)
        for f in [*range(middle), *range(frames, middle - 1, -1)]:
            if f == frames:
                last, self.memory = {}, {}
            t = f / FPS
            g, h = gather(t), hit(t)
            turn = {n: spin([a * g + b * h for a, b in zip(*pair)]) for n, pair in self.turns.items()}
            move = {n: Vector(a) * g + Vector(b) * h for n, (a, b) in self.moves.items()}
            self.plants = [(tip, chain, Vector(a) * g + Vector(b) * h, level) for tip, chain, (a, b), level in self.reaches]
            self.reach(turn, move, 1.0)
            done = self.solve(turn, move)
            for name in names:
                place, still, start, offset = self.still[name]
                up = self.parent(name)
                spun = done[up][0] if up else WORLD.to_3x3()
                euler = (spun.inverted() @ done[name][0]).to_euler(
                    "XYZ", last.get(name) or self.p._euler(start).to_euler())
                last[name] = euler
                p.key(name, t, turn=self.follow(name, [math.degrees(e) - s for e, s in zip(euler, start)]))
                if name in move:
                    d = spun.inverted() @ (move[name] * 16)
                    p.key(name, t, move=(d.x, -d.y, d.z))
                if name in self.scales:
                    a, b = self.scales[name]
                    p.key(name, t, scale=[1 + x * g + y * h for x, y in zip(a, b)])
        return p


def strike(script, make, impact, turns, moves=None, reaches=(), views=None, out=None, seconds=None, scales=None):
    """The body of one move, from strike_<species>_<move>.py. The hit lands at `impact` seconds, when the effect does.

    It adds animation.companions_<species>.<move>, which the game finds by its name. Other clips of the file stay.
    """
    import subprocess
    from pathlib import Path
    species, move = Path(script).stem.removeprefix("strike_").rsplit("_", 1)
    seconds = seconds or round(impact + 0.9, 2)
    seconds = math.ceil(seconds * FPS) / FPS
    root = Path(script).resolve().parents[2]
    clip = root / f"src/main/resources/assets/companions/bedrock/animations/companions_{species}.animation.json"
    p = fold(make())
    Strike(p, turns, moves, reaches, scales).write_strike(
        impact, seconds).write(clip, f"animation.companions_{species}.{move}")
    marks = [0, 0.3 * impact, impact - 0.2, impact, impact + 0.2, seconds]
    frames = [round(t * FPS) for t in marks]
    print("strike floor", [f"{z:.3f} {bone}" for z, bone in (lowest(p, f) for f in frames)])
    idle, gathered, blow = (corners(p, frames[i]) for i in (0, 2, 3))
    size = max(max(v[i] for v in idle) - min(v[i] for v in idle) for i in range(3))
    for name, pose, least in (("gather", gathered, 0.12), ("hit", blow, 0.16)):
        part = sum((a - b).length for a, b in zip(idle, pose)) / len(idle) / size
        print(f"strike {name} moves the body {100 * part:.0f}% of its size", "" if part >= least else f"TOO WEAK, it needs {100 * least:.0f}%")
    if not out:
        return
    out = Path(out)
    out.mkdir(parents=True, exist_ok=True)
    p.stage(width=300, height=300)
    p.scene.cycles.samples = 8
    names = []
    for view, (eye, look) in views.items():
        p.scene.camera.location = eye
        p.scene.camera.rotation_euler = (Vector(look) - Vector(eye)).to_track_quat("-Z", "Y").to_euler()
        for i, frame in enumerate(frames):
            names.append(str(out / f"{species}_{move}_{view}_{i}.png"))
            p.shoot(frame, names[-1])
    subprocess.run(["montage", *names, "-geometry", "300x300+4+4", "-tile", f"{len(frames)}x", "-quality", "85",
                    str(out / f"strike_{species}_{move}.jpg")], check=False)


def fold(p):
    """Hides the parts that the idle clip scales to nothing, as the game does."""
    for name, channel in p.idle.items():
        if name in p.bones and not any(sample(channel.get("scale", 1), 0)):
            p.bones[name].scale = (0, 0, 0)
    return p


def corners(p, frame):
    """Every corner of the model at a frame, in blocks."""
    p.pose(frame)
    return [o.matrix_world @ v.co for o in p.scene.objects if o.type == "MESH" for v in o.data.vertices]


def lowest(p, frame):
    """The lowest visible corner at a frame, in blocks, and its bone."""
    p.pose(frame)
    return min(((o.matrix_world @ v.co).z, o.parent.name) for o in p.scene.objects if o.type == "MESH" and all(
        abs(s) > 1e-4 for s in o.matrix_world.to_scale()) for v in o.data.vertices)


def run(script, make, turns, moves, plants, views, out=None):
    """Writes both clips next to the other clips of the species, checks the floor and renders a review picture."""
    import subprocess
    from pathlib import Path
    species = Path(script).stem.removesuffix("_hold")
    root = Path(script).resolve().parents[2]
    clip = root / f"src/main/resources/assets/companions/bedrock/animations/companions_{species}.animation.json"
    p = fold(make())
    release(p, turns, moves, plants).write(clip, f"animation.companions_{species}.release")
    print("release floor", [f"{z:.3f} {bone}" for z, bone in (lowest(p, f) for f in (0, 3, 7))])
    p = fold(make())
    hold(p, turns, moves, plants).write(clip, f"animation.companions_{species}.hold")
    print("hold floor", [f"{z:.3f} {bone}" for z, bone in (lowest(p, f) for f in (0, 10, 20, 30, 40, 60, 80, 100, 112))])
    if not out:
        return
    out = Path(out)
    out.mkdir(parents=True, exist_ok=True)
    p.stage(width=360, height=360)
    p.scene.cycles.samples = 8
    camera = p.scene.camera
    for view, (eye, look) in views.items():
        camera.location = eye
        camera.rotation_euler = (Vector(look) - Vector(eye)).to_track_quat("-Z", "Y").to_euler()
        for label, frame in (("before", 0), ("half", 20), ("full", 40), ("later", 86)):
            p.shoot(frame, str(out / f"{species}_{view}_{label}.png"))
    names = [str(out / f"{species}_{v}_{n}.png") for v in views for n in ("before", "half", "full", "later")]
    subprocess.run(["montage", "-label", "%t", *names, "-geometry", "360x360+4+4", "-tile", "4x",
                    "-quality", "85", str(out / f"{species}.jpg")], check=False)
