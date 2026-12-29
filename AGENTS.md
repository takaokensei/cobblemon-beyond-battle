# Agent instructions

Fabric mod for Cobblemon. Write code, comments, documentation, issues and PRs in English. What the player reads in the game is in English first, through a key in `en_us.json` with its translation in `pt_br.json`. Never write a message in the code. Command names and their options are only in English. Portuguese stays only where it is a feature: `pt_br.json`, the Portuguese orders the parser understands and their tests.

## Limits only the project owner can change

- Moves may hurt hostile monsters only, and the partner may answer a monster that hits its trainer, with a way to turn it off. Never players, animals, villagers or Pokémon.
- PvP, spreading fire and PP consumption stay off.
- Block and item changes are allowed only for the utilities in `docs/field-utilities.md` and for gathering wood and mining, off by default and under its rules.
- Test only in disposable instances. Never touch the player's worlds or main installation.
- Do not include third-party mods, models, textures or sounds, nor the assembled profile B. Use a manifest, official URL and hash.
- Do not change `reference/versions.lock.json` or `reference/test-deps.json` unless a task asks for it.
- Do not write to `main`, merge your own PR or commit credentials.

## Where things are

| Path | Contents |
|---|---|
| `src/main`, `src/client`, `src/test` | Server and rules, client presentation, domain tests |
| `tools/lab.py`, `tools/gametest/` | Setup, intent benchmark and GameTests |
| `tools/profiles.py`, `profiles/` | Packages A, B, C1 and C2 |
| `tools/blender/` | Loads Cobblemon models in Blender and exports clips |
| `tools/demo/` | Visual probe, separate from the JAR |
| `reference/` | GDD, decisions (`adr/`) and pinned versions |
| `docs/roadmap.md` | Product idea, status and next tasks |
| `docs/` | Milestone reports, test plan and evidence per version. Start at `docs/README.md` |

## Reuse first

Before building an animation, effect, sound, behavior or system, check what this repository, Cobblemon, Minecraft and compatible open source already offer. [docs/reuse.md](docs/reuse.md) has the order to look, an inventory of Cobblemon and the license rules. Build by hand only the gap that is left, and say in the PR what you reused and what was missing.

## Skills

They are in `.agents/skills/`, and `.claude/skills` points to the same folder. Read `companions` first, then the one that matches the task. When they disagree, this file and `companions` win: the community skills cover other versions too.

| Skill | For |
|---|---|
| `companions` | This mod: flow, traps, tests |
| `minecraft-modding`, `fabric-networking`, `fabric-mixins` | Mod code, packets, changing vanilla |
| `signature-move` | Body animation in Blender and spectacular effects in the Cobblemon style |
| `game-feel`, `game-ai` | Impact and rhythm of moves; following, choosing and moving |
| `sound-effects` | Designing, rendering and measuring sounds |
| `minecraft-testing`, `fabric-crash-debugging`, `debugging-and-error-recovery` | Tests, crashes, root causes |
| `code-review-and-quality` | Reviewing a PR. The author must not be the reviewer |

Sources, licenses and review status: [SOURCES.md](.agents/skills/SOURCES.md). When you learn something the hard way, propose it for `companions` in your PR text.

## Verify

Run the checks on your own machine. GitHub no longer runs it on each push, because its free minutes are limited, so do not start the workflow yourself. Do not ask the owner to compile on their PC.

Checks must not take longer than the feature. Run only what the change can break:

| When | What to run |
|---|---|
| Every PR | `prepare`, `build`, the Python tests, `A` and `client` |
| The change touches orders, phrases or voice | also `bench` and `voice` |
| The change touches field work, or trips | also `work`, or `trip` |
| Before a release, once | everything, with `WORK_SCENES=all`, `C1`, `C2`, `trip` and `profiles.py --comparators` |

- After a fix, run again only the check that failed and those that the fix can break. Do not start over.
- A rare failure in code that you did not touch does not block the PR. Run that check once more, write the test name and both results in the PR, and go on. It becomes its own task.
- Several ready PRs are tested together once, in one batch. A PR that fails leaves the batch, and the others merge.

Put the commit you tested and the last lines of each command in the PR. If something cannot run on your machine, name it and why in the PR.

**Mark the PR as ready for review when you judge that your work on it is over**, with `gh pr ready <number>` or the button on GitHub. Ready means that you have nothing left to do, not that every check could run. A check that your machine cannot run does not hold it back. Keep it as a draft only while you still work on it, or when a check fails because of your change.

The reviewer runs the checks of the table again on the batch combined with `main` before it merges.

```sh
python3 tools/lab.py prepare
./gradlew build
python3 -m unittest discover -v -s tools -p 'test_*.py'
python3 tools/lab.py A
python3 tools/lab.py client   # opens the real game without a screen and checks it
python3 tools/lab.py bench
python3 tools/lab.py voice
python3 tools/lab.py work     # six field work scenes in the real game. WORK_SCENES=all runs every one, WORK_SCENES=cook,soul picks scenes
python3 tools/lab.py trip     # far trips in the real game. TRIP_SCENES=birch,stone picks scenes, TRIP_FILM=1 also films every tick
python3 tools/lab.py C1       # and C2: other combat mods
python3 tools/profiles.py --comparators
```

On Ubuntu, the two client checks need these packages:

```sh
sudo apt-get install -y xvfb libgl1-mesa-dri libglx-mesa0 pulseaudio pulseaudio-utils
```

## DevEx traps and optional external tools

- Run `python3 tools/lab.py prepare` before `./gradlew build`: domain tests inspect the pinned `local/cobblemon.jar`.
- `MoveCatalog.kt` is the runtime source of truth; `ResourceConsistencyTest` verifies parity with `data/companions/companions/moves/*.json`, all resource JSON syntax, `sounds.json` subtitles, and `en_us`/`pt_br` key parity.
- `tools/lab.py` computes the expected GameTest count dynamically from `@class_6302` annotations in `tools/gametest/*.java` and prints log tails when a check fails or times out.
- If a shared CI or VM IP hits HTTP `429` from `repo.maven.apache.org`, pass a temporary `-I <init.gradle>` pointing at `https://maven-central.storage-download.googleapis.com/maven2/` locally instead of changing repository URLs in `build.gradle`.
- Optional external tools (not required for automated checks): **Blockbench** for editing Bedrock animations and checking locators (`special`/`mouth`), **RenderDoc** for inspecting OpenGL frames (`JetMesh`/Snowstorm blending), **Spark** for server-tick profiling inside disposable instances, and **`oggenc`** (`vorbis-tools`) only if running `tools/gen_sfx.py`. See [docs/ai-tooling.md](docs/ai-tooling.md) and `.mcp.json.example` for optional MCP setup (`minecraft-dev-mcp`, hybrid Blender MCP) and PR screenshot hygiene.

## Working in parallel

1. One task has one branch and one PR. The panel uses `ai/issue-<number>`. Outside it, open a draft PR first with `<!-- paths: ... -->` in its description, which reserves those paths. Start from the current `main` and record the base SHA in the issue.
2. Change only the paths declared in the issue. Before starting, check the files touched by open PRs.
3. If two tasks need the same file, do them in sequence. `Session.kt`, `FieldClient.kt` and `Network.kt` hold most of the logic, so changes to them go one at a time.
4. Each agent uses its own clone. After a merge, update and retest the PRs that depend on it.

## Reporting tests

The owner does not want to test every change. A change to the client or the action flow needs a passing `client` check, and the reviewer must open its screenshots. A manual test is optional, but never claim one that did not happen.

Always separate four categories: domain, server GameTest, automated client and manual in-game test. An automated capture is not a manual test, and sound nobody has heard is not validated. Say what was not tested. Store evidence in `docs/experiments/<version>/`.
