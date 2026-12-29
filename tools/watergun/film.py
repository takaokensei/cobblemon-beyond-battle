"""Run from the repository root after building the mod. Only the disposable probe is specialized."""
import os
from pathlib import Path
import subprocess
import sys

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
import lab

world = lab.run("probe")
source = (lab.ROOT / "tools/flame/FlameProbe.java").read_text(encoding="utf8")
for old, new in [('"hydropump"', '"watergun"'), ('blastoise level=60', 'squirtle level=60'),
                 ('vaporeon level=60', 'squirtle level=60')]:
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
with (world / "watergun.log").open("wb") as log:
    subprocess.run([*gradle, "-I", str(init), "flameClient", "-PprobeDir=" + str(world)], cwd=lab.ROOT,
                   env=dict(os.environ, HYDRO_PROBE="1", THUNDER_PROBE="0"), check=True, timeout=900,
                   stdout=log, stderr=subprocess.STDOUT)
text = (world / "watergun.log").read_text(errors="replace")
if "FLAME finished" not in text or text.count("phase=FIRE watergun ") < 3:
    raise RuntimeError(f"Expected three Water Gun contacts. Check {world}/watergun.log")
print("Pictures in", world / "run/screenshots")
