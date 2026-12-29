"""Replay the field key with Shadow Ball, using a disposable copy of the flame camera."""
import subprocess
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
import lab


def scene(source):
    start = source.index("    // HYDRO_PROBE=")
    end = source.index("    private boolean entered;", start)
    source = source[:start] + """    private static final List<Scene> SCENES = List.of(
        new Scene("grass", "gengar level=60", new class_243(-3, 0, 6), new class_243(2.5, 0, 7), 116,
            "time set 6000"),
        new Scene("face", "gengar level=60", new class_243(1.2, 0, 4.4), new class_243(-3, 0, 2.6), 76,
            "time set 6000"),
        new Scene("wall", "gengar level=60", new class_243(3, 0, 6), new class_243(-2.5, 1.6, 8), 116,
            "time set 18000", "fill {-7 0 8} {6 5 8} stone_bricks", "setblock {4 0 7} lantern"),
        new Scene("husk", "gengar level=60", new class_243(-3, 0, 6), new class_243(2.5, 1, 7), 100,
            "time set 6000", "summon husk {2.5 0 7} {NoAI:1b,PersistenceRequired:1b}"),
        new Scene("cancel", "gastly level=60", new class_243(-3, 0, 6), new class_243(2.5, 0, 7), 76,
            "time set 6000"));

""" + source[end:]
    source = source.replace('THUNDER ? "thunderbolt" : HYDRO ? "hydropump" : "flamethrower"', '"shadowball"')
    anchor = "            if (tick > 60 &&"
    if source.count(anchor) != 1 or '"shadowball"' not in source:
        raise ValueError("Update the film for the new camera")
    return source.replace(anchor, """            // Put the partner back on its mark once, before the server receives G.
            // Free roaming can put it between the camera and the whole shot during setup.
            if (tick == 57) mc.method_1576().execute(() -> {
                var spot = base.method_1019(now.partner);
                partner.method_5808(spot.field_1352, spot.field_1351, spot.field_1350,
                    partner.method_36454(), partner.method_36455());
            });
            if (now.name.equals("cancel") && tick == 105)
                class_304.method_1420(class_3675.method_15985(259, 0)); // Backspace
""" + anchor)


if __name__ == "__main__":
    temp = lab.run("probe")
    source = (lab.ROOT / "tools/flame/FlameProbe.java").read_text(encoding="utf-8")
    (temp / "FlameProbe.java").write_text(scene(source), encoding="utf-8")
    init = temp / "camera.gradle"
    init.write_text("""gradle.projectsEvaluated {
    def root = gradle.rootProject
    root.tasks.named('compileFlameProbe').configure {
        setSource(root.file(root.property('probeDir') + '/FlameProbe.java'))
    }
}
""", encoding="utf-8")
    log = temp / "film.log"
    with log.open("wb") as out:
        subprocess.run(["bash", "gradlew", "-I", str(init), "flameClient", "-PprobeDir=" + str(temp)],
                       cwd=lab.ROOT, stdout=out, stderr=subprocess.STDOUT, check=True, timeout=600)
    text = log.read_text(encoding="utf-8", errors="replace")
    if "FLAME finished" not in text or text.count("official target move=shadowball") < 4:
        raise RuntimeError(f"Incomplete film. See {log}")
    last = text.partition("FLAME scene cancel")[2]
    if "official canceled move=shadowball" not in last or "event=contact" in last:
        raise RuntimeError(f"Cancellation failed. See {log}")
    print("Pictures in", temp / "run/screenshots")
