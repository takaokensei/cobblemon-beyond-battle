"""Read the actual rig and derive support surfaces in actor space (blocks)."""
import json
import re
import zipfile

from pokemon import Pokemon, sample
from charge_rig import Charge, fold
from mathutils import Vector
from cohort import BASE, JAR, digest
from motion import vector, ZERO


def load(row):
    folder = row["folder"]
    name = folder.split("_", 1)[1]
    with zipfile.ZipFile(JAR) as z:
        geometry = z.read(BASE + f"models/{folder}/{name}.geo.json")
        data = z.read(BASE + f"animations/{folder}/{name}.animation.json")
    clips = json.loads(data)["animations"]
    idle = next((k for k in ("ground_idle", "water_idle", "air_idle", "battle_idle")
                 if f"animation.{name}.{k}" in clips), None)
    if not idle:
        raise ValueError("no compatible idle")
    p = fold(Pokemon(JAR, folder, idle=idle))
    rig = Rig(p, row["family"])
    rig.profile.update(idle=idle, fingerprint=digest(geometry+data))
    return rig, clips


class Rig(Charge):
    def __init__(self, p, family):
        super().__init__(p, {}, plants=[])
        self.family = family
        self.body = next((n for n in ("body", "torso", "chest") if n in p.bones), None)
        if not self.body:
            raise ValueError("unresolved trunk")
        self.roles = {"body": self.body}
        for role in ("torso", "neck", "head", "tail"):
            name = next((n for n in (role, role+"1") if n in p.bones and self._above(self.body, n)), None)
            if name:
                self.roles[role] = name

        self.boxes = []
        for obj in p.scene.objects:
            if obj.type != "MESH":
                continue
            bone = obj.parent.name
            if any(not any(p.bones[n].scale) for n in self.path(bone)):
                continue
            self.boxes.append((bone, tuple(Vector(v)/16 for v in sorted({tuple(v.co) for v in obj.data.vertices}))))
        points = list(self.points(self.base))
        self.floor = min(v.z for _, v, _ in points)
        self.height = max(v.z for _, v, _ in points) - self.floor
        if self.height < .02:
            raise ValueError("degenerate bounds")
        self.feet = {}
        for bone, v, local in points:
            if not re.search(r"foot|leg|paw|toe", bone) or v.z > self.floor+.06*self.height:
                continue
            if family in ("floating", "serpentine"):
                continue
            chain = [n for n in self.path(bone) if re.search(r"leg|foot|paw", n)]
            if chain:
                key = chain[-1]
                if key not in self.feet or v.z < self.feet[key][1].z:
                    self.feet[key] = bone, v, local
        for key, (tip, _, _) in self.feet.items():
            chain = [n for n in self.path(tip)[1:] if re.search("leg|foot|paw", n)]
            if chain:
                self.plants.append((tip, list(reversed(chain)), ZERO, True))
        self.profile = dict(roles=self.roles, height=self.height, supports=sorted(self.feet),
                            chains=[c for _, c, _, _ in self.plants])
        self.pairs = [(a, b) for a in self.roles.values() for b in self.feet
                      if a != b and a != self.parent(b) and b != self.parent(a)]
        self.rest_overlap = self.overlap(self.base)

    def path(self, n):
        names = []
        while n:
            names.append(n)
            n = self.parent(n)
        return names

    def points(self, state):
        for n, corners in self.boxes:
            r, v = state[n]
            for local in corners:
                yield n, v + r @ local, local

    def overlap(self, state):
        # Only test non-adjacent support/trunk boxes. Rest overlap is intentional.
        active = {n for pair in self.pairs for n in pair}
        bounds = {}
        for n, corners in self.boxes:
            if n not in active:
                continue
            r, v = state[n]
            axes = list(zip(*(v + r @ x for x in corners)))
            bounds.setdefault(n, []).append([(min(x), max(x)) for x in axes])
        return [max([0.] + [min(min(i[1], j[1])-max(i[0], j[0]) for i,j in zip(u,v))
                            for u in bounds.get(a, []) for v in bounds.get(b, [])])
                for a,b in self.pairs]

    def errors(self, state):
        drift = [(state[n][1]+state[n][0] @ local - v) for n,v,local in self.feet.values()]
        slip = max((x.xy.length for x in drift), default=0.)
        sink = max(0., self.floor-min(v.z for _,v,_ in self.points(state)))
        overlap = max([0.] + [a-b for a,b in zip(self.overlap(state), self.rest_overlap)])
        return Vector((slip, sink, overlap))/self.height

    def descriptors(self, state):
        origin = state[self.body][1]
        return {role: (*((state[n][1]-origin)/self.height), *(state[n][0] @ Vector((0,0,-1))))
                for role,n in self.roles.items()}

    def playback(self, channels, t):
        # Evaluate additive Bedrock tracks over the same idle snapshot as Charge.
        from pokemon import WORLD
        state = {}
        for n,(place, local, angles, _) in self.still.items():
            parent = self.parent(n)
            frame, at = state[parent] if parent else (WORLD.to_3x3(), Vector())
            if n in channels:
                c = channels[n]
                delta = vector(c.get("rotation"), t, sample)
                local = self.p._euler([a+b for a,b in zip(angles,delta)]).to_3x3()
                place = place + self.p._point(vector(c.get("position"), t, sample))
            state[n] = frame @ local, at + frame @ place / 16
        return state
