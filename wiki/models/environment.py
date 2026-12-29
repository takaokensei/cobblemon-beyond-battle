"""Bake the original island props with Blender. Angles are in Blender's Z-up basis."""
import math
import bpy


def animate_props():
    if bpy.app.version[:3] != (5, 3, 1):
        raise RuntimeError("The production motion bake uses bpy 5.3.1")
    scene = bpy.context.scene
    scene.render.fps = 30
    scene.frame_start, scene.frame_end = 0, 120

    def curve(obj, prop, axis, values):
        channel = getattr(obj, prop)
        base = channel[axis]
        for frame, offset in values:
            channel[axis] = base + offset
            obj.keyframe_insert(data_path=prop, index=axis, frame=frame)
        channel[axis] = base

    def periodic(obj, prop, axis, fn):
        curve(obj, prop, axis, [(i, fn(math.tau * i / 120)) for i in range(0, 121, 3)])

    for obj in scene.objects:
        name = obj.name
        if name == "hover_gift":
            # Brief dip, upward pop, two diminishing bounces, then rest.
            curve(obj, "location", 2, [(0, 0), (12, 0), (18, -.17), (32, .45), (43, .13),
                                        (52, .24), (65, .16), (90, .12), (108, 0), (120, 0)])
            curve(obj, "rotation_euler", 2, [(0, 0), (15, -.1), (38, .52), (53, .27),
                                              (72, .35), (110, 0), (120, 0)])
            curve(obj, "rotation_euler", 1, [(0, 0), (18, 0), (31, .13), (42, -.085),
                                              (56, .032), (78, 0), (120, 0)])
        elif name.startswith("flame_sound_"):
            i = int(name.split("_")[-1])
            # Each bar rises from its base. Leave space between phrases.
            def amplitude(t):
                envelope = (.5 - .5 * math.cos(t * 2)) ** 2
                return -.68 + envelope * (.85 + .28 * math.cos(7 * t + i))
            periodic(obj, "scale", 2, amplitude)
        elif name.startswith("sway_leaves"):
            delay = obj.location.x * .31
            periodic(obj, "rotation_euler", 1, lambda t: .041 * math.sin(t+delay) + .016 * math.sin(3*t+delay))
            periodic(obj, "rotation_euler", 0, lambda t: .023 * math.sin(t+delay-.6))
        elif name.startswith("sway_wheat_"):
            delay = .55 * obj.location.x + .3 * obj.location.y
            periodic(obj, "rotation_euler", 1, lambda t: .045 * math.sin(2*t-delay))
            periodic(obj, "rotation_euler", 0, lambda t: .022 * math.cos(2*t-delay-.4))
        elif name.startswith("hover_heart"):
            i = int(name.split("_")[-1])
            periodic(obj, "location", 2, lambda t: .13 * math.sin(2*t-i))
            periodic(obj, "rotation_euler", 1, lambda t: .12 * math.sin(2*t-i-.5))
    scene.frame_set(0)
    return any(obj.animation_data for obj in scene.objects)
