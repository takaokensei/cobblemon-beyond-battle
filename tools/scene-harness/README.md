# Reusable Scene Harness

Before creating a new `tools/<feature>-field/` probe sub-mod with its own `fabric.mod.json` and `*Probe.java`, express the test scenes as a JSON file and run them through this single disposable harness:

```sh
python3 tools/lab.py scene --scene tools/scene-harness/examples/ghost.json
```

## Schema

Top-level fields:
- `suite` *(required)*: prefix for logs and screenshot filenames (`<suite>_<scene>_before.png`, `_result.png`, `_<tick>.png`).
- `worldName`: disposable world folder name (default `Scene_World`).
- `partner`: Cobblemon `PokemonProperties` string (e.g. `"gengar level=80"`). Can be overridden per scene.
- `partnerOffset`: `[x, y, z]` relative to trainer (default `[1.9, 0.0, 4.0]`).
- `fieldWork`: enable field work switches automatically (default `true`).
- `time`: world time tick (default `6000`).
- `keyCode`: GLFW key code pressed at `actionTick` (default `71` = `G`).
- `scenes` *(required)*: non-empty list of scene objects.

Per-scene fields:
- `name` *(required)*: unique scene label.
- `aim` *(required)*: `[x, y, z]` target relative to trainer origin.
- `setup`: list of server commands (`{x y z}` expands relative to trainer origin).
- `expect` *(required)*: condition passed to `execute if ...` (`@me` expands to player name).
- `count`: expected command result count (default `1`).
- Optional tick controls: `beforeTick` (`70`), `actionTick` (`80`), `shotRange`, `shotEvery` (`6`, `0` disables mid-action frames), `checkTick` (`270`), `resultTick`, `duration`.

## Unit Testing Specs

`tools/test_scene_spec.py` compiles `SceneSpec.java` against the cached Gson JAR and validates shipped example specs and error handling without launching Minecraft:

```sh
python3 -m unittest discover -v -s tools -p 'test_*.py'
```

Existing feature-specific probes (`ghost`, `fairy-field`, `work`, etc.) remain untouched here so open PRs stay conflict-free; migrate them onto JSON specs once in-flight PRs land.
