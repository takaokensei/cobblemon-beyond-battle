"""Run after gradlew build. Send a typed order in an isolated copy of the standard scene harness."""
from pathlib import Path
import subprocess
import sys

here = Path(__file__).resolve().parent
root = here.parents[1]
sys.path.insert(0, str(root / "tools"))
import lab

world = lab.run("probe")
camera = world / "camera"
camera.mkdir()
for path in (root / "tools/scene-harness").glob("*.java"):
    code = path.read_text()
    if path.name == "SceneHarness.java":
        key = "class_304.method_1420(class_3675.method_15985(now.keyCode(), 0));"
        if key not in code:
            raise RuntimeError("Scene action changed")
        code = code.replace(key, 'chat.method_45730("companions order farm here");')
    (camera / path.name).write_text(code)
init = world / "camera.gradle"
init.write_text("""
gradle.projectsEvaluated {
    def project = rootProject
    project.tasks.named('compileSceneProbe').configure {
        setSource(project.fileTree(new File(project.property('probeDir'), 'camera')) { include '*.java' })
    }
}
""")
log = world / "scene.log"
with log.open("w") as output:
    subprocess.run(["bash", "gradlew", "-I", str(init), "sceneClient", "-PprobeDir=" + str(world),
                    "-PsceneFile=" + str(here / "scene.json")], cwd=root, stdout=output,
                   stderr=subprocess.STDOUT, check=True, timeout=600)
if "SCENE finished farm" not in log.read_text(errors="replace"):
    raise RuntimeError(f"See {log}")
print(world / "run/screenshots")
