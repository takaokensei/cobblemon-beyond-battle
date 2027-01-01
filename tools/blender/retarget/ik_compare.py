"""Independent synthetic development fixtures. No production solver switch."""
import json
import math
import sys
import time
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
from charge_rig import Charge
from mathutils import Matrix, Vector
from pokemon import WORLD


def fabrik(points, goal):
    p = points[:]
    root = p[0]
    lengths = [(b-a).length for a,b in zip(p,p[1:])]
    if (goal-root).length >= sum(lengths):
        goal = root + (goal-root).normalized()*sum(lengths)
    for steps in range(1,25):
        p[-1] = goal
        for i in reversed(range(len(lengths))):
            p[i] = p[i+1] + (p[i]-p[i+1]).normalized()*lengths[i]
        p[0] = root
        axis = None
        for i,d in enumerate(lengths):
            ray = (p[i+1]-p[i]).normalized()
            if axis is not None and axis.dot(ray) < -.5:
                ray = axis.slerp(ray, math.radians(120)/axis.angle(ray))
            p[i+1] = p[i] + d*ray
            axis = ray
        if (goal-p[-1]).length < .004:
            break
    # Reconstruct local rotations, then traverse them, including a rigid root.
    frame = Matrix.Identity(3)
    rebuilt = [root]
    for a,b,x,y in zip(points,points[1:],p,p[1:]):
        local = (b-a).rotation_difference(frame.inverted() @ (y-x)).to_matrix()
        frame = frame @ local
        rebuilt.append(rebuilt[-1]+frame @ (b-a))
    return rebuilt, steps


def ccd(points, goal):
    class Fixture(Charge):
        def parent(self, n):
            return n-1 if isinstance(n, int) and n > 1 else "root" if n == 1 else None

        def _chain(self, *args):
            self.calls += 1
            return super()._chain(*args)

    rig = Fixture.__new__(Fixture)
    rig.calls = 0
    rig.still = {"root":(Vector(), WORLD.to_3x3().inverted(), None, None)}
    for i,p in enumerate(points,1):
        rig.still[i] = ((p-points[i-2] if i>1 else p)*16, Matrix.Identity(3), None, None)
    rig.base = rig.solve({}, {})
    n = len(points)
    rig.plants = [(n,list(range(1,n)),goal-points[-1],False)]
    turns = {}
    rig.reach(turns,{},1.)
    state = rig.solve(turns,{})
    return [state[i][1] for i in range(1,n+1)], math.ceil(rig.calls/n)


def bench():
    for name,n,sign,target in (("short",2,1,.76),("mirrored",2,-1,.76),("long",6,1,.72),
                              ("outside",2,1,1.5),("straight",2,1,.997)):
        p = [Vector((sign*.12*math.sin(math.pi*i/n),0,-i/n)) for i in range(n+1)]
        rest = [(b-a).length for a,b in zip(p,p[1:])]
        for solver in (ccd,fabrik):
            rows = []
            last = None
            for offset in (-.01,0,.01):
                goal = Vector((sign*offset,0,-target))
                start = time.perf_counter()
                out,steps = solver(p,goal)
                dt = time.perf_counter()-start
                dirs = [b-a for a,b in zip(out,out[1:])]
                rows.append(dict(error=(goal-out[-1]).length,steps=steps,us=round(dt*1e6),
                                 drift=max(abs(a.length-b) for a,b in zip(dirs,rest)),
                                 flips=sum(a.cross(b).y*sign < -1e-6 for a,b in zip(dirs,dirs[1:])),
                                 limits=sum(a.angle(b)>math.radians(120.01) for a,b in zip(dirs,dirs[1:])),
                                 change=max((a-b).length for a,b in zip(last,out)) if last else 0))
                last = out
            yield dict(case=name,solver=solver.__name__,**{k:max(r[k] for r in rows) for k in rows[0]})


if __name__ == "__main__":
    print(json.dumps(list(bench()),indent=2))
