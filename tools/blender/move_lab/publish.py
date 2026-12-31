"""Build indexed review sheets. Source textures and meshes stay local."""
from pathlib import Path
import base64
import json
import sys
import re
import numpy as np
from PIL import Image
from catalog import ROOT, OUT, SITE, catalog

N = 4
official = (ROOT/"src/main/kotlin/dev/companions/action/OfficialMoveCatalog.kt").read_text()
names = {m:[en,pt] for m,en,pt in re.findall(r"^ +([a-z]+)\|([^|\n]+)\|([^|\n]+)$",official,re.M)}
names.update(surf=["Surf","Surfe"], waterfall=["Waterfall","Cachoeira"], hyperbeam=["Hyper Beam","Hiper Raio"],
             flamethrower=["Flamethrower","Lança-chamas"], solarbeam=["Solar Beam","Raio Solar"],
             aurasphere=["Aura Sphere","Esfera Áurica"], earthquake=["Earthquake","Terremoto"],
             moonblast=["Moonblast","Explosão Lunar"], xscissor=["X-Scissor","Tesoura X"])


def publish():
    rows = []
    cases = catalog()
    for start in range(0,len(cases),N):
        tiles = []
        for i in range(start,min(start+N,len(cases))):
            item=json.loads((OUT/f"{i}.json").read_text())
            if any(item[k]!=v for k,v in cases[i].items()):
                raise ValueError(f"Stale case {i}")
            pixels=np.load(OUT/f"{i}.npy")
            item["names"]=names[item["move"]]
            item["page"]=start//N
            item["tile"]=i%N
            item["floor"]=[int(np.where(frame[:,:,3]>0)[0].max()) for frame in pixels]
            # Uniform zoom for small silhouettes, never zoom per animation frame.
            boxes=[np.where(frame[:,:,3]>0) for frame in pixels]
            span=max(max(np.ptp(u),np.ptp(v)) for u,v in boxes)
            item["zoom"]=round(min(1.28,177/span),3)
            item.pop("roles",None)
            rows.append(item)
            tiles.append(pixels)
        images=np.concatenate(tiles).reshape(-1,8,192,192,4).transpose(0,2,1,3,4).reshape(-1,1536,4)
        Image.fromarray(images).save(SITE/f"{start//N}.webp",quality=84,method=4)
    (SITE/"data.js").write_text("const casts="+json.dumps(rows,ensure_ascii=False,separators=(',',':'))+";\n")
    path=ROOT/"wiki/models/credits.json"
    credits=[r for r in json.loads(path.read_text()) if not r["files"][0].startswith("public/move-lab/")]
    credits.append(dict(files=[f"public/move-lab/{i}.webp" for i in range(rows[-1]["page"]+1)],
                        author="Cobblemon team and contributors",version="Cobblemon 1.8.4",
                        source="https://modrinth.com/mod/cobblemon/version/PdOzYHKU",
                        license="CC BY-NC 3.0 https://creativecommons.org/licenses/by-nc/3.0/",
                        changes="Blender motion studies rendered as transparent turntable frames with original effects."))
    path.write_text(json.dumps(credits,ensure_ascii=False,indent=2)+"\n")


def offline():
    html=(SITE/"index.html").read_text()
    pages=sorted(SITE.glob("*.webp"),key=lambda p:int(p.stem))
    data=["data:image/webp;base64,"+base64.b64encode(p.read_bytes()).decode() for p in pages]
    html=html.replace('<script src="data.js"></script>','<script>const embedded='+json.dumps(data)+';\n'+(SITE/"data.js").read_text()+'</script>')
    registry=(SITE/"recordings.js").read_text()
    clips=json.loads(registry.split("=",1)[1].strip().rstrip(";"))
    movies={slug:"data:video/mp4;base64,"+base64.b64encode(
        (SITE.parent/"clips"/(slug+".mp4")).read_bytes()).decode() for slug in clips.values()}
    html=html.replace('<script src="recordings.js"></script>',"<script>const embeddedMovies="+json.dumps(movies)+";\n"+registry+"</script>")
    for f in ("effects","player"):
        html=html.replace(f'<script src="{f}.js"></script>',"<script>"+(SITE/(f+".js")).read_text()+"</script>")
    (OUT/"Beyond-Battle-Replays.html").write_text(html)


if __name__=="__main__":
    offline() if "--offline" in sys.argv else publish()
