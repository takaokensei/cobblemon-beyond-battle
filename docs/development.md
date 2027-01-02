# Build and test

Requires JDK 21, Python 3.10+, and the pinned Gradle Wrapper (`Gradle 8.14.3`, `Loom 1.11.8`, `Kotlin 2.2.20`):

```sh
python3 tools/lab.py prepare
./gradlew -Dfabric.loom.ci=true build
python3 tools/lab.py bench
python3 -m unittest discover -v -s tools -p 'test_*.py'
python3 tools/lab.py voice
python3 tools/lab.py A
python3 tools/lab.py client
python3 tools/lab.py work
python3 tools/profiles.py --comparators
```

Run `lab.py C1` and `lab.py C2` once before a release. They check that the mod still works next to CobbleStrike and Fight or Flight. `LAB_WITH=M python3 tools/lab.py client` does the same for Mega Showdown, in the real game. Everyday changes only need the checks in the table of [AGENTS.md](../AGENTS.md#verify).

Deliverables go to `build/libs/` and `build/profiles/` with `SHA256SUMS`. **Do not** install `fieldchecks.jar` or `fieldlabprobe.jar` in personal instances, and keep comparator profiles `C1` (CobbleStrike) and `C2` (Fight or Flight) separate from `A` and `B`.

On Ubuntu, the two headless client checks require:
```sh
sudo apt-get install -y xvfb libgl1-mesa-dri libglx-mesa0 pulseaudio pulseaudio-utils
```

`tools/gen_sfx.py` is kept as an optional procedural synthesizer (not bundled into the JAR; Flamethrower delegates to Cobblemon's own sound events via `sounds.json`). To test it offline into `build/`:

```sh
python3 tools/gen_sfx.py --out build/sfx-flamethrower --report build/sfx-report.json --verify
```
