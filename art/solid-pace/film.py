"""Replay simultaneous species habit requests on two partners in a disposable game."""
from pathlib import Path
import os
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
code = code[:start] + '''        new Scene("pace", "pikachu", "tackle", "stone_bricks"));
    private PokemonEntity other;

''' + code[end:]
start = code.index("            if (tick == 40)")
end = code.index("            if (tick == 145)", start)
code = code[:start] + '''            if (tick == 45 || tick == 110) {
                var server = mc.method_1576();
                var id = p.method_5667();
                int beat = tick;
                server.execute(() -> {
                    var owner = server.method_3760().method_14602(id);
                    var habits = dev.companions.Habits.INSTANCE;
                    var a = habits.play(owner, partner);
                    var b = habits.play(owner, other);
                    System.out.println("PACE " + beat + " first=" + a + " second=" + b);
                });
            }
            if (tick >= 35 && tick < 175)
                snap(mc, String.format("pace_%03d.png", tick - 35));
''' + code[end:]
for old, new in [
    # Keep the idle play invitation (six blocks around a trainer) out of this two-request replay.
    ("{-4 0 6} {4 5 7}", "{-4 0 9} {4 5 10}"),
    ("tick == 145", "tick == 180"),
    ("-5.6, 2.2, 3.3", "0.0, -1.0, 4.25"),
    ("0.0, 1.35, 3.8", "0.0, 0.48, 6.8"),
    ("0.0, 0.0, 1.5", "-0.85, 0.0, 6.8"),
    ('            System.out.println("IM scene "', '''            var second = PokemonProperties.Companion.parse("pikachu level=60").create();
            Cobblemon.INSTANCE.getStorage().getParty(p).set(1, second);
            other = second.sendOut(w, at.method_1031(0.85, 0.0, 6.8), null, e -> kotlin.Unit.INSTANCE);
            // Stop walking out of shot. The server still makes both decisions in Habits.play.
            for (var actor : List.of(partner, other)) {
                actor.method_5977(true);
                actor.method_36456(180f);
                actor.field_6283 = actor.field_6241 = 180f;
            }
            System.out.println("IM scene "'''),
]:
    if old not in code:
        raise RuntimeError(old)
    code = code.replace(old, new)
(camera / "ImpactProbe.java").write_text(code)
(camera / "fabric.mod.json").write_bytes((source / "fabric.mod.json").read_bytes())
init = world / "film.gradle"
script = (source / "scene.gradle").read_text().replace("tools/impacts", str(camera))
init.write_text(script.replace("useXVFB = true", "useXVFB = false") if os.environ.get("DISPLAY") else script)
log = world / "film.log"
with log.open("w") as output:
    subprocess.run(["bash", "gradlew", "--offline", "-I", str(init), "impactClient", "-PprobeDir=" + str(world)],
                   cwd=root, stdout=output, stderr=subprocess.STDOUT, check=True, timeout=600)
text = log.read_text(errors="replace")
# Either party slot can be busy at the first request. Require exactly two different solo starts.
starts = [line.split("PACE ")[1] for line in text.splitlines() if "[STDOUT]: PACE " in line]
if starts not in (
    ["45 first=60 second=null", "110 first=null second=60"],
    ["45 first=null second=60", "110 first=60 second=null"],
):
    raise RuntimeError(f"Check {log}")
shots = world / "impact-run/screenshots"
subprocess.run(["ffmpeg", "-loglevel", "error", "-framerate", "20", "-i", str(shots / "pace_%03d.png"),
                "-vf", "scale=640:-2", "-pix_fmt", "yuv420p", "-crf", "26", str(world / "pace.mp4")], check=True)
print(world / "pace.mp4")
