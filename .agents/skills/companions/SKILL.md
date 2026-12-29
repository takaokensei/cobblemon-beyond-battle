---
name: companions
description: Facts about this mod that no general skill knows - order flow, tick hooks, ranges, locators, sound events, move specs, tests and limits. Read first for any change in this repository, before the community skills.
---

# Companions, project facts

This file and `AGENTS.md` win over any other skill. The stack is fixed: Minecraft **1.21.1**, Java 21, Fabric, Kotlin, **Mojang mappings**, Cobblemon 1.8.4. Many community examples target 26.x, 1.21.11, NeoForge or Yarn. Translate them, never copy versions, and confirm names in the project's own sources. On 1.21.1 use `CustomPacketPayload` with `playS2C()` / `playC2S()`, `ResourceLocation` and `WorldRenderEvents`.

## Order flow (server decides, client draws)

`APPROACH → AIM → CHARGE → FIRE → REST`, plus `RETURN` for gathering, then `DONE`.

| File | Owns |
|---|---|
| `Companions.kt` | Commands, packets, partner choice, cooldown, tick hooks |
| `Targeting.kt` | What the trainer aims at, and entity safety |
| `Session.kt` | One running order: range, line, approach, turning, sync |
| `FieldAction.kt` | Pure rules, no Minecraft imports. Test here first |
| `Orders.kt` | Phrases, for text and voice |
| `FieldClient.kt`, `JetMesh.kt`, `FieldSoundController.kt` | Animation, particles, jet, sound |

- **Three ranges:** trainer aim (16), partner to target (`MoveSpec`), trainer to partner (22). Mixing them caused the "too far" errors. Approach instead of failing.
- **Two tick hooks:** `beforeEntityTick` (START) sets the brain's look target, `advance` (END) turns body, head and pitch. With only one, the AI undoes the turn.
- **`lookAngle` follows the body.** Use `AimGeometry.isAligned`, and leave `AIM` only after real convergence. Cobblemon holds the entity for about 20 ticks after it leaves the ball.
- Cancel works in every phase. Contact happens at most once.

## Reuse first

Cobblemon has animation, particles, sound and timing ready for most needs. Read `docs/reuse.md` before building any of them. `OfficialEffect.kt` plays official moves, and `OfficialMoveCatalog.kt` lists them: a new one is one line there.

## Look and sound

- For the custom Flamethrower, clip length equals `chargeTicks + emitTicks + restTicks` (20 ticks = 1 s). Head yaw stays 0 in the clip, since the look controller owns it.
- The jet starts at the `special` locator, then `mouth`. Bone names differ by species.
- Cobblemon effects (Snowstorm format) are referenced at runtime, never copied.
- Sounds: mono, OGG Vorbis, 44.1 kHz. Parts are `charge`, `ignite`, `loop`, `impact`, `tail`. No `impact` before contact or after cancel. `tools/gen_sfx.py` made the current ones.

## Traps

- The game reads move specs from `MoveCatalog.kt`. The JSON files are only loaded by tests.
- `FieldClient.kt` ignores official moves, because Cobblemon's packets draw them. It draws only Flamethrower and Cut.
- `EffectAnchor` is a hidden living entity. Skip it in every entity search.
- `NoAI` or a pre-rotated partner hides turning bugs.
- `Probe.java` and `FieldChecks.java` use intermediary names. `lab.py` checks the exact number of GameTests, so update it when you add one.
- A network channel has one receiver. The probe wraps the mod's.
- Changing phrases: undue actions in `lab.py bench` must stay at 0.

## Proof

`bash gradlew build` → `lab.py bench` → `lab.py A` → `lab.py client`. Open the client screenshots. A pass does not mean it looks good. Not covered: Windows, Cobbleverse, shaders, real microphone, how it sounds, two real players.
