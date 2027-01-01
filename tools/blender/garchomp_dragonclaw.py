"""Dragon Claw of Garchomp, a scene in eight poses: it stalks like a shark, flies like a jet, cuts upwards, and falls
with both blades crossed. Run it with Blender's Python: garchomp_dragonclaw.py [folder for the preview frames]

Turns are in the space of the model: +x nose up, +y roll, +z yaw to the left. An arm is (upper arm, forearm, blade), three
directions in the world. Left is -x, forward is +y, up is +z. Feet and body are in blocks from their place at rest.
"""
import json, math, sys
from pathlib import Path
sys.path.insert(0, str(Path(__file__).resolve().parent))
from charge_rig import Charge, fold, spin
from pokemon import Pokemon, WORLD, thin
from mathutils import Matrix, Quaternion, Vector

ROOT = Path(__file__).resolve().parents[2]
CLIP = ROOT / "src/main/resources/assets/companions/bedrock/animations/companions_garchomp.animation.json"
SECONDS, RATE, FINE = 2.65, 40, 640  # Keys in a second, and the finest step in fast turns.
SIDES = (("left", -1), ("right", 1))
POSES = []


def both(u, f, b):
    return (u, f, b), tuple((-v[0], v[1], v[2]) for v in (u, f, b))


def pose(tick, turns, arms=None, body=(0, 0, 0), feet=None, jaw=0):
    """feet: ((left place), (right place)) on the ground. Without it, the legs hang from their turns."""
    POSES.append((tick, {**turns, "jaw": (-jaw, 0, 0)}, arms, body, feet))


REST = ((0, 0, 0), (0, 0, 0))
CROUCH = ((-.1, -.02, 0), (.1, -.2, 0))
LAND = ((-.16, .8, 0), (.16, .62, 0))
JET = both((-.62, -.75, .12), (-.35, -.93, .05), (-1, .3, -.1))
SHARK = both((-.5, -.8, .35), (-.3, -.9, .3), (-1, .25, -.15))
X = ((-.45, .85, .42), (.72, .68, .1), (.25, .5, -.85)), ((.45, .85, -.1), (-.72, .66, -.3), (-.25, .5, -.85))

pose(0, {}, feet=REST)
# It fixes its eyes on the target and sinks until only the fin stands.
pose(3, dict(torso=(5, 0, 0), head=(-5, 0, 0), tail=(-4, 0, 8)), body=(0, -.02, .04), feet=REST)
pose(8, dict(torso=(-44, 0, 0), torso3=(-14, 0, 0), neck=(16, 0, 0), head=(36, 0, 0), tail=(18, 0, -14),
             tail2=(-8, 0, -12), tail3=(-8, 0, -12)), SHARK, (0, -.22, -.34), CROUCH)
# The coil: one blade guards, the other goes far back. It holds and trembles.
COIL = dict(torso=(-34, -10, -44), torso3=(-8, 0, -34), neck=(6, 0, 18), head=(22, 0, 56), tail=(6, 0, 42),
            tail2=(-6, 0, 26), tail3=(-4, 0, 24))
GUARD = ((-.3, .9, .05), (.8, .55, .2), (.15, .7, -.7)), ((.2, -.95, .25), (.5, -.85, -.1), (.55, .1, -.85))
pose(12, COIL, GUARD, (.06, -.34, -.33), CROUCH, 10)
pose(14.5, {**COIL, "torso": (-38, -11, -49)}, GUARD, (.07, -.37, -.34), CROUCH, 14)
# The jet.
pose(17, dict(body=(-64, 0, 0), torso3=(-6, 0, 0), neck=(20, 0, 0), head=(40, 0, 0), tail=(24, 0, 0),
              leg_left1=(-45, 0, 0), leg_right1=(-62, 0, 0), leg_left2=(-20, 0, 0), leg_right2=(-25, 0, 0)),
     JET, (0, .35, -.6), None, 8)
# First cut, from the floor to the sky.
pose(18.3, dict(body=(-26, 0, -12), torso=(-8, -6, -16), torso3=(-4, 0, -14), head=(26, 0, 24), tail=(4, 0, 12),
                leg_left1=(-5, 0, 0), leg_right1=(-50, 0, 0), leg_left2=(-35, 0, 0), leg_right2=(-25, 0, 0)),
     (((-.75, -.5, -.3), (-.6, -.7, -.1), (-.5, .1, -.85)), ((.45, .35, -.8), (.1, .8, -.6), (.1, .75, .65))),
     (0, .7, -.3), None, 20)
RISE = dict(body=(4, 0, 26), torso=(4, 10, 24), torso3=(8, 0, 28), head=(-2, 0, -58), tail=(6, 0, -34),
            tail2=(-4, 0, -22), tail3=(-6, 0, -22), leg_left1=(28, 0, 0), leg_left2=(-35, 0, 0),
            leg_right1=(-38, 0, 0), leg_right2=(-20, 0, 0))
pose(19.5, RISE, (((-.75, -.6, -.25), (-.6, -.75, .05), (-.5, .1, -.85)),
                  ((.25, .75, .65), (0, .45, .95), (.15, .95, -.35))), (0, .9, .25), None, 28)
# Both blades over the head, at the top of the leap.
TOP = dict(body=(14, 0, 0), torso=(12, 0, 0), torso3=(18, 0, 0), neck=(4, 0, 0), head=(-40, 0, 0), tail=(2, 0, 0),
           tail2=(-16, 0, 0), tail3=(-18, 0, 0), leg_left1=(44, 0, 0), leg_left2=(-55, 0, 0), leg_right1=(16, 0, 0),
           leg_right2=(-50, 0, 0))
pose(22, TOP, both((-.6, -.05, .85), (-.25, -.5, .9), (-.6, -.8, -.2)), (0, .85, .72), None, 30)
# The fall, and the crossed cut on tick 24.
pose(23.1, dict(body=(-6, 0, 0), torso=(-8, 0, 0), torso3=(0, 0, 0), head=(0, 0, 0), tail=(-4, 0, 0),
                leg_left1=(20, 0, 0), leg_left2=(-25, 0, 0), leg_right1=(0, 0, 0), leg_right2=(-25, 0, 0)),
     both((-.55, .72, .55), (-.1, .9, .5), (-.1, .5, -.8)), (0, .85, .25), LAND, 30)
HIT = dict(torso=(-34, 0, 0), torso3=(-20, 0, 0), neck=(8, 0, 0), head=(36, 0, 0), tail=(-2, 0, 0), tail2=(-14, 0, 0),
           tail3=(-12, 0, 0))
pose(24, HIT, X, (0, .8, -.2), LAND, 24)
pose(26.2, {**HIT, "torso": (-37, 0, 0)}, X, (0, .79, -.23), LAND, 22)
# The blades fly open and it roars.
ROAR = dict(torso=(-30, 0, 10), torso3=(-2, 0, 0), neck=(18, 0, 0), head=(28, 0, -10), tail=(4, 0, -28),
            tail2=(-10, 0, -22), tail3=(-8, 0, -20))
WIDE = both((-.85, -.35, .2), (-.75, -.6, .35), (-.25, -.7, -.7))
pose(30, ROAR, WIDE, (0, .68, -.24), LAND, 40)
pose(35.5, {**ROAR, "torso": (-27, 0, 7), "head": (32, 0, -6), "tail": (2, 0, 8), "tail2": (-8, 0, 12), "tail3": (-6, 0, 14)},
     WIDE, (0, .66, -.21), LAND, 34)
# Two steps back.
pose(40, dict(torso=(-14, 0, -6), head=(12, 0, 4), tail=(0, 0, 14), tail2=(0, 0, 8)), None, (.05, .42, -.1),
     ((-.1, .4, .28), (.16, .62, 0)), 6)
pose(44, dict(torso=(-6, 0, -4), head=(5, 0, 2), tail=(0, 0, -6), tail2=(0, 0, -6)), None, (-.05, .22, -.08),
     ((0, 0, 0), (.1, .3, .26)))
pose(48, dict(torso=(-5, 0, 0), head=(5, 0, 0), tail=(0, 0, -6), tail2=(0, 0, 6)), None, (0, .03, -.06), REST)
pose(SECONDS * 20, {}, feet=REST)

# Seconds that a part follows the body with, and the parts that swing past their pose.
LATE = {"tail": .02, "tail2": .05, "tail3": .08, "head": .015}
SPRING = {"tail": (5.0, .55), "tail2": (4.4, .45), "tail3": (3.8, .38)}
HOLDS = ((12, 14.5, 1.3), (24, 26.5, 2.6), (29, 35.5, .9))  # Ticks in which the strain shakes the body, in degrees.


def track(times, values):
    """A monotone cubic through the values: it stops at every extreme, so a held pose stays held."""
    values = [Vector(v) for v in values]
    steps = [b - a for a, b in zip(times, times[1:])]
    slopes = [(b - a) / h for a, b, h in zip(values, values[1:], steps)]
    tangents = [Vector((0, 0, 0))]
    for i in range(1, len(values) - 1):
        m = []
        for a, b in zip(slopes[i - 1], slopes[i]):
            h, k = steps[i - 1], steps[i]
            m.append(0 if a * b <= 0 else 3 * (h + k) / ((2 * k + h) / a + (k + 2 * h) / b))
        tangents.append(Vector(m))
    tangents.append(Vector((0, 0, 0)))

    def at(t):
        t = min(max(t, times[0]), times[-1])
        i = max(0, min(len(steps) - 1, sum(1 for x in times if x <= t) - 1))
        h = steps[i]
        u = (t - times[i]) / h
        return (values[i] * (2 * u ** 3 - 3 * u * u + 1) + tangents[i] * h * (u ** 3 - 2 * u * u + u)
                + values[i + 1] * (3 * u * u - 2 * u ** 3) + tangents[i + 1] * h * (u ** 3 - u * u))
    return at


def turning(times, turns):
    """The same for turns, always the short way from one to the next."""
    turns = [turns[0], *turns[1:]]
    for i in range(1, len(turns)):
        if turns[i].dot(turns[i - 1]) < 0:
            turns[i] = -turns[i]
    real, rest = track(times, [(q.w, q.x, q.y) for q in turns]), track(times, [(q.z, 0, 0) for q in turns])
    return lambda t: Quaternion((*real(t), rest(t)[0])).normalized().to_matrix()


def springy(at, hertz, damping):
    """Follows a track like a weight on a spring, from rest to rest."""
    step, place, speed, seen = 1 / 400, at(0).copy(), Vector((0, 0, 0)), []
    w = 2 * math.pi * hertz
    for i in range(round(SECONDS / step) + 1):
        seen.append(place.copy())
        speed += ((at(i * step) - place) * w * w - speed * 2 * damping * w) * step
        place = place + speed * step
    return lambda t: seen[max(0, min(len(seen) - 1, round(t / step)))] * max(0, min(1, (SECONDS - t) / .25))


def basis(along, blade):
    d = Vector(along).normalized()
    b = Vector(blade)
    b = (b - d * b.dot(d)).normalized()
    return Matrix((d, b, d.cross(b))).transposed()


class Scene(Charge):
    def __init__(self, p):
        super().__init__(p, {})
        times = [v[0] / 20 for v in POSES]
        names = sorted({n for v in POSES for n in v[1]})
        self.turns = {n: track(times, [v[1].get(n, (0, 0, 0)) for v in POSES]) for n in names}
        for n, (hertz, damping) in SPRING.items():
            self.turns[n] = springy(self.turns[n], hertz, damping)
        self.body = track(times, [v[3] for v in POSES])
        self.arms = {}
        for side, (name, k) in enumerate(SIDES):
            still = {n: self.base[n][0] @ WORLD.to_3x3().transposed() for n in (f"arm_{name}2", f"arm_{name}3")}
            axis, down = Vector((k, 0, 0)), Vector((0, 0, -1))
            rest = [still[f"arm_{name}2"] @ axis, still[f"arm_{name}3"] @ axis]
            blades = [still[f"arm_{name}2"] @ down, still[f"arm_{name}3"] @ down]
            for i, part in enumerate("23"):
                aims = [(v[2][side][i], v[2][side][2]) if v[2] else (rest[i], blades[i]) for v in POSES]
                self.arms[f"arm_{name}{part}"] = k, turning(times, [basis(a, b).to_quaternion() for a, b in aims])
        # On the ground a foot keeps its place and the leg reaches it. In the air the joints go from pose to pose.
        self.feet, self.legs = {}, {}
        self.ground = [(a[0] / 20, b[0] / 20) for a, b in zip(POSES, POSES[1:]) if a[4] and b[4]]
        for side, (name, _) in enumerate(SIDES):
            tip, joints = f"foot_{name}2", [f"leg_{name}1", f"leg_{name}2", f"foot_{name}", f"foot_{name}2"]
            places, angles = [], []
            for _, turns, _, body, feet in POSES:
                turn, move = {n: spin(v) for n, v in turns.items()}, {"body": Vector(body)}
                goal = Vector(feet[side]) if feet else Vector((0, 0, 0))
                if feet:
                    self.stand(turn, move, name, goal)
                places.append(goal)
                angles.append([turn.get(n, Matrix.Identity(3)).to_quaternion() for n in joints])
            self.feet[name] = track(times, places)
            self.legs[name] = {n: turning(times, [a[i] for a in angles]) for i, n in enumerate(joints)}
        # The fins bend against the turn of the body.
        self.fins = {n: self.drag(part, pull) for n, part, pull in (("fin", "torso3", .035), ("tail4", "tail3", .05))}

    def drag(self, part, pull):
        place, speed, seen, old, step = Vector((0, 0, 0)), Vector((0, 0, 0)), [], None, 1 / 200
        for i in range(round(SECONDS / step) + 1):
            t = i * step
            done = self.solve({n: spin(at(t)) for n, at in self.turns.items()}, {})[part][0].to_quaternion()
            if old:
                axis, angle = (done @ old.inverted()).to_axis_angle()
                angle = (angle + math.pi) % (2 * math.pi) - math.pi
                goal = -axis * math.degrees(angle) / step * pull
                goal = goal * min(1, 26 / max(goal.length, 1e-6)) * min(1, (SECONDS - t) / .3)
                speed += ((goal - place) * 900 - speed * 22) * step
                place = place + speed * step
            old = done
            seen.append(place.copy())
        seen[0] = seen[-1] = Vector((0, 0, 0))
        return lambda t: seen[max(0, min(len(seen) - 1, round(t / step)))]

    def at(self, t):
        strain = sum(a * min(1, max(0, t * 20 - s)) * min(1, max(0, e - t * 20)) for s, e, a in HOLDS)
        turn = {}
        for i, (n, at) in enumerate(self.turns.items()):
            shake = strain * math.sin(t * 20 * 2.6 + i * 1.7) if n.startswith(("torso", "neck")) else 0
            turn[n] = spin(at(t - LATE.get(n, 0)) + Vector((shake, 0, shake * .5)))
        for n, at in self.fins.items():
            turn[n] = spin(at(t))
        move = {"body": self.body(t)}
        for name, _ in SIDES:
            turn.update({n: at(t) for n, at in self.legs[name].items()})
            if any(a <= t <= b for a, b in self.ground):
                self.stand(turn, move, name, self.feet[name](t))
        for n, (k, aim) in self.arms.items():
            now = self.solve(turn, move)
            self.set(turn, now, n, aim(t) @ basis((k, 0, 0), (0, 0, -1)).transposed()
                     @ WORLD.to_3x3(), self.parent(n))
        return turn, move, self.solve(turn, move)

    def stand(self, turn, move, name, place):
        tip = f"foot_{name}2"
        self.plants = [(tip, [f"leg_{name}1", f"leg_{name}2", f"foot_{name}"], place, False)]
        self.reach(turn, move, 1.0)
        self.set(turn, self.solve(turn, move), tip, self.base[tip][0], self.parent(tip))

    def set(self, turn, now, name, want, up):
        frame = self.base[up][0]
        turn[name] = frame @ now[up][0].inverted() @ want @ self.still[name][1].inverted() @ frame.inverted()

    def write(self, path):
        seen, bones = {}, {}

        def local(name, n):
            """The turn of a bone at n / FINE seconds, from its parent."""
            if n not in seen:
                seen[n] = self.at(n / FINE)
            done = seen[n][2]
            return done[self.parent(name)][0].inverted() @ done[name][0]

        end, step = round(SECONDS * FINE), FINE // RATE
        grid = list(range(0, end + 1, step))
        for name in [n for n in self.still if any(n in self.at(f / 20)[0] for f in range(0, 53, 3))]:
            start = self.still[name][2]

            def off(n, angles):
                q = (self.p._euler([a + b for a, b in zip(angles, start)]).to_3x3().inverted() @ local(name, n)).to_quaternion()
                return math.degrees(2 * math.acos(min(1, abs(q.w))))

            def near(n, old):
                """The angles of this pose that are the nearest to the old ones."""
                e = [math.degrees(a) for a in local(name, n).to_euler("XYZ")]
                ways = (e, [e[0] + 180, 180 - e[1], e[2] + 180])
                ways = [[b + self.near(a - s - b) for a, s, b in zip(w, start, old)] for w in ways]
                return min(ways, key=lambda w: max(abs(a - b) for a, b in zip(w, old)))

            keys, jumps, last = {0: [0, 0, 0]}, {}, [0, 0, 0]

            def go(a, b, last):
                """Adds keys from a to b until straight lines between the angles follow the limb."""
                new = near(b, last)
                worst = max(off(a + (b - a) * k // 4, [x + (y - x) * k / 4 for x, y in zip(last, new)]) for k in (1, 2, 3))
                if worst > 4 and b - a >= 8:
                    return go((a + b) // 2, b, go(a, (a + b) // 2, last))
                keys[b] = new
                return new
            for a, b in zip(grid, grid[1:]):
                last = go(a, b, last)
            # A limb can come back a whole turn away. One key with two values, the same pose in both, unwinds it.
            if max(map(abs, last)) > .7:
                fix = near(end, [0, 0, 0])
                if max(map(abs, fix)) > .7:
                    print("does not end at rest:", name, last, fix)
                back, old = {}, [0, 0, 0]
                for n in sorted(keys, reverse=True):
                    old = back[n] = near(n, old)
                meet = min((n for n in keys if n > 24 / 20 * FINE), key=lambda n: max(
                    abs(self.near(a - b)) for a, b in zip(keys[n], back[n])))
                jumps[meet] = keys[meet], back[meet]
                keys.update({n: v for n, v in back.items() if n >= meet})
            keys[end] = [0, 0, 0]
            stamp = {n: f"{n / FINE:.5g}" if n % FINE else f"{n // FINE}.0" for n in keys}
            turns, part = {}, {}
            for n in sorted(keys):
                value = [round(a, 2) for a in (jumps[n][0] if n in jumps else keys[n])]
                part[stamp[n]] = value
                if n in jumps or n == end:
                    turns.update(thin(part, .15) if len(part) > 1 else part)
                    part = {stamp[n]: [round(a, 2) for a in keys[n]]}
            for n, (a, b) in jumps.items():
                turns[stamp[n]] = {"pre": [round(v, 2) for v in a], "post": [round(v, 2) for v in b]}
            bones[name] = {"rotation": turns}
            if name == "body":
                up, places = self.parent(name), {}
                for n in grid:
                    _, move, done = seen.get(n) or self.at(n / FINE)
                    d = done[up][0].inverted() @ (move[name] * 16)
                    places[stamp[n]] = [round(v, 3) for v in (d.x, -d.y, d.z)]
                bones[name]["position"] = thin(places, .03)
        data = json.loads(path.read_text())
        data["animations"]["animation.companions_garchomp.dragonclaw"] = {"animation_length": SECONDS, "bones": {
            n: dict(sorted(bones[n].items())) for n in sorted(bones)
            if any(isinstance(v, dict) or any(v) for c in bones[n].values() for v in c.values())}}
        with open(path, "w", newline="\n") as out:
            json.dump(data, out, indent=1)


def make():
    return Scene(fold(Pokemon(ROOT / "local/cobblemon.jar", "0445_garchomp", model="garchomp_male")))


if __name__ == "__main__":
    make().write(CLIP)
