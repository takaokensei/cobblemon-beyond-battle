"""Additional G-key experiment in a disposable world, independent of lab.py work."""
from pathlib import Path
import argparse
import subprocess
import sys

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
import lab

parser = argparse.ArgumentParser()
parser.add_argument("--baseline", type=Path, help="JAR built from main before this change")
args = parser.parse_args()
if args.baseline:
    lab.JAR = args.baseline.resolve()
temp = lab.run("probe")
probe = (lab.ROOT / "tools/work/WorkProbe.java").read_text()
start = probe.index("    private static final List<Scene> SCENES")
end = probe.index("    private boolean entered;")
scenes = """
    private static final List<Scene> SCENES = List.of(
        new Scene("passage", "golem level=80", 0.75, "difficulty peaceful",
            "fill {-4 0 6} {4 3 8} stone", "fill {-2 0 12} {2 2 12} oak_leaves"),
        new Scene("ore", "golem level=80", 1.4, "difficulty peaceful",
            "fill {-4 0 6} {4 3 10} stone", "setblock {0 1 8} diamond_ore",
            "setblock {0 2 7} sea_lantern"));
"""
scene = (probe[:start] + scenes + probe[end:]).replace(
    "look(mc, aim ? -0.5 : 0.2, aim ? now.aimY : 0.5, aim ? 6 : 5);",
    "look(mc, 0.5, now.aimY, 6);")
(temp / "scene").mkdir()
(temp / "scene/WorkProbe.java").write_text(scene)
init = temp / "scene.gradle"
init.write_text("""
gradle.projectsEvaluated {
    def lab = new File(rootProject.property("probeDir"))
    rootProject.tasks.named("compileWorkProbe").get().setSource(new File(lab, "scene"))
}
""")
log = temp / "tunnel.log"
with log.open("wb") as out:
    subprocess.run(["bash", "gradlew", "-I", str(init), "workClient", "-x", "ghostClient",
                    "-PprobeDir=" + str(temp)], cwd=lab.ROOT, stdout=out,
                   stderr=subprocess.STDOUT, timeout=600, check=True)
trace = log.read_text(errors="replace")
for name, count in (("passage", 6), ("ore", 4)):
    part = trace.partition("WORK scene " + name)[2].partition("WORK scene")[0]
    expected = "work mine mine done=" if args.baseline else f"work rock tunnel done={count}"
    if expected not in part or not (temp / f"run/screenshots/work_{name}_result.png").is_file():
        raise RuntimeError(f"Check {name} in {log}")
    print("PASS", name, expected)
