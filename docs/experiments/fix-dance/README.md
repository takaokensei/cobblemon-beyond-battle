# Partner Dance to Music (`ai/fix-dance`)

Partners near a playing jukebox now dance continuously on the beat for as long as the disc plays, using five Blender-authored looping clips selected by body shape (`AttackMotion.body(species)`): `biped`, `quadruped`, `flying`, `floating`, and `serpentine`.

> **Dependency note:** `ai/fix-happy-gesture` is not on `origin/main` yet, so instead of referencing Cobblemon's missing `happy` poser name, this branch ships dedicated looping clips in `src/main/resources/assets/companions/bedrock/animations/companions_dance.animation.json`.

## Reused vs built

- **Reused:** Cobblemon `BedrockAnimation` (`"loop": true`), `BedrockActiveAnimation` (`enduresPrimaryAnimations = true`, `startedSeconds` beat-phase anchor), `BedrockAnimationRepository.tryGetAnimation`, `AttackMotion.body(species)`, `Turn.take` / `Turn.hold` / `Turn.done`, `PartnerMind.yieldToOrder`, `PartnerMood`, `PartnerOrder.ready`, vanilla `JukeboxBlockEntity.songPlayer`, vanilla `ParticleTypes.NOTE`, and `tools/blender/pokemon.py`.
- **Built:**
  - `src/main/kotlin/dev/companions/DancePolicy.kt` — pure 120 BPM timing, range (`12` blocks jukebox, `32` blocks viewer), and body-shape style mapping.
  - `src/main/kotlin/dev/companions/DanceToMusic.kt` — continuous server-side loop + `companions:dance_v1` S2C payload (defined and registered in-file without editing `Network.kt` or `Companions.kt`), beat-synced `NOTE` pulses visible from 10+ blocks away, `actor.navigation.stop()` while dancing, and clean stop on silence, range exit, order, mood change, recall, death, or disconnect.
  - `src/client/kotlin/dev/companions/PartnerDance.kt` — client receiver attaching the looping clip with `enduresPrimaryAnimations = true` and a stored `anchorSeconds` beat reference so re-attaches never drift off-beat.
  - `tools/blender/partner_dance.py` — Blender 5.3.1 script authoring and exporting the five 2.0 s (40-tick, 120 BPM) looping clips.

## Evidence

### 1. Blender 5.3.1 preview (pass 2)

Rendered with `~/bpy/bin/python tools/blender/partner_dance.py` against `local/cobblemon.jar` models (`0025_pikachu` / `pikachu_male`, `0133_eevee` / `eevee_male`, `0018_pidgeot`, `0092_gastly`, `0148_dragonair`) at ticks `0, 5, 10, 15, 20`:

![Blender 5.3.1 preview contact sheet](blender_preview.png)

### 2. Real game capture (10.5 blocks away)

Captured with a disposable client probe (`DanceProbe`, kept outside the repo) spawning all five body shapes beside a jukebox playing `music_disc_cat`, viewed from ~10.5 blocks away (`before` at `t=20`, `music_on` at `t=24`, `beat 1` at `t=44`, `mid-hop` at `t=49`, `beat 2` at `t=54`, `long loop` at `t=84`, `music_off` at `t=89`, `stopped` at `t=104`):

![In-game dance contact sheet viewed from 10.5 blocks away](ingame_dance.jpg)

Key log lines from the second `DanceProbe` run (after adding `actor.navigation.stop()`, `enduresPrimaryAnimations = true`, and `anchorSeconds`):

- Exactly **5** `FieldLab dance start` lines (`biped`, `quadruped`, `flying`, `floating`, `serpentine`) and **zero** duplicate re-attaches during the loop.
- `DANCE_PROBE still_dancing_t84 dancing=5/5 pikachu=biped eevee=quadruped pidgeot=flying gastly=floating dragonair=serpentine` (60 ticks / 3.0 s after `music_on`, well past a 40-tick one-shot loop).
- Exactly **5** `FieldLab dance stop` lines when the disc ejected.
- `DANCE_PROBE after_stop_t104 dancing=0/5 pikachu=null eevee=null pidgeot=null gastly=null dragonair=null`.

## Verification categories

- **Domain:** `DancePolicyTest` ran inside `./gradlew build` (all 5 styles + fallback, beat phase wrapping, note pulse grid, `>= 10` block ranges).
- **Server GameTest:** `DanceChecks.partnersDanceOnBeatWhileJukeboxPlaysAndStopWhenSilent` registered in `tools/gametest/fabric.mod.json` and run via `python3 tools/lab.py A`.
- **Automated client:** `python3 tools/lab.py client` plus the disposable `DanceProbe` capture above.
- **Manual in-game / audio:** Not performed. Sound playback and visual feel in a live player session have not been tested by a human.

## Known limits

- In the `DanceProbe` capture, Gastly drifted forward before `music_on` at `t=24` (closer to the camera than the other four), then held position throughout the dance.
- Note particles and clip sync share a fixed 120 BPM grid (`10` ticks/beat, `40` ticks/bar); individual music discs vary in real tempo.
- `ai/fix-happy-gesture` is not merged on `main` yet, so these clips do not integrate with Cobblemon's `happy` reaction poser.
- Sound was not listened to on this headless VM.
