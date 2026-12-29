# Rock tunnels

With field work allowed on the server and enabled for the trainer, select a Rock partner. Aim at a stone wall at foot or eye height and press **G** or say **trabalha**. The side you target sets the direction. A stronger partner cuts farther, from two to five columns per order. Hard Stone or Rock Gem boosts strength. Aim directly at ore to use ordinary mining.

The server takes one column at a time, leaving a walkable floor. A blocked half stops both cuts. Only the natural block IDs in [rock.json](../../../src/main/resources/data/companions/companions/field_work/rock.json) are eligible. Stone bricks are safe. Plain stone placed by a player has the same ID as natural stone, so use claims to protect it.

## Automated G-key experiment

Run `python3 tools/tunnel/capture.py` after building the mod. To compare with the old behavior, pass `--baseline /path/to/main.jar` using a JAR built from `9e86e86`. Each experiment uses its own disposable world and camera setup. This is additional to the regular client and work checks.

| Mining on main | Tunnel on a three-deep wall |
| --- | --- |
| ![Twenty surface blocks removed](before.png) | ![Six blocks removed, with daylight through the passage](after.png) |

| Ore in the third column | Returning the four drops |
| --- | --- |
| ![Rock Slide exposes diamond ore](ore.png) | ![Four cobblestone delivered](delivery.png) |

These frames are from the first playable build. The final pass also checks clearance in front of both blocks and stages drops just outside the entrance when there is support, so wide partners can reach them.
