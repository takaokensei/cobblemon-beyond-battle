"""After build, run python3 art/lapras/film.py. Uses the Scizor G-key camera in a fresh demo only."""
from pathlib import Path
import subprocess
import sys

root = Path(__file__).resolve().parents[2]
sys.path.insert(0, str(root / "tools"))
import lab

world = lab.run("probe")
source = root / "tools/blender/scizor"
probe = world / "camera"
probe.mkdir()
code = (source / "ScizorProbe.java").read_text()
# Keep both scenes identical except for key duration. Leave room for the long neck and the ice fan.
for old, new in [
    ('parse("scizor level=60 moves=bulletpunch").create();',
     'parse("lapras level=60").create();\n'
     '            mon.getMoveSet().clear();\n'
     '            mon.getMoveSet().setMove(0, com.cobblemon.mod.common.api.moves.Moves.INSTANCE.getByName("icebeam").create());'),
    ("0, 1.4, 3.5", "0, 1.7, 8.5"),
    ("{-4 0 4} {4 5 5}", "{-5 0 9} {5 6 10}"),
    ("-1.95, -.46, 3.34", "-5.15, .63, 5.55"),
    ("0.0, 1.04, 2.32", "0.0, 1.48, 4.47"),
    ("0.0, 0.0, 1.83", "0.0, 0.0, 2.25"),
    ("137 : 164", "166 : 198"),
    ("SCIZOR", "LAPRAS"),
]:
    if old not in code:
        raise RuntimeError(f"Scizor camera changed: {old}")
    code = code.replace(old, new)
(probe / "ScizorProbe.java").write_text(code)
(probe / "fabric.mod.json").write_bytes((source / "fabric.mod.json").read_bytes())
init = world / "film.gradle"
init.write_text((source / "scene.gradle").read_text().replace("'tools/blender/scizor'", "new File(lab, 'camera')")
                .replace("'tools/blender/scizor/fabric.mod.json'", "new File(lab, 'camera/fabric.mod.json')"))
with (world/"film.log").open("w") as log:
    subprocess.run(["bash", "gradlew", "-I", str(init), "scizorClient", "-PprobeDir="+str(world)],
                   cwd=root, check=True, stdout=log, stderr=subprocess.STDOUT, timeout=1000)
out = (world/"film.log").read_text(errors="replace")
for name, power in [("tap", "0.0"), ("full", "1.0")]:
    part = out.partition("LAPRAS scene "+name)[2].partition("LAPRAS scene")[0]
    if "power="+power not in part or part.count("phase=FIRE icebeam ") != 1:
        raise RuntimeError(f"Check {name} in {world}/film.log")
print(world/"scizor-run/screenshots")
