"""Add real crouch input to a disposable demo while keeping its existing assertions."""
import json
import os
import subprocess
import sys
import zipfile
from pathlib import Path

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE.parent))
import lab

def prepare():
    temp = lab.run("probe")
    parts = list(temp.glob("*.jar")) + list((temp / "mods").glob("*.jar"))
    parts += list((lab.CACHE / "minecraftMaven/net/minecraft").glob("*-intermediary/*/*.jar"))
    parts.extend(lab.fetch("loader", name) for name in lab.LOCK["loader"])
    parts.append(lab.fetch("test", "kotlin-stdlib-2.2.20.jar"))
    classes = temp / "reaction-classes"
    subprocess.run([lab.java("javac"), "-proc:none", "-encoding", "UTF-8", "-cp", os.pathsep.join(map(str, parts)),
                    "-d", str(classes), str(HERE / "ReactionProbe.java")], check=True)
    meta = dict(schemaVersion=1, id="reactionprobe", version="1.0.0", environment="client",
                entrypoints={"client": ["dev.companions.check.ReactionProbe"]}, depends={"fieldlabprobe": "*"})
    with zipfile.ZipFile(temp / "mods/reactionprobe.jar", "w") as out:
        out.writestr("fabric.mod.json", json.dumps(meta))
        for path in classes.rglob("*.class"):
            out.write(path, path.relative_to(classes))
    return temp

if __name__ == "__main__":
    folder = prepare()
    gradle = "gradlew.bat" if os.name == "nt" else "./gradlew"
    with (folder / "client.log").open("wb") as log:
        subprocess.run([gradle, "probeClient", "-PprobeDir=" + str(folder)], cwd=lab.ROOT,
                       stdout=log, stderr=subprocess.STDOUT, timeout=900, check=True)
    lab.check_client(folder)
    if not any("REACTION age=" in line and ".cry" in line
               for line in (folder / "client.log").read_text(errors="replace").splitlines()):
        raise RuntimeError("No active cry clip during the crouch")
