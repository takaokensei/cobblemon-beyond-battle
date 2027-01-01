"""Dugtrio dips its three heads in sequence, then snaps them up at Mud Bomb's impact.

    python tools/blender/strike_dugtrio_mudbomb.py [folder for preview pictures]
"""
import math
import subprocess
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).parent))
from charge_rig import Strike, corners, fold, lowest, smooth, spin
from pokemon import FPS, Pokemon
from mathutils import Vector

JAR = Path(__file__).resolve().parents[2] / "local/cobblemon.jar"
IMPACT = 2.15
# Right head starts first, left follows, and the center head is last. All three share the hit snap.
TURNS = {
    "body1": ((8, 0, 0), (0, 0, 0)),
    "body1_2": ((20, 0, 0), (0, 0, 0)),
    "body2": ((24, 0, 0), (0, 0, 0)),
    "body3": ((8, 0, 0), (0, 0, 0)),
    "body3_2": ((22, 0, 0), (0, 0, 0)),
}
MOVES = {
    "body1": ((0, 0, 0), (0, 0, 0.28)),
    "body2": ((0, 0, 0), (0, 0, 0.28)),
    "body3": ((0, 0, 0), (0, 0, 0.28)),
}
HEAD_DELAY = {
    "body1": 0.0,
    "body1_2": 0.0,
    "body2": 0.3,
    "body3": 0.6,
    "body3_2": 0.6,
}


class DugtrioStrike(Strike):
    """Keep Strike's rig solver and exporter, with staggered gather on each head and one shared hit."""

    def write_strike(self, impact, seconds):
        p, last = self.p, {}
        p.seconds = seconds
        self.memory = {}
        snap = 0.15

        def gather(t, delay=0.0):
            rise_end = impact * 0.55
            rise = smooth((t - delay) / max(0.01, rise_end - delay))
            release = 1 - smooth((t - impact + snap) / snap)
            return rise * release

        def hit(t):
            rise = smooth((t - impact + snap) / snap)
            shake = 0.12 * math.sin(max(0.0, t - impact) * 26) * math.exp(-9 * max(0.0, t - impact))
            return rise * (1 + shake * smooth((t - impact) / 0.05)) * smooth((seconds - t) / 0.55)

        frames = round(seconds * FPS)
        names = [n for n in self.still if n in self.turns or n in self.moves
                 or any(n in chain or (n == tip and level) for tip, chain, _, level in self.plants)]
        middle = round(impact * FPS)
        for f in [*range(middle), *range(frames, middle - 1, -1)]:
            if f == frames:
                last, self.memory = {}, {}
            t = f / FPS
            turn = {
                name: spin([a * gather(t, HEAD_DELAY.get(name, 0.0)) + b * hit(t) for a, b in zip(*pair)])
                for name, pair in self.turns.items()
            }
            move = {
                name: Vector(a) * gather(t) + Vector(b) * hit(t)
                for name, (a, b) in self.moves.items()
            }
            self.plants = [(tip, chain, Vector(a) * gather(t) + Vector(b) * hit(t), level)
                           for tip, chain, (a, b), level in self.reaches]
            self.reach(turn, move, 1.0)
            done = self.solve(turn, move)
            for name in names:
                _, _, start, _ = self.still[name]
                up = self.parent(name)
                spun = done[up][0] if up else self.base[name][0]
                euler = (spun.inverted() @ done[name][0]).to_euler(
                    "XYZ", last.get(name) or p._euler(start).to_euler())
                last[name] = euler
                p.key(name, t, turn=self.follow(name, [math.degrees(e) - s for e, s in zip(euler, start)]))
                if name in move:
                    d = spun.inverted() @ (move[name] * 16)
                    p.key(name, t, move=(d.x, -d.y, d.z))
        return p


def build(out):
    seconds = math.ceil((IMPACT + 0.9) * FPS) / FPS
    p = fold(Pokemon(JAR, "0051_dugtrio", "ground_idle"))
    DugtrioStrike(p, TURNS, MOVES).write_strike(IMPACT, seconds).write(
        Path(__file__).resolve().parents[2] /
        "src/main/resources/assets/companions/bedrock/animations/companions_dugtrio.animation.json",
        "animation.companions_dugtrio.mudbomb")
    frames = [round(t * FPS) for t in (0, 0.3 * IMPACT, IMPACT - 0.2, IMPACT, IMPACT + 0.2, seconds)]
    print("strike floor", [f"{z:.3f} {bone}" for z, bone in (lowest(p, f) for f in frames)])
    idle, gathered, blow = (corners(p, frames[i]) for i in (0, 2, 3))
    size = max(max(v[i] for v in idle) - min(v[i] for v in idle) for i in range(3))
    for label, pose in (("gather", gathered), ("hit", blow)):
        part = sum((a - b).length for a, b in zip(idle, pose)) / len(idle) / size
        print(f"strike {label} moves the body {100 * part:.0f}% of its size")
    if not out:
        return
    out = Path(out)
    out.mkdir(parents=True, exist_ok=True)
    p.stage(width=300, height=300)
    p.scene.cycles.samples = 8
    names = []
    views = {
        "front": ((2.2, 4.6, 2.0), (0, 0, 0.45)),
        "above": ((-3.0, -4.2, 4.4), (0, 0, 0.35)),
    }
    for view, (eye, look) in views.items():
        p.scene.camera.location = eye
        p.scene.camera.rotation_euler = (Vector(look) - Vector(eye)).to_track_quat("-Z", "Y").to_euler()
        for i, frame in enumerate(frames):
            names.append(str(out / f"dugtrio_mudbomb_{view}_{i}.png"))
            p.shoot(frame, names[-1])
    subprocess.run(["montage", *names, "-geometry", "300x300+4+4", "-tile", f"{len(frames)}x", "-quality", "85",
                    str(out / "strike_dugtrio_mudbomb.jpg")], check=False)


if __name__ == "__main__":
    build((sys.argv[1:] or [None])[0])
