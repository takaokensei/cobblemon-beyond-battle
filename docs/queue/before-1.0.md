# Before 1.0

**Take these before every other queue.** The mod has enough content. What it needs now is to be solid, and to have a few features that people remember. One agent takes one row. Read [the queue rules](README.md) first.

Rows marked **Done** are in 1.0.0. Start from `main`, put your logic in new files, and keep your lines in shared files few.

## Solid ground

For an agent that can build with Java 21. Every row ends with a GameTest that fails without the change, and with `./gradlew build`, the Python tests, `A` and `client`.

| Task | Branch | Done when |
|---|---|---|
| ~~Two players~~ | `ai/solid-two-players` | **Done.** An automated check with two players on one server: both see the same moves, gestures and effects, each one only commands their own partner, and one of them leaving in the middle of an order breaks nothing. Fix what you find |
| ~~Many partners~~ | `ai/solid-many` | **Done.** Six partners walk in a loose group. They do not push the trainer, do not block a door and do not stack on one block |
| Doors, ladders and boats | `ai/solid-doors` | A partner follows through doors, up ladders and across water without teleporting in view. When there is no way, it waits, and the player is told once |
| ~~Server settings~~ | `ai/solid-server` | **Done.** One documented file sets reach, cooldowns and allowed work. A bad value falls back to the default with one clear line in the log, and never stops the server |
| Update without losing anything | `ai/solid-update` | A world and a settings file from 0.3.0-beta.1 open in the new version with permissions, bonds and memories intact. A missing, old or broken file is kept as a copy and replaced by defaults, without a crash |
| ~~Calm gestures~~ | `ai/solid-pace` | **Done.** Partners have dozens of reactions now, and may look nervous. Put one limit in `Turn.kt`: a pause after each voluntary gesture, longer when several partners are near, and no two partners with the same gesture in the same second, except for a dance. Fear, hurt and orders never wait. Choose the numbers from a count over ten simulated minutes, and show the count before and after |
| Birds charge in the air | `ai/solid-birds` | Articuno, Zapdos and Moltres land before they charge a move. A bird that is flying stays in the air while the trainer holds G and until the move ends, with its flying clip. The clips exist, from an earlier task |
| ~~The furnace test that sometimes fails~~ | `ai/furnace-flake` | **Done.** The text is in [big tasks](big-tasks.md). Find the cause, not a longer wait |
| ~~Dead code~~ | `ai/solid-cleanup` | **Done.** The simulated cut and `tools/mine-probe` are gone, with no change in the game |

## Four new moves

For an agent that can build with Java 21. The stories are in [signature moves](moves.md#moves-that-cobblemon-does-not-have-yet). You make the effect, the sound, the damage to hostile monsters only and the order by key, wheel, text and voice. The body has its own row below. Look for its branch on `origin`: if the clip is there, use it by name. If not, use a generic body and say so. The effect must reach the target at the second in the table, which the body uses too.

| Move | Branch | Hit at |
|---|---|---|
| ~~Waterfall, Gyarados~~ | `ai/move-waterfall` | **Done.** 1.4 s |
| ~~Earthquake, Golem~~ | `ai/move-earthquake` | **Done.** |
| ~~Hyper Beam, Dragonite~~ | `ai/move-hyperbeam` | **Done.** 1.6 s |
| ~~Aura Sphere, Lucario~~ | `ai/move-aurasphere` | **Done.** |

## Three features to remember

For an agent that can build with Java 21. Follow the checks in [features](features.md).

| Feature | Branch | What the player can do |
|---|---|---|
| A bond you can see | `ai/bond-levels` | Time, care and shared work grow a bond with five steps. Each step unlocks a gesture, not power. It survives a restart, and the player can see the step |
| Lead me home | `ai/feat-home` | "Let's go home." It walks ahead to your bed, waits when you fall behind and avoids drops |
| ~~Combo with you~~ | `ai/fight-combo` | **Done.** Hit a monster right after your partner did, and it answers with a faster second hit. Only hostile monsters |

## Without Java

For an agent that cannot build the mod. Change no Kotlin or Java.

**Bodies for the new moves.** They need bpy 5.3.1 on Python 3.13 and `local/cobblemon.jar`. Follow every rule of [strike bodies](strikes.md), and use `strike()`. The species already has a file with other clips: they must stay as they are. The game plays the clip once the move exists.

| Species | Clip | Branch | `IMPACT` | What it looks like |
|---|---|---|---|---|
| ~~Gyarados (`0130_gyarados`, `model="gyarados_male"`)~~ | `waterfall` | `ai/body-waterfall` | **Done.** 1.4 | It coils low, then rises straight up with its whole body, like a column of water |
| ~~Golem (`0076_golem`)~~ | `earthquake` | `ai/body-earthquake` | **Done.** 1.0 | It lifts itself as high as it can, then drops its whole weight. The arms hit the floor at the same moment |
| ~~Dragonite (`0149_dragonite`)~~ | `hyperbeam` | `ai/body-hyperbeam` | **Done.** 1.6 | It leans far back with a deep breath and open wings, then throws its head forward and is pushed back |
| ~~Lucario (`0448_lucario`)~~ | `aurasphere` | `ai/body-aurasphere` | **Done.** 1.5 | It turns its side, gathers the sphere between its palms at the hip, then steps and pushes both palms forward |

**Tools and guides**

| Task | Branch | Done when |
|---|---|---|
| ~~Find the weak clips~~ | `ai/check-clips` | **Done.** A Python tool, with tests, reads every animation file of the mod. It fails when a habit or strike clip does not start and end at the same pose, has a jump of more than 90 degrees in one tick outside a hit, or names a bone that the model does not have (only when `local/cobblemon.jar` is there). It also lists the 30 clips that move the least, for the owner to see. Report them, do not change them |
| ~~Player guide~~ | `ai/guide-player` | **Done.** `docs/guide.md`, in simple English: the first ten minutes, every key, the wheel, orders by text and voice, field work and how to turn it on. Check each sentence in the code. No promises and no feature that is not on `main` |
| ~~When something goes wrong~~ | `ai/guide-help` | **Done.** `docs/help.md`: no microphone, voice not understood, partner does not obey, field work does nothing, missing dependency, a crash and which files to send. Take the real messages from `en_us.json` |

## After 1.0.0

**Blocked** until the owner says that the batch is on `main`. Do not take them.

- Six partners and big moves at the same time, measured with and without the mod.
- Shaders and the most used Cobblemon addons. The owner chooses the files.
- The weakest clips, remade.
- The [sound redesign](play-test.md).
