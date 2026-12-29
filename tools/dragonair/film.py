"""Run the trip camera for Dragonair without changing the regular travel suite."""
from pathlib import Path
import subprocess
import sys

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
import lab

world = lab.run("probe")
probe = (lab.ROOT / "tools/trip/TripProbe.java").read_text(encoding="utf8")
start = probe.index("    private static final List<Scene>")
end = probe.index("    private boolean entered", start)
probe = probe[:start] + """    private static final List<Scene> SCENES = List.of(
        new Scene("dragonair", "dragonair level=60", "Dragonair, pega madeira", true, 38, 700, "oak_log"));

""" + probe[end:]
probe = probe.replace("            p.method_7336(", """            run(server, at, "fill {-9 0 -8} {9 16 42} air");
            run(server, at, "fill {-9 -1 -8} {9 -1 42} grass_block");
            run(server, at, "fill {2 0 35} {2 3 35} oak_log");
            run(server, at, "fill {1 4 34} {3 5 36} oak_leaves[distance=1,persistent=false]");
            p.method_7336(""")
probe = probe.replace("if (tick == 60) brought = 0;", """if (tick >= 53 && tick < 59) p.method_36457(-80f);
            if (tick == 60) brought = 0;""")
(world / "TripProbe.java").write_text(probe, encoding="utf8")
init = world / "camera.gradle"
init.write_text("""gradle.projectsEvaluated {
    def root = gradle.rootProject
    root.tasks.named('compileTripProbe').configure {
        setSource(root.file(root.property('probeDir') + '/TripProbe.java'))
    }
}
""", encoding="utf8")
log = world / "flight.log"
with log.open("wb") as out:
    subprocess.run(["bash", "gradlew", "-I", str(init), "tripClient", "-PprobeDir=" + str(world)],
                   cwd=lab.ROOT, stdout=out, stderr=subprocess.STDOUT, timeout=400, check=True)
text = log.read_text(encoding="utf8", errors="replace")
if "TRIP delivered dragonair items=4 " not in text or "TRIP finished" not in text or "pose=FLY" not in text:
    raise RuntimeError(f"Missing flight or four-log handoff, see {log}")
print("Pictures in", world / "run/screenshots")
