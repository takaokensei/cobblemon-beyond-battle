"""Extra material gallery in a disposable client. The normal client run stays on stone."""
import re
import shutil
import subprocess
import sys
import tempfile
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
import lab

# Add observations to a temporary copy so the demo still drives every order, including voice and cancel.
def gallery(source):
    def insert(anchor, extra):
        nonlocal source
        if source.count(anchor) != 1:
            raise RuntimeError(f"Demo changed around {anchor}")
        source = source.replace(anchor, anchor + "\n" + extra)

    insert("private volatile Phase observedPhase = Phase.DONE;", "    private int sinceContact = -1;")
    insert("observedPhase = next;", "            if (msg.getContact() && show >= 0) sinceContact = 0;")
    insert("showTicks++;", """
        if (sinceContact >= 0 && ++sinceContact <= 14 && sinceContact % 2 == 0)
            snap(mc, "surface_" + row.move() + "_" + sinceContact + ".png");""")
    insert("var row = SHOWS.get(showWanted);", """
                // Change the test wall before send-out. Its centre is six blocks from the original spawn.
                var material = switch (row.move()) {
                    case "thunderbolt" -> class_2246.field_27119; // copper
                    case "razorleaf" -> class_2246.field_10161; // oak planks
                    case "quickattack" -> class_2246.field_10491; // snow
                    default -> class_2246.field_10340; // stone
                };
                int center = (int) Math.floor(sidePos.field_1352 + 5.2);
                int wall = (int) Math.floor(sidePos.field_1350 + 3);
                for (int dx = -1; dx <= 1; dx++) for (int dy = 0; dy <= 3; dy++)
                    w.method_8501(new class_2338(center + dx, (int) sidePos.field_1351 + dy, wall), material.method_9564());""")
    return source


def check(log):
    expected = [("thunderbolt", "copper"), ("watergun", "stone"), ("razorleaf", "wood"),
                ("shadowball", "stone"), ("quickattack", "snow")]
    hits = re.findall(r"FieldLab surface move=(\w+) hit=minecraft:block\.(\w+)\.hit", log)
    _, canceled, tail = log.partition("PROBE_OFFICIAL cancel")
    if hits != expected or not canceled or "FieldLab surface" in tail:
        raise RuntimeError(f"Expected one response per completed move and none after cancel, got {hits}")
    if not re.search(r"FieldLab surface move=watergun .*burst=impact_water ", log):
        raise RuntimeError("Water Gun did not produce a splash")
    print("Surface contacts", hits)


if __name__ == "__main__":
    root = lab.ROOT
    lab.microphone()
    stage = Path(tempfile.mkdtemp(dir=root / "build", prefix="gallery-"))
    (stage / "build").mkdir()
    demo = stage / "tools/demo"
    demo.mkdir(parents=True)
    shutil.copy2(root / "tools/demo/fabric.mod.json", demo)
    probe = (root / "tools/demo/Probe.java").read_text(encoding="utf-8")
    (demo / "Probe.java").write_text(gallery(probe), encoding="utf-8")
    lab.ROOT = stage
    try:
        temp = lab.run("probe")
    finally:
        lab.ROOT = root
    with (temp / "client.log").open("wb") as output:
        subprocess.run(["bash", "gradlew", "probeClient", "-PprobeDir=" + str(temp)], cwd=root,
                       stdout=output, stderr=subprocess.STDOUT, check=True, timeout=900)
    lab.check_client(temp)
    check((temp / "client.log").read_text(encoding="utf-8", errors="replace"))
