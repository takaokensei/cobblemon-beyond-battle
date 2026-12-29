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
cancel = 'new Scene("cancel", "lapras level=60", new class_243(-3, 0, 5), new class_243(2, 0, 6), 75, "time set 6000")'
stop = 'if (now.name.equals("cancel") && tick == 89) class_304.method_1420(class_3675.method_15985(259, 0));'
for old, new in [('}")) : List.of(', '}"), ' + cancel + ') : List.of('),
                 ('if (tick > 60 &&', stop + '\n            if (tick > 60 &&'),
                 ('"hydropump"', '"icebeam"'), ('blastoise level=60', 'lapras level=60'),
                 ('vaporeon level=60', 'lapras level=60')]:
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
with (world / "icebeam.log").open("wb") as log:
    subprocess.run([*gradle, "-I", str(init), "flameClient", "-PprobeDir=" + str(world)], cwd=lab.ROOT,
                   env=dict(os.environ, HYDRO_PROBE="1", THUNDER_PROBE="0"), check=True, timeout=900,
                   stdout=log, stderr=subprocess.STDOUT)
text = (world / "icebeam.log").read_text(errors="replace")
trip, _, canceled = text.partition("FLAME scene cancel")
if "FLAME finished" not in canceled or trip.count("phase=FIRE icebeam ") != 3:
    raise RuntimeError(f"Expected three Ice Beam contacts. Check {world}/icebeam.log")
if "official canceled move=icebeam started=true" not in canceled or "phase=FIRE icebeam " in canceled:
    raise RuntimeError(f"Expected cancellation before contact. Check {world}/icebeam.log")
print("Pictures in", world / "run/screenshots")
