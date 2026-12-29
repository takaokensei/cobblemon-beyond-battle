"""Films partners that fall asleep and get an attack order in the middle of the nap. Run it after building the mod.

It checks that every nap ends before its cast starts, and that partners without a sleep pose close their eyes.
"""
import os
from pathlib import Path
import re
import subprocess
import sys

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
import lab

# Species, its move, whether Cobblemon has a sleep pose for it, and where it naps.
CAST = [("blastoise", "hydropump", True, "-0.9, 0, 4.7"), ("pikachu", "thunderbolt", True, "0.1, 0, 3.6"),
        ("eevee", "shadowball", False, "0.1, 0, 3.6"), ("ninetales", "flamethrower", False, "-0.2, 0, 4.6")]

world = lab.run("probe")
source = (lab.ROOT / "tools/flame/FlameProbe.java").read_text(encoding="utf8")
scenes = ",\n".join(f'new Scene("{name}", "{name} level=60", new class_243({spot}), new class_243(1.3, 0, 2.2), 90, "time set 6000")'
                    for name, _, _, spot in CAST)
start = source.index("SCENES = THUNDER") + len("SCENES = ")
source = source[:start] + "List.of(\n" + scenes + source[source.index(");\n\n    private boolean entered"):]
moves = " : ".join(f'now.name.equals("{name}") ? "{move}"' for name, move, _, _ in CAST) + ' : "tackle"'
for old, new in [
    ("tick < 61 ? now.aim", "tick < 206 ? now.aim"),
    ("if (tick == 50) tickRate(mc, 4);", 'if (tick == 45) mc.field_1724.field_3944.method_45730("companions order fique aqui");\n'
     "            if (tick == 195) tickRate(mc, 4);"),
    ("tick == 58", "tick == 205"),
    ("tick > 60 && tick <= 60 + now.frames", "tick > 150 && tick <= 165 + now.frames && (tick > 195 || tick % 10 == 0)"),
    ("now.name, tick - 60", "now.name, tick - 150"),
    ("tick == 62 + now.frames", "tick == 168 + now.frames"),
    ("tick == 100 + now.frames", "tick == 200 + now.frames"),
    ('THUNDER ? "thunderbolt" : HYDRO ? "hydropump" : "flamethrower"', moves),
]:
    if old not in source:
        raise RuntimeError(f"The camera changed, missing {old}")
    source = source.replace(old, new)
(world / "FlameProbe.java").write_text(source, encoding="utf8")
init = world / "camera.gradle"
init.write_text("""gradle.projectsEvaluated {
    def root = gradle.rootProject
    root.tasks.named('compileFlameProbe').configure {
        source = root.files(new File(root.property('probeDir'), 'FlameProbe.java'))
    }
}
""", encoding="utf8")
gradle = ["cmd", "/c", "gradlew.bat"] if os.name == "nt" else ["bash", "gradlew"]
with (world / "nap.log").open("wb") as log:
    subprocess.run([*gradle, "-I", str(init), "flameClient", "-PprobeDir=" + str(world)], cwd=lab.ROOT,
                   check=True, timeout=900, stdout=log, stderr=subprocess.STDOUT)
text = (world / "nap.log").read_text(errors="replace")
bad = []
for name, move, posed, _ in CAST:
    part = text.partition(f"FLAME scene {name}")[2].partition("FLAME scene")[0]
    nap = re.search(rf"FieldLab nap species={name} pose=(\w+) lids=(\w+)", part, re.I)
    checks = {
        "falls asleep with closed eyes": bool(nap) and nap[1] == str(posed).lower() and nap[2] == str(not posed).lower()
            and (posed or "FieldLab lids shut" in part),
        "wakes before the cast": -1 < part.find("FieldLab nap over") < part.find("phase=CHARGE"),
        "does not nap during the cast": len(re.findall("FieldLab nap species", part.partition("phase=CHARGE")[2].partition("event=end")[0])) == 0,
    }
    for what, ok in checks.items():
        print("PASS " if ok else "FAIL ", name, what)
        bad += [] if ok else [name]
print("Pictures in", world / "run/screenshots")
if bad or "FLAME finished" not in text:
    raise RuntimeError(f"Nap check failed. See {world}/nap.log")
