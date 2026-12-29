"""Run blender -b --factory-startup -P art/attack-motion/motion.py from the repository root."""
from pathlib import Path
from math import radians
import json
import bpy

# Local coordinates in model pixels. Each pair is a loaded pose and a strike.
# x, lift, depth, pitch, yaw, roll. Negative depth points down the line of fire.
poses = {
    "biped": (((0,0,2,-12,-21,5), (0,1,-3,16,10,-4)),
              ((1,0,3,-9,28,-8), (-1,2,-7,25,-17,6))),
    "quadruped": (((0,-1,2,7,0,0), (0,2,-3,-12,0,0)),
                  ((0,-1,3,-6,0,-3), (0,3,-8,12,0,4))),
    "flying": (((-1,3,2,-14,4,-18), (1,1,-4,13,-3,12)),
               ((2,4,3,-15,16,24), (-2,-1,-8,21,-10,-21))),
    "floating": (((0,-2,1,8,0,-20), (0,4,-2,-12,0,24)),
                 ((-3,2,3,-8,-15,-24), (2,1,-7,15,18,32))),
    "serpentine": (((3,1,2,-12,28,11), (-2,1,-3,10,-19,-8)),
                   ((-4,0,3,-9,-35,-13), (2,2,-8,18,22,10))),
}
zero = (0,) * 6
clips = {}
for shape, pair in poses.items():
    for style, (load, hit) in zip(("ranged", "contact"), pair):
        # Sharper attack than recovery. Let the hips settle before the head and tail.
        rebound = tuple(round(x * -0.19, 2) for x in hit)
        keys = {0: zero, 4: load, 6: hit, 8: tuple(x * .68 for x in hit), 12: rebound, 16: zero}
        def channel(index):
            return {str(t / 20): [round(x, 2) for x in row[index:index+3]] for t, row in keys.items()}
        bones = {"root_part": {"position": channel(0), "rotation": channel(3)}}
        # Cobblemon skips absent optional joints. No rig-specific bone is required.
        def accent(bone, vector):
            bones[bone] = {"rotation": {str(t/20): [round(x*f, 2) for x in vector]
                                       for t, f in [(0,0),(4,-.6),(7,1),(12,-.25),(16,0)]}}
        if shape == "serpentine":
            accent("tail", (0, -hit[4] * 1.5, 0))
        if shape == "flying":
            for side, sign in (("left", 1), ("right", -1)):
                for prefix in ("wing_", "wing_upper_"):
                    accent(prefix + side, (0, 0, 23 * sign))
        if shape in ("biped", "quadruped", "serpentine"):
            accent("head", (-hit[3] * .65, -hit[4] * .5, 0))
        clips[f"animation.companions_body.{shape}_{style}"] = {"animation_length": .8, "bones": bones}

# A fresh scene of simple blocks, paired side and front views for each body.
scene = bpy.data.scenes.new("Attack timing")
bpy.context.window.scene = scene
scene.render.fps = 20
scene.render.engine = 'BLENDER_WORKBENCH'
scene.display.shading.color_type = 'OBJECT'
scene.display.shading.light = 'STUDIO'
scene.render.resolution_x, scene.render.resolution_y = 960, 480
scene.render.resolution_percentage = 100
scene.world = bpy.data.worlds.new('Slate')
scene.world.color = (.035,.052,.076)
bpy.ops.object.camera_add(location=(0,-100,0), rotation=(radians(90),0,0))
scene.camera = bpy.context.object
scene.camera.data.type = 'ORTHO'
scene.camera.data.ortho_scale = 160
scene.camera.data.clip_end = 250

def block(parent, loc, size, color):
    bpy.ops.mesh.primitive_cube_add(size=1)
    ob = bpy.context.object
    ob.parent, ob.location, ob.dimensions, ob.color = parent, loc, size, color

for i, clip in enumerate(clips.values()):
    for view in range(2):
        bpy.ops.object.empty_add(location=((i//2-2)*31,0,22-20*(i%2)-40*view))
        stand = bpy.context.object
        stand.rotation_euler.z = radians(90 if view == 0 else 0)
        block(stand,(0,0,-.5),(11,16,.5),(.16,.2,.25,1))
        bpy.ops.object.empty_add()
        pivot = bpy.context.object
        pivot.parent = stand
        h = (6,4,7,7,5)[i//2]
        block(pivot,(0,0,h),(6,10 if i//2==1 else 5,6),(.07,.62,.64,1))
        block(pivot,(0,-3,h+2),(4,4,3),(1,.45,.04,1))
        if i//2 == 2:
            block(pivot,(0,0,h),(19,3,1),(.3,.6,1,1))
        for key, xyz in clip['bones']['root_part']['position'].items():
            x,y,z = xyz
            pitch,yaw,roll = clip['bones']['root_part']['rotation'][key]
            pivot.location = x,z,y
            pivot.rotation_euler = tuple(map(radians,(pitch,roll,yaw)))
            for prop in ('location','rotation_euler'):
                pivot.keyframe_insert(data_path=prop, frame=round(float(key)*20))
for frame in (4,6,12):
    scene.frame_set(frame)
    scene.render.filepath = f'/tmp/attack-pose-{frame}.png'
    bpy.ops.render.render(write_still=True, scene=scene.name)
out = Path('src/main/resources/assets/companions/bedrock/animations/companions_body.animation.json')
out.parent.mkdir(parents=True, exist_ok=True)
out.write_text(json.dumps({'format_version':'1.8.0','animations':clips}, separators=(',', ':')) + '\n')
