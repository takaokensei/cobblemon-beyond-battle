"""Original additive turntable gesture. No species geometry or keys are needed."""
import json
import math
from pathlib import Path
import bpy

assert bpy.app.version[:3] == (5, 3, 1)
control = bpy.data.objects.new('field_lean', None)
scene = bpy.context.scene
scene.collection.objects.link(control)
for frame, angle in [(0,0), (8,-7), (12,10), (18,3), (24,0)]:
    control.rotation_euler.x = math.radians(angle)
    control.keyframe_insert(data_path='rotation_euler', frame=frame)
samples = []
for frame in range(25):
    scene.frame_set(frame)
    samples.append(round(control.rotation_euler.x, 6))
Path('src/data/anticipation.json').write_text(json.dumps(samples)+'\n')
