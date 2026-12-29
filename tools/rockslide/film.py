"""Run from the repository root after building the mod. Only the disposable probe is specialized."""
import os
from pathlib import Path
import subprocess
import sys

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
import lab

world = lab.run("probe")
source = (lab.ROOT / "tools/flame/FlameProbe.java").read_text(encoding="utf8")
# Run a fourth shot on fresh ground and cancel during the charge with Backspace.
cancel = 'new Scene("cancel", "golem level=60", new class_243(-3, 0, 5), new class_243(2, 0, 6), 75, "time set 6000")'
stop = 'if (now.name.equals("cancel") && tick == 94) class_304.method_1420(class_3675.method_15985(259, 0));'
# Keep the real aim until G has fired. Show both hands from the front on grass and
# retain the wide wall and husk views to see the first falling stone.
for old, new in [('new Scene("grass", "blastoise level=60", new class_243(-3, 0, 5)',
                  'new Scene("grass", "blastoise level=60", new class_243(-2.8, 0, -1.45)'),
                 ('tick < 61 ? now.aim : now.aim.method_35590',
                  'tick < 61 ? now.aim : now.name.equals("grass") ? now.partner.method_1031(0, 1, 0) : now.aim.method_35590'),
                 ('}")) : List.of(', '}"), ' + cancel + ') : List.of('),
                 ('if (tick > 60 &&', stop + '\n            if (tick > 60 &&'),
                 ('"hydropump"', '"rockslide"'), ('blastoise level=60', 'golem level=60'),
                 ('vaporeon level=60', 'golem level=60')]:
    if old not in source:
        raise RuntimeError(f"Hydro camera changed, missing {old}")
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
with (world / "rockslide.log").open("wb") as log:
    subprocess.run([*gradle, "-I", str(init), "flameClient", "-PprobeDir=" + str(world)], cwd=lab.ROOT,
                   env=dict(os.environ, HYDRO_PROBE="1", THUNDER_PROBE="0", THUNDER_HOLD="0"), check=True, timeout=900,
                   stdout=log, stderr=subprocess.STDOUT)
text = (world / "rockslide.log").read_text(errors="replace")
trip, _, canceled = text.partition("FLAME scene cancel")
if "FLAME finished" not in canceled or trip.count("phase=FIRE rockslide ") != 3:
    raise RuntimeError(f"Expected three Rock Slide contacts. Check {world}/rockslide.log")
if "official canceled move=rockslide started=true" not in canceled or "phase=FIRE rockslide " in canceled:
    raise RuntimeError(f"Expected cancellation before contact. Check {world}/rockslide.log")
print("Pictures in", world / "run/screenshots")

shots = world / "run/screenshots"
movie = world / "golem-rockslide.mp4"
subprocess.run(["ffmpeg", "-v", "error", "-framerate", "20", "-start_number", "2",
                "-i", str(shots / "flame_grass_%03d.png"), "-c:v", "libx264", "-pix_fmt", "yuv420p",
                "-movflags", "+faststart", str(movie)], check=True)
print("Close-up at normal speed in", movie)
