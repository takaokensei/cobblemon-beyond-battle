# Help here

In a world that permits field work (`/companions work allow` for the owner),
send out a partner and use `/companions order ajuda aqui` at the center of the patch.
Like aimed work, this opts you into field work. You can walk around nearby.
Use `/companions stop` to end the assignment. Calling the partner, recalling it,
turning work off or leaving the 12-block area also ends it.

* Water partners water completely dry farmland, including soil under a crop.
* Grass partners harvest one ripe crop at a time and set one seed aside to replant.
  If the harvest would give no seed, the plant stays intact.
* Any partner can bring a visible, settled drop that fits in your inventory.
  Pickup comes first so the harvest can come back before another plant is cut.

While idle the partner waits near the original spot and checks a local patch
(up to six blocks along each horizontal axis) every two seconds. It rests for
a second after a job. Normal move cooldowns still apply. If a claim vetoes a
crop, other plants get a turn before it tries that spot again.

## Reproduce

Run `python3 tools/lab.py A` for the watering and later pickup, cancellation and
claim tests. Run `python3 tools/lab.py work` for the wheat scene. The same order
was sent to the main build and the helper build in separate disposable worlds.
Random crop growth was disabled in this scene.

![Before the order was supported](before.png)
![Working in the patch](working.png)
![After harvest](after.png)
