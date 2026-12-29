import bpy
s=bpy.context.scene
s.cycles.samples=24
s.cycles.use_denoising=False
s.cycles.max_bounces=3
s.cycles.use_adaptive_sampling=True
s.render.resolution_percentage=100
s.render.use_persistent_data=True
s.render.image_settings.file_format='PNG'
s.render.image_settings.color_mode='RGB'
s.render.image_settings.color_depth='8'
import sys, pathlib
out = pathlib.Path(sys.argv[sys.argv.index('--')+1]).resolve()
out.mkdir(parents=True,exist_ok=True)
s.render.filepath = str(out/'lab-')
s.render.threads_mode='FIXED'
s.render.threads=5
