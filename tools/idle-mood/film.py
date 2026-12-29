"""Run WakeProbe with the eight-block scene in a fresh disposable world."""
import subprocess
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
import lab

world = lab.run("probe")
source = Path(__file__).with_name("WakeProbe.java").read_text(encoding="utf8")
# Borrow the existing probe classpath and entrypoint without changing the trip suite.
(world / "TripProbe.java").write_text(source.replace("WakeProbe", "TripProbe"), encoding="utf8")
init = world / "mood.gradle"
init.write_text("""gradle.projectsEvaluated {
    def root = gradle.rootProject
    root.tasks.named('compileTripProbe').configure {
        setSource(root.file(root.property('probeDir') + '/TripProbe.java'))
    }
    root.tasks.named('tripClient').configure {
        jvmArgs.add('-Dcompanions.moodScene=true')
    }
}
""", encoding="utf8")
with (world / "mood.log").open("wb") as log:
    subprocess.run(["bash", "gradlew", "-I", str(init), "tripClient", "-PprobeDir=" + str(world)],
                   cwd=lab.ROOT, stdout=log, stderr=subprocess.STDOUT, timeout=450, check=True)
shots = world / "run/screenshots"
if len(list(shots.glob("wake_*.png"))) < 100:
    raise RuntimeError("Incomplete capture")
print(shots)
