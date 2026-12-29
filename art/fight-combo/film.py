"""Film a real move, trainer melee and reply using the disposable impact camera."""
from pathlib import Path
import subprocess
import sys

root = Path(__file__).resolve().parents[2]
sys.path.insert(0, str(root / "tools"))
import lab

world = lab.run("probe")
source = root / "tools/impacts"
camera = world / "camera"
camera.mkdir()
code = (source / "ImpactProbe.java").read_text()
start = code.index('        new Scene("poison_stone"')
end = code.index("    private boolean entered;")
code = code[:start] + '''        new Scene("combo", "charmeleon", "flamethrower", "stone_bricks"));
    private int first = -1;

''' + code[end:]
for old, new in [
    ("difficulty peaceful", "difficulty normal"),
    ('"companions order " + now.species + ", usa " + now.move', '"companions order attack"'),
    ("0.0, 1.5, 6.0", "0.0, 1.0, 2.2"),
    ("-5.6, 2.2, 3.3", "-4.4, 1.15, 3.1"),
    ("0.0, 1.35, 3.8", "0.35, 1.05, 1.25"),
    ("0.0, 0.0, 1.5", "1.9, 0.0, 0.35"),
    (" level=60 moves=", " level=30 moves="),
    ("            Cobblemon.INSTANCE", '''            mon.getMoveSet().clear();
            mon.getMoveSet().setMove(0, com.cobblemon.mod.common.api.moves.Moves.INSTANCE.getByName(now.move).create());
            run(server, at, "summon husk {0.5 0.1 2.7} {NoAI:1b,Silent:1b,PersistenceRequired:1b}");
            Cobblemon.INSTANCE'''),
    ("if (tick >= 52 && tick <= 130 && tick % 2 == 0) {", '''if (tick >= 52 && tick <= 140) {
                var server = mc.method_1576();
                var id = p.method_5667();
                server.execute(() -> {
                    var trainer = server.method_3760().method_14602(id);
                    if (trainer == null) return;
                    for (var mob : trainer.method_51469().method_8390(class_1308.class,
                            new class_238(base, base).method_1014(6), m -> !(m instanceof PokemonEntity))) {
                        if (first == -1 && mob.method_6032() < mob.method_6063()) first = server.method_3780();
                        if (first >= 0 && server.method_3780() - first >= 13 && trainer.method_5739(mob) <= 3) {
                            first = -2;
                            trainer.method_6104(class_1268.field_5808);
                            trainer.method_7324(mob);
                            System.out.println("IM trainer melee");
                        }
                    }
                });'''),
]:
    if old not in code:
        raise RuntimeError(old)
    code = code.replace(old, new)
(camera / "ImpactProbe.java").write_text(code)
(camera / "fabric.mod.json").write_bytes((source / "fabric.mod.json").read_bytes())
init = world / "film.gradle"
script = (source / "scene.gradle").read_text().replace("tools/impacts", str(camera))
init.write_text(script.replace("useXVFB = true", "useXVFB = false") if __import__("os").environ.get("DISPLAY") else script)
log = world / "film.log"
with log.open("w") as output:
    subprocess.run(["bash", "gradlew", "--offline", "-I", str(init), "impactClient", "-PprobeDir=" + str(world)],
                   cwd=root, stdout=output, stderr=subprocess.STDOUT, check=True, timeout=600)
text = log.read_text(errors="replace")
if "IM trainer melee" not in text or text.count("FieldLab trainer combo hit") != 1:
    raise RuntimeError(f"Check {log}")
shots = world / "impact-run/screenshots"
subprocess.run(["ffmpeg", "-loglevel", "error", "-framerate", "20", "-start_number", "2",
                "-i", str(shots / "im_combo_%03d.png"), "-pix_fmt", "yuv420p", "-crf", "24",
                str(world / "combo.mp4")], check=True)
print(world / "combo.mp4")
