"""Run the standard Fabric GameTests plus Steel cases in another disposable world."""
import os
from pathlib import Path
import shutil
import subprocess
import sys
import xml.etree.ElementTree as ET
import zipfile

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
import lab

# Reuse the pinned JARs and extracted libraries without editing the shared runner or its test count.
world = lab.run("probe")
mods = world / "mods"
(mods / "fieldlabprobe.jar").unlink()
gt = lab.fetch("test", next(n for n in lab.LOCK["test"] if n.startswith("fabric-gametest-")))
shutil.copy2(gt, mods)
src = lab.ROOT / "tools/gametest"
suite = (src / "WorkChecks.java").read_text().rstrip()
extra = Path(__file__).with_name("SteelChecks.java.inc").read_text()
# The scene helper is private. Append cases only in this world's source copy.
(world / "WorkChecks.java").write_text(suite.removesuffix("}") + extra + "}\n")
inter = next((lab.CACHE / "minecraftMaven/net/minecraft/minecraft-common-intermediary").glob("1.21.1-*/*.jar"))
loader = [lab.fetch("loader", n) for n in lab.LOCK["loader"]]
kotlin = lab.fetch("test", "kotlin-stdlib-2.2.20.jar")
cp = [inter, kotlin, *loader, *world.glob("*.jar"), *mods.glob("*.jar")]
classes = world / "server-classes"
subprocess.run([lab.java("javac"), "-proc:none", "-encoding", "UTF-8", "-cp", os.pathsep.join(map(str, cp)),
                "-d", classes, src / "FieldChecks.java", world / "WorkChecks.java"], check=True)
with zipfile.ZipFile(mods / "fieldchecks.jar", "w", compression=zipfile.ZIP_DEFLATED) as jar:
    jar.write(src / "fabric.mod.json", "fabric.mod.json")
    for f in classes.rglob("*.class"):
        jar.write(f, f.relative_to(classes))
with zipfile.ZipFile(lab.CACHE / "1.21.1/minecraft-server.jar") as server:
    libs = [world / Path(n).name for n in server.namelist() if n.startswith("META-INF/libraries/") and n.endswith(".jar")]
cp = [*loader, *libs, lab.CACHE / "1.21.1/minecraft-extracted_server.jar"]
with (world / "server.log").open("wb") as log:
    subprocess.run([lab.java("java"), "-XX:ActiveProcessorCount=4", "-Xmx3600m", "-Djava.awt.headless=true",
                    "-Dfabric-api.gametest", "-Dfabric-api.gametest.report-file=" + str(world / "result.xml"),
                    "-cp", os.pathsep.join(map(str, cp)), "net.fabricmc.loader.impl.launch.knot.KnotServer", "nogui"],
                   cwd=world, stdout=log, stderr=subprocess.STDOUT, timeout=300, check=True)
cases = ET.parse(world / "result.xml").findall(".//testcase")
steel = [case for case in cases if "steel" in case.get("name", "").lower()]
if len(steel) != 4 or any(list(case) for case in cases):
    raise RuntimeError(f"Check {world}/result.xml")
print(f"Steel 4/4 GameTests, {len(cases)} total")
