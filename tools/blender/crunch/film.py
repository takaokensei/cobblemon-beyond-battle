"""Use the disposable close-combat camera to film Crunch. Optional argument selects one scene."""
from pathlib import Path
import subprocess
import sys

sys.path.insert(0, str(Path(__file__).resolve().parents[2]))
import lab

world = lab.run("probe")
camera = lab.ROOT / "tools/closecombat"
source = (camera / "CloseCombatProbe.java").read_text()
start = source.index("    private static final List<Scene>")
end = source.index("    private boolean entered;", start)
scenes = [
    ("wall_day", "6000", True), ("wall_night", "18000", True),
    ("mob_day", "6000", False), ("mob_night", "18000", False),
    ("charged", "6000", True), ("cancel", "6000", True)
]
rows = []
for name, time, wall in scenes:
    if len(sys.argv) > 1 and name not in sys.argv[1:]:
        continue
    flags = ", ".join(str(b).lower() for b in (wall, not wall, name == "cancel", name == "charged"))
    rows.append(f'new Scene("{name}", "{time}", 0, {1.5 if wall else 1.0}, {3.5 if wall else 4}, {flags})')
if not rows:
    raise ValueError("No matching scene")
source = source[:start] + "    private static final List<Scene> SCENES = List.of(" + ", ".join(rows) + ");\n    private long sequence;\n" + source[end:]
source = source.replace("import java.util.List;", """import java.util.List;
import dev.companions.DirectOrder;
import dev.companions.OrderPacketKind;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;""")
start = source.index("            // Keep HUD")
end = source.index("    private void placeEye", start)
source = source[:start] + """
            if (base == null || mc.method_1576().method_3780() - sceneStart <= tick) return;
            tick++;
            lookPlayer(mc, now.aimX, now.aimY, now.aimZ);
            if (tick >= 20) placeEye(mc, now);
            if (tick == 50) {
                if (now.charged) {
                    send(OrderPacketKind.TRIGGER_PRIMARY);
                    send(OrderPacketKind.HOLD_PRIMARY);
                } else mc.field_1724.field_3944.method_45730("companions order Tyranitar, usa Crunch");
            }
            if (now.charged && tick == 102) send(OrderPacketKind.RELEASE_PRIMARY);
            if (now.cancel && tick == 88) send(OrderPacketKind.CANCEL);
            int age = tick - (now.charged ? 102 : 50);
            if (tick >= 42 && age <= 108) {
                snap(mc, String.format("bite_%s_%03d.png", now.name, tick - 40));
            }
            if (age >= 112) {
                mc.method_1504(mc.field_1724);
                if (scene + 1 < SCENES.size()) next(mc);
                else { System.out.println("CRUNCH finished"); mc.method_1592(); }
            }
        });
    }

    private void send(OrderPacketKind kind) {
        ClientPlayNetworking.send(new DirectOrder(++sequence, kind, "", 1.0f, false));
    }

""" + source[end:]
source = source.replace("machamp level=60 moves=closecombat", "tyranitar level=70 moves=crunch")
source = source.replace("CC scene ", "CRUNCH scene ").replace("-5.2, 2.0, 1.0", "-4.9, 1.55, 0.0")
source = source.replace("-5.0, 2.2, 1.4", "-4.9, 1.55, 0.0").replace("now.wall ? 1.25 : 0.95", "1.55")
(world / "CloseCombatProbe.java").write_text(source)
init = world / "camera.gradle"
init.write_text((camera / "scene.gradle").read_text().replace(
    "project.fileTree('tools/closecombat') { include '*.java' }", "new File(lab, 'CloseCombatProbe.java')"))
with (world / "crunch.log").open("wb") as log:
    subprocess.run(["bash", "gradlew", "-I", str(init), "closeCombatClient", "-PprobeDir=" + str(world)],
                   cwd=lab.ROOT, stdout=log, stderr=subprocess.STDOUT, timeout=750, check=True)
print(world / "closecombat-run/screenshots")
