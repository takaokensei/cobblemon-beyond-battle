"""Replay the real fetch on a split floor, in the disposable client only."""
import shutil
import subprocess
import sys
import tempfile
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
import lab


def scene(source):
    def insert(anchor, extra):
        nonlocal source
        if source.count(anchor) != 1:
            raise ValueError("Demo changed at " + anchor)
        source = source.replace(anchor, anchor + "\n" + extra)

    insert("if (setupFetch && drop == null) {", """
                // Place a supported sand bank, a shallow water channel and a snow bank.
                for (int i = -1; i <= 10; i++) for (int j = -4; j <= 5; j++) {
                    int x = (int) Math.floor(sidePos.field_1352) + i;
                    int y = (int) sidePos.field_1351;
                    int z = (int) Math.floor(sidePos.field_1350) + j;
                    w.method_8501(new class_2338(x,y-2,z), class_2246.field_10340.method_9564());
                    var floor = i == 6 && Math.abs(j) <= 2 ? class_2246.field_10382
                            : i > 6 ? class_2246.field_10102 : class_2246.field_10491;
                    w.method_8501(new class_2338(x,y-1,z), floor.method_9564());
                }""")
    insert("fetchTicks++;", """
                if (fetchTicks >= 20 && fetchTicks < 130 && !delivered && fetchTicks % 4 == 0)
                    snap(mc, "footfall_" + fetchTicks + ".png");""")
    insert("deliveredTicks++;", """
                    if (deliveredTicks == 3 || deliveredTicks == 16 || deliveredTicks == 120)
                        snap(mc, "bank_" + deliveredTicks + ".png");""")
    return source


if __name__ == "__main__":
    root = lab.ROOT
    lab.microphone()
    stage = Path(tempfile.mkdtemp(dir=root / "build", prefix="footfalls-"))
    (stage / "build").mkdir()
    demo = stage / "tools/demo"
    demo.mkdir(parents=True)
    shutil.copy2(root / "tools/demo/fabric.mod.json", demo)
    probe = (root / "tools/demo/Probe.java").read_text(encoding="utf-8")
    (demo / "Probe.java").write_text(scene(probe), encoding="utf-8")
    lab.ROOT = stage
    try:
        temp = lab.run("probe")
    finally:
        lab.ROOT = root
    with (temp / "client.log").open("wb") as output:
        subprocess.run(["bash", "gradlew", "probeClient", "-PprobeDir=" + str(temp)], cwd=root,
                       stdout=output, stderr=subprocess.STDOUT, check=True, timeout=900)
    lab.check_client(temp)
