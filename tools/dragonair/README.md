# Dragonair flight

Order **Dragonair, pega madeira** with a distant oak in sight. Watch for the neck to draw back before launch, a wave to travel to the last tail pearl during acceleration, and the head to lift as the body slows.

## Same order in Minecraft

Top row shows the original float on d39cdf3. Bottom row shows the new clips at the same camera ticks. The disposable worlds load terrain independently.

![Launch, acceleration and approach](comparison.jpg)

![Outbound flight, harvest and return](sequence.jpg)
Both runs logged `work chop fell done=4`, `TRIP delivered dragonair items=4 after=201` and `TRIP finished`. The probe counts oak logs in the player inventory.

## Motion study

Each pair of rows shows a side and a front view in Blender, sampled every three ticks through tick 15. The takeoff lasts 18 ticks, the boost 15 and the landing 21. Cobblemon uses water_swim in Dragonair's FLY pose. The offsets layer over that moving spine and return to zero so the native pose can continue. The existing floating sounds still apply.

![Takeoff, boost and landing in Blender](study.jpg)

## Reproduce

From the repository root, run the following with the lab prerequisites and Python with bpy 5.3.1 installed for the export step.

```sh
python3 tools/lab.py prepare
python3 tools/blender/dragonair_flight.py /tmp/dragonair-poses
./gradlew assemble
python3 tools/dragonair/film.py
```

The exporter reads the rig and texture locally from the pinned JAR. To film an existing build, skip the export. The camera uses a temporary copy of TripProbe with one oak in a cleared lane. It requires FLY, four oak logs delivered and a completed scene. See flight.log and run/screenshots inside the printed disposable world.
