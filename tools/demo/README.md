# Isolated measurement of the presentation

**Quick use:** after `./gradlew build`, run `python3 tools/lab.py client`. It creates the disposable folder, opens the game without a screen, gives two real orders, cancels the second one, checks the log and stores six screenshots. It needs `xvfb-run` on Linux and also runs in CI on every PR.

The probe is test code. The Companions JAR contains neither the probe nor the GameTests. The probe creates a block arena, changes the party and sends synthetic S2C frames **only in a disposable demonstration folder**. Do not load it in a personal installation.

With the build finished, run `python3 tools/lab.py probe` at the project root. This target prepares a temporary directory with the mods from A and the probe. It does not start the game or access credentials. To repeat with the 1.21.1 demo client and Fabric 0.19.5, select only that new folder as the game directory, use demo mode and add the JVM arguments `-Dfieldlab.disposableDemo=true -Dcompanions.trace=true`. The probe only runs in demo mode. Do not reuse the directory.

## Original capture flow

1. Create a demo world with native values and wait for the local player. Close the demo intro screen. The test does not change the game mode.
2. Create a small test track with one stationary partner, a face a few blocks away and a single client. The trial's trainer receives a level 40 Charmeleon with Flamethrower, only in that world.
3. Send two complete sequences and one interrupted at tick 18. The second sequence is the interrupted one. Record the position of `special`, the distance to the eyes and the number of active clips per client tick. The probe ends the test session after 390 client ticks.
4. Examine `logs/latest.log` for the FieldLab and PROBE lines. Sampling is per client tick. Multiple ticks can reuse a matrix if rendering lags. This probe does not measure performance, authoritative aim, creative mode validation, player commands or synchronization with another client.

The `class_*` and `method_*` names belong to the 1.21.1 intermediary namespace. The probe is compiled against the separate test copy. Never move this instrumentation mod to the main instance's mods folder.
