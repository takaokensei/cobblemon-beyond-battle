"""Exercise the Blender mesh writer on synthetic geometry without game assets."""
import bpy
from mathutils import Vector

from winding import inward_face


def check():
    for mirror in (1, -1):
        for depth in (0, 0.0001, 1):
            for reverse in (False, True):
                points = [(mirror*x, y, z) for z in (depth, -depth)
                          for x, y in ((-1, -1), (1, -1), (1, 1), (-1, 1))]
                mesh = bpy.data.meshes.new("test")
                try:
                    mesh.from_pydata(points, [], [(3, 2, 1, 0) if reverse else (0, 1, 2, 3)])
                    mesh.update()
                    face = mesh.polygons[0]
                    center = sum((v.co for v in mesh.vertices), Vector()) / len(mesh.vertices)
                    a, b, _, d = [mesh.vertices[i].co for i in face.vertices]
                    flip = inward_face(a, b, d, face.center, center)
                    assert flip == (depth > 0 and (reverse != (mirror < 0)))
                finally:
                    bpy.data.meshes.remove(mesh)
    print("Blender", bpy.app.version_string, "passed 12 winding cases")


if __name__ == "__main__":
    check()
