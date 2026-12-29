"""Encode a silent Blender timing study. Requires ffmpeg with drawtext, libx264 and DejaVu fonts."""
import sys,subprocess
from pathlib import Path
src=Path(sys.argv[1]); out=Path(sys.argv[2])
def label(msg,x,y,size,color="white",font="DejaVu Sans",active=None):
 expr=f"drawtext=font='{font}':text='{msg}':x={x}:y={y}:fontsize={size}:fontcolor={color}"
 if active: expr+=f":enable='{active}'"
 return expr
filters=["[0:v]hqdn3d=6:5:5:4,format=yuv420p,split=3[one][two][three]",
    "[one]setpts=PTS-STARTPTS[a]","[two]setpts=4*(PTS-STARTPTS),fps=20,tpad=stop_mode=clone:stop=2,trim=end_frame=144[b]",
    "[three]setpts=PTS-STARTPTS[c]", "[a][b][c]concat=n=3:v=1:a=0,fps=20,pad=960:676:0:64:color=0x0A1521"]
base=[label("COMPANIONS",26,22,21,"0xFDF6EA","DejaVu Sans Bold"),label("FIELD LAB   /   M1",214,25,15,"0x7BE3EE","DejaVu Sans Mono"),
      label("Flamethrower    •    Blender study","w-tw-27",23,17,"0xE2EDF4")]
base.extend([label("1×",870,627,20,"0x9FE9EF","DejaVu Sans Bold","lt(n,36)+gte(n,180)"),label("0.25×",856,627,20,"0x9FE9EF","DejaVu Sans Bold","between(n,36,179)")])
for a,b,msg in [(0,5,"Alignment"),(6,10,"Preparation"),(11,14,"Emission"),(15,15,"Contact"),(16,27,"Sustained jet"),(28,35,"Recovery")]:
 base.append(label(msg,26,627,18,"0xFDF6EA","DejaVu Sans Bold",f"between(n,{a},{b})+between(n,{36+4*a},{39+4*b})+between(n,{180+a},{180+b})"))
for i in range(36):
 color="0xFFA552" if i in range(11,28) else "0x7BE3EE"
 x=220+i*14
 base.append(f"drawbox=x={x}:y=632:w=10:h=11:c=0x314656:t=fill")
 base.append(f"drawbox=x={x}:y=632:w=10:h=11:c={color}:t=fill:enable='between(n,{i},35)+between(n,{36+4*i},179)+gte(n,{180+i})'")
 base.append(label(f"T {i:02}",764,629,16,color,"DejaVu Sans Mono",f"eq(n,{i})+between(n,{36+4*i},{39+4*i})+eq(n,{180+i})"))
subprocess.run(['ffmpeg','-loglevel','error','-y','-framerate','20','-i',str(src/'lab-%04d.png'),'-filter_complex',';'.join(filters)+','+','.join(base),'-an','-c:v','libx264','-threads','3','-pix_fmt','yuv420p','-crf','15','-movflags','+faststart',str(out)],check=True)
