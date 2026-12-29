"""After assembling, film a disposable client with G, held G and Backspace. --before films daylight only."""
import os
from pathlib import Path
import subprocess
import sys

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
import lab

world = lab.run("probe")
source = (lab.ROOT / "tools/flame/FlameProbe.java").read_text(encoding="utf8")
# Scene coordinates are relative to the original floor. Elevate the camera to read the fracture.
scenes = """
        new Scene("day", "garchomp level=70", new class_243(-2.8, 0, 6), new class_243(3, 0, 6), 103,
            "time set 6000", "fill {-1 -1 3} {0 -1 8} red_terracotta", "fill {1 -1 3} {2 -1 8} sandstone"),
        new Scene("night", "garchomp level=70", new class_243(2.8, 0, 5.5), new class_243(-3, 1.4, 7), 130,
            "time set 18000", "fill {-6 0 7} {6 4 7} stone_bricks", "setblock {4 0 6} lantern", "setblock {-2 0 4} lantern"),
        new Scene("slope", "garchomp level=70", new class_243(-2.8, 0, 6), new class_243(3, 1.5, 6), 103,
            "time set 5000", "fill {0 0 4} {6 0 9} red_sandstone", "fill {2 1 4} {6 1 9} sandstone_slab"),
        new Scene("mob", "garchomp level=70", new class_243(-2.8, 0, 6), new class_243(2.5, 1, 6), 99,
            "time set 13000", "summon husk {3.0 0.0 6.5} {NoAI:1b,PersistenceRequired:1b}"),
        new Scene("close", "garchomp level=70", new class_243(-4.4, 0, -1), new class_243(2, 0, 6), 129, "time set 6000"),
        new Scene("cancel", "garchomp level=70", new class_243(-2.8, 0, 6), new class_243(3, 0, 6), 65, "time set 6000")
"""
if "--before" in sys.argv:
    scenes = scenes.split('new Scene("night"')[0].rstrip().rstrip(',')
start = source.index("THUNDER ? List.of(")
end = source.index("));", start) + 2
source = source[:start] + "List.of(" + scenes + ")" + source[end:]
for old, new in [
    ('"flamethrower"', '"bulldoze"'),
    ('tick < 61 ? now.aim :', 'tick < 61 ? now.aim : now.name.equals("close") ? now.partner.method_1031(0, 1.58, 0) :'),
    ('if (HOLD && tick >= 57', 'if ((now.name.equals("close") || now.name.equals("night") || now.name.equals("cancel")) && tick >= 57'),
    ('if (tick > 60 &&', 'if (now.name.equals("cancel") && tick == 89) class_304.method_1420(class_3675.method_15985(259, 0));\n            if (tick > 60 &&'),
    # Keep a fast partner on its starting mark during setup. Restore AI once G has selected the target.
    ("base = at;", """var mark = at.method_1019(now.partner);
            partner.method_5977(true);
            partner.method_5808(mark.field_1352, mark.field_1351, mark.field_1350, 0f, 0f);
            base = at;"""),
    ("if (tick == 50)", """if (tick == 61) mc.method_1576().execute(() -> partner.method_5977(false));
            if (tick == 50)"""),
    ('tickRate(mc, 4)', 'tickRate(mc, 6)'),
    ('for (var line : now.setup)', 'run(server, at, "setblock {0 0 0} stone");\n            for (var line : now.setup)'),
    ('at.field_1351, at.field_1350, 0f', 'at.field_1351 + 1, at.field_1350, 0f'),
    ('scene == 0 ? Math.floor(p.method_23318()) : p.method_23318()', 'Math.floor(p.method_23318()) - (scene == 0 ? 0 : 1)'),
]:
    if old not in source:
        raise RuntimeError(f"Flame camera changed, missing {old}")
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
with (world / "bulldoze.log").open("wb") as log:
    subprocess.run([*gradle, "-I", str(init), "flameClient", "-PprobeDir=" + str(world)], cwd=lab.ROOT,
                   env=dict(os.environ, HYDRO_PROBE="0", THUNDER_PROBE="0", THUNDER_HOLD="0"), check=True, timeout=900,
                   stdout=log, stderr=subprocess.STDOUT)
text = (world / "bulldoze.log").read_text(errors="replace")
casts, _, cancel = text.partition("FLAME scene cancel")
expected = 1 if "--before" in sys.argv else 5
if "FLAME finished" not in text or casts.count("phase=FIRE bulldoze ") != expected:
    raise RuntimeError(f"Check contacts in {world}/bulldoze.log")
for name in (["day"] if expected == 1 else ["day", "night", "slope", "mob", "close"]):
    part = casts.partition("FLAME scene " + name)[2].partition("FLAME scene")[0]
    if part.count("phase=FIRE bulldoze ") != 1 or "official target move=bulldoze age=8 " not in part:
        raise RuntimeError(f"Missing or mistimed {name} contact")
    if name == "mob" and "phase=FIRE bulldoze husk " not in part:
        raise RuntimeError("Missed the husk")
    if name in ("night", "close") and "power=1.0" not in part:
        raise RuntimeError(f"{name} did not reach full charge")
if expected > 1:
    if "official canceled move=bulldoze" not in cancel or "phase=FIRE bulldoze " in cancel:
        raise RuntimeError("Cancel did not interrupt Bulldoze")
print("Pictures in", world / "run/screenshots")
