"""Extra field-work checks. Uses an isolated demo, never the player's saves."""
import argparse
from pathlib import Path
import subprocess
import sys

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
import lab

parser = argparse.ArgumentParser()
parser.add_argument("--baseline", type=Path, help="Unmodified main JAR for the comparison")
args = parser.parse_args()
if args.baseline:
    lab.JAR = args.baseline.resolve()
world = lab.run("probe")
log = world / "steel.log"
with log.open("wb") as out:
    subprocess.run(["bash", "gradlew", "-I", "tools/steel/scene.gradle", "steelClient",
                    "-PprobeDir=" + str(world), "-PsteelBaseline=" + str(bool(args.baseline)).lower()],
                   cwd=lab.ROOT, stdout=out, stderr=subprocess.STDOUT, timeout=600, check=True)
trace = log.read_text(errors="replace")
scenes = ["row"] if args.baseline else ["row", "return", "cancel"]
for scene in scenes:
    part = trace.partition("STEEL scene " + scene)[2].partition("STEEL scene ")[0]
    result = world / f"run/screenshots/steel_{scene}_result.png"
    if "STEEL verified " + scene not in part or not result.is_file():
        raise RuntimeError(f"Missing result for {scene} in {log}")
    if not args.baseline and scene != "cancel" and "work steel repair_anvil done=2" not in part:
        raise RuntimeError(f"Missing two repairs in {scene}")
    print("PASS", scene)
if not args.baseline:
    cancel = trace.partition("STEEL scene cancel")[2]
    if "move=bulletpunch" not in cancel or "cancelado" not in cancel or "event=contact" in cancel:
        raise RuntimeError("Expected a cancelled Bullet Punch before contact")
