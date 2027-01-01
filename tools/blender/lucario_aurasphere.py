"""Aura Sphere of Lucario, one scene: it gathers aura between its paws, the sphere grows and swings it round, it stops
low with the sphere at the hip, opens its eyes, throws, and turns its back to the burst.

    python tools/blender/lucario_aurasphere.py

Turns are in the space of the model: +x nose up, +y roll, +z yaw to the left. Left is -x, forward is +y, up is +z. Places
are in blocks and turn with the yaw of the whole body. AuraSphere.kt draws the sphere between the paws with the same times.
"""
import json
import math
import sys
from pathlib import Path
sys.path.insert(0, str(Path(__file__).resolve().parent))
from charge_rig import Charge, smooth, spin
from pokemon import Pokemon, WORLD, thin
from mathutils import Matrix, Vector as V

ROOT = Path(__file__).resolve().parents[2]
CLIP = ROOT / "src/main/resources/assets/companions/bedrock/animations/companions_lucario.animation.json"
NAME = "animation.companions_lucario.aurasphere"
TICKS, RATE, FINE = 88, 40, 640  # Keys in a second, and the finest step in fast turns.
THROW, HIT = 49, 55
SIZES = ((0, 0), (7.9, 0), (9, .035), (14, .05), (17, .17), (20, .13), (24, .34), (28, .31), (34, .43), (41, .42), (46, .30),
         (49, .46))
SIDES = (("left", -1), ("right", 1))
POSES = []


def pose(tick, yaw, turns, body, ball, left, right, foot_left=(0, 0, 0), foot_right=(0, 0, 0), free=0):
    """left and right: the way a palm looks, and its fingers. With free at 1 the arms hang as in the idle pose."""
    POSES.append(dict(tick=tick, yaw=yaw, turns=turns, body=body, ball=ball, left=left, right=right,
                      foot_left=foot_left, foot_right=foot_right, free=free))


# One palm under the sphere and one over it. Two pulses push them apart.
OV = ((0, 0, 1), (.55, .8, 0)), ((0, 0, -1), (-.55, .8, 0))   # left under, right over
pose(0, 0, {}, (0, 0, 0), (0, .55, 1.55), *OV, free=1)
calm = dict(torso=(-3, 0, 0), head=(-16, 0, 0), tail=(-8, 0, 0))
pose(8, 0, calm, (0, 0, -.05), (0, .62, 1.72), *OV)
pose(14, 0, {**calm, "head":(-20, 0, 0)}, (0, 0, -.07), (0, .62, 1.72), *OV)
pose(18, 0, dict(torso=(5, 0, 0), torso3=(4, 0, 0), head=(-12, 0, 0), tail=(6, 0, 0)), (0, -.05, -.05), (0, .68, 1.8), *OV)
pose(21, 0, dict(torso=(-5, 0, 0), torso3=(-5, 0, 0), head=(-18, 0, 0), tail=(-10, 0, 0)),
    (0, .02, -.13), (0, .66, 1.72), *OV)
pose(26, 0, dict(torso=(8, 0, 0), torso3=(8, 0, 0), head=(-8, 0, 0), tail=(10, 0, 0)),
    (0, -.1, -.06), (0, .72, 1.86), *OV, (-.1, .1, 0), (.1, -.15, 0))
# it drags him round: first he leans against it, then it swings
SW = ((1, .1, .1), (0, 1, 0)), ((-1, .1, .1), (0, 1, 0))
pose(29, -25, dict(torso=(-10, 0, -14), torso3=(-4, 0, -10), head=(0, 0, 10), tail=(0, 0, 20)),
    (.05, -.02, -.28), (.35, .72, 1.25), *SW, (-.15, .15, 0), (.15, -.2, 0))
pose(33, 120, dict(torso=(12, 0, 8), torso3=(6, 0, 6), head=(-2, 0, 0), tail=(10, 0, -30)),
    (0, -.22, -.12), (0, 1.02, 1.62), *SW, (-.05, .05, 0), (.2, -.35, .45))
pose(37, 300, dict(torso=(10, 0, 12), torso3=(6, 0, 10), head=(-6, 0, -6), tail=(4, 0, -36)),
    (0, -.2, -.15), (-.1, 1.0, 1.5), *SW, (-.1, .1, 0), (.25, .2, .3))
HIP = ((0, 0, 1), (-.5, -.6, .1)), ((0, 0, -1), (-.75, -.3, 0))
coil = dict(torso=(-14, 0, 34), torso3=(-4, 0, 30), neck=(4, 0, -20), head=(6, 0, -42), tail=(-14, 0, -24))
pose(41, 360, coil, (-.05, -.22, -.42), (-.62, -.12, 1.18), *HIP, (-.12, -.45, 0), (.16, .55, 0))
pose(47, 360, {**coil, "torso":(-16, 0, 38)}, (-.05, -.27, -.45), (-.62, -.2, 1.14), *HIP, (-.12, -.45, 0), (.16, .55, 0))
GO = ((.1, .95, .25), (-.5, .2, -.8)), ((-.1, .95, -.25), (.5, .2, .8))
DOWN = ((.5, .5, -.5), (0, .5, -.8)), ((-.5, .5, -.5), (0, .5, -.8))
hit = dict(torso=(-20, 0, -12), torso3=(-6, 0, -10), neck=(8, 0, 6), head=(22, 0, 14), tail=(10, 0, 10))
pose(49, 360, hit, (0, .62, -.4), (0, 2.12, 1.42), *GO, (-.12, -.45, 0), (.16, 1.0, 0))
pose(57, 360, {**hit, "torso":(-19, 0, -10)}, (0, .56, -.38), (0, 2.05, 1.42), *GO, (-.12, -.45, 0), (.16, 1.0, 0))
pose(63, 450, dict(torso=(-6, 0, 8), head=(0, 0, 8), tail=(0, 0, -20)),
    (0, .2, -.12), (0, .9, 1.5), *DOWN, (-.1, .1, .1), (.1, .2, 0), .6)
last = dict(torso=(4, 0, 0), torso3=(3, 0, 0), head=(-10, 0, 0), tail=(0, 0, 0))
pose(68, 538, last, (0, 0, 0), (0, .7, 1.4), *DOWN, free=1)
pose(77, 540, {**last, "head": (-13, 0, 0)}, (0, 0, 0), (0, .7, 1.4), *DOWN, free=1)
pose(82, 632, dict(torso=(-3, 0, 6), head=(0, 0, 10), tail=(0, 0, -16)), (0, 0, -.06), (0, .7, 1.4), *DOWN, (.06, -.1, .14), free=1)
pose(88, 720, {}, (0, 0, 0), (0, .7, 1.4), *DOWN, free=1)
NAMES = sorted({n for p in POSES for n in p["turns"]})
TIMES = [p["tick"] for p in POSES]


def track(times, values):
    """A monotone cubic through the values: it stops at every extreme, so a held pose stays held."""
    values = [V(v) for v in values]
    steps = [b - a for a, b in zip(times, times[1:])]
    slopes = [(b - a) / h for a, b, h in zip(values, values[1:], steps)]
    tangents = [V((0, 0, 0))]
    for i in range(1, len(values) - 1):
        m = []
        for a, b in zip(slopes[i - 1], slopes[i]):
            h, k = steps[i - 1], steps[i]
            m.append(0 if a * b <= 0 else 3 * (h + k) / ((2 * k + h) / a + (k + 2 * h) / b))
        tangents.append(V(m))
    tangents.append(V((0, 0, 0)))

    def at(t):
        t = min(max(t, times[0]), times[-1])
        i = max(0, min(len(steps) - 1, sum(1 for x in times if x <= t) - 1))
        h = steps[i]
        u = (t - times[i]) / h
        return (values[i] * (2 * u ** 3 - 3 * u * u + 1) + tangents[i] * h * (u ** 3 - 2 * u * u + u)
                + values[i + 1] * (3 * u * u - 2 * u ** 3) + tangents[i + 1] * h * (u ** 3 - u * u))
    return at



def way(side, i):
    return track(TIMES, [V(p[side][i]).normalized() for p in POSES])


TURNS = {n: track(TIMES, [p["turns"].get(n, (0, 0, 0)) for p in POSES]) for n in NAMES}
PLACES = {n: track(TIMES, [p[n] for p in POSES]) for n in ("body", "ball", "foot_left", "foot_right")}
LINES = {n: track(TIMES, [(p[n], 0, 0) for p in POSES]) for n in ("yaw", "free")}
PALMS = {side: (way(side, 0), way(side, 1)) for side, _ in SIDES}


def yaw(t):
    return LINES["yaw"](t)[0]


def size(t):
    for (a, x), (b, y) in zip(SIZES, SIZES[1:]):
        if t <= b:
            return x + (y - x) * smooth((t - a) / (b - a))
    return SIZES[-1][1]


def frame(fingers, palm):
    return Matrix((fingers, palm, fingers.cross(palm))).transposed()


class Scene(Charge):
    def at(self, t):
        """Turns, the place of the body and the world turn of every bone, before the yaw, at a tick."""
        turn = {n: spin(line(t)) for n, line in TURNS.items()}
        whirl = (yaw(t) - yaw(t - 1.5)) * min(1, (TICKS - t) / 5)
        aura = min(1, size(t) / .3) * (1 - smooth((t - THROW) / 4))
        wind = smooth((t - HIT + 1) / 2) * (1 - smooth((t - 64) / 12))
        lift = 35 * aura * (1 + .25 * math.sin(t * 2.1))
        for side, k in SIDES:
            turn[f"aura_sensor_{side}"] = spin((-lift * .5, -lift * k * .9, -whirl * .5 + wind * 20 * math.sin(t * 1.7 + k)))
            turn[f"aura_sensor_back_{side}"] = spin((-lift - wind * 30 * (1 - 2.5 * smooth((t - 60) / 5)), 0,
                                                     -whirl * .6 + wind * 14 * math.sin(t * 1.9 + k)))
        turn["tail2"] = spin((0, 0, -whirl * .35))
        turn["tail3"] = spin((8 * aura, 0, -whirl * .35 + 8 * math.sin(t * .35) * smooth(t / 8) * smooth((TICKS - t) / 8)))
        move, free, ball = {"body": PLACES["body"](t)}, LINES["free"](t)[0], PLACES["ball"](t)
        self.plants = [(f"foot_{s}", [f"leg_{s}", f"leg_{s}3", f"leg_{s}4"], PLACES[f"foot_{s}"](t), True) for s, _ in SIDES]
        self.reach(turn, move, 1)
        for side, k in SIDES:
            palm, fingers = (line(t) for line in PALMS[side])
            palm.normalize()
            fingers = (fingers - palm * fingers.dot(palm)).normalized()
            wrist = f"wrist_{side}"
            now = self.solve(turn, move)
            goal = ball - palm * (max(size(t), .06) * .95 + .09) - fingers * .2
            self.plants = [(wrist, [f"arm_{side}", f"arm_{side}2"],
                            goal.lerp(now[wrist][1], free) - self.base[wrist][1], False)]
            if free < 1:
                self.reach(turn, move, 1)
            now = self.solve(turn, move)
            # Without turns the fingers point to the side and the palm looks down.
            want = frame(fingers, palm) @ frame(V((k, 0, 0)), V((0, 0, -1))).transposed() @ WORLD.to_3x3()
            want = want.to_quaternion().slerp(now[wrist][0].to_quaternion(), free).to_matrix()
            up = self.parent(wrist)
            still = self.base[up][0]
            turn[wrist] = still @ now[up][0].inverted() @ want @ self.still[wrist][1].inverted() @ still.inverted()
        # Everything hangs from the body. Cobblemon turns the root bone itself, so a clip cannot.
        turn["body"] = spin((0, 0, yaw(t)))
        move["body"] = turn["body"] @ move["body"]
        return turn, move, self.solve(turn, move)

    def write(self, path):
        seen, bones = {}, {}

        def local(name, n):
            """The turn of a bone at n / FINE seconds, from its parent."""
            if n not in seen:
                seen[n] = self.at(n * 20 / FINE)
            done = seen[n][2]
            return done[self.parent(name)][0].inverted() @ done[name][0]

        end, step = TICKS * FINE // 20, FINE // RATE
        grid = list(range(0, end + 1, step))
        for name in [n for n in self.still if any(n in self.at(f)[0] for f in range(0, TICKS, 3))]:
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
                meet = min((n for n in keys if n > THROW * FINE // 20), key=lambda n: max(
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
                    _, move, done = seen.get(n) or self.at(n * 20 / FINE)
                    d = done[up][0].inverted() @ (move[name] * 16)
                    places[stamp[n]] = [round(v, 3) for v in (d.x, -d.y, d.z)]
                bones[name]["position"] = thin(places, .03)
        # The eyes close to feel the aura, open full of it, and close again with the burst behind.
        shut, glow = ((5, 43.5), (62, 80)), ((43.5, 60),)
        for side, k in SIDES:
            for bone, off, when in ((f"eye_{side}", (.1 * k, 0, .1), shut), (f"eyelid_{side}", (-.1 * k, 0, -.1), shut),
                                    (f"pupil_{side}_aura", (0, 0, -.3), glow), (f"eye_angry_{side}", (0, 0, -.1), glow)):
                keys = {"0.0": [0, 0, 0]}
                for a, b in when:
                    keys[f"{a / 20:.5g}"] = {"pre": [0, 0, 0], "post": list(off)}
                    keys[f"{b / 20:.5g}"] = {"pre": list(off), "post": [0, 0, 0]}
                bones[bone] = {"position": keys}
        data = json.loads(path.read_text())
        data["animations"][NAME] = {"animation_length": TICKS / 20, "bones": {
            n: dict(sorted(bones[n].items())) for n in sorted(bones)
            if any(isinstance(v, dict) or any(v) for c in bones[n].values() for v in c.values())}}
        with open(path, "w", newline="\n") as out:
            json.dump(data, out, indent=1)


if __name__ == "__main__":
    Scene(Pokemon(ROOT / "local/cobblemon.jar", "0448_lucario"), {}).write(CLIP)
