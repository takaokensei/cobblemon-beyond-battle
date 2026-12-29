# Experiment: Catch My Fall (`ai/feat-catch`)

## Problem
From `docs/queue/features.md`:
> A flyer or a Psychic type that is close slows a deadly fall. Long cooldown, and you see it dive

## Change
- **`CatchFallPolicy`** (`src/main/kotlin/dev/companions/life/CatchFall.kt`): Pure, Minecraft-free rules:
  - Rescuer: any partner with `canFly()` or `psychic` type.
  - Deadly fall: `!onGround`, `!inWater`, `!isFallFlying`, `!isCreativeOrSpectator`, `fallDistance >= 5.0`, `vy <= -0.35`.
  - Range: `<= 14.0` blocks. Cooldown: `1200` ticks (60 seconds). Active dive/cushion: up to `36` ticks. Safe fall speed: `vy = -0.18`.
- **`CatchFall`** (`src/main/kotlin/dev/companions/life/CatchFall.kt`):
  - Registered in `Companions.onInitialize()` via `CatchFall.register()`.
  - When a deadly fall starts, picks the closest ready rescuer partner, saves its `isNoGravity`, dives it visibly toward the trainer, clamps the trainer's downward speed to `-0.18`, resets `fallDistance` for both, and marks `hurtMarked = true` so the client receives the slowed fall immediately.
  - Flyers play `Gesture.SHAKE`, `CLOUD` + `SWEEP_ATTACK` particles, and `PLAYER_ATTACK_SWEEP`.
  - Psychic types play `Gesture.CURIOUS`, `PORTAL` + `ENCHANT` particles, and `AMETHYST_BLOCK_CHIME`.
  - Always restores `isNoGravity` and calls `Turn.done(actor)` on landing, water entry, timeout, recall, disconnect, or server stop.

## One-minute repro
1. Summon a flying partner (e.g. Pidgeot, Charizard) or a Psychic partner (e.g. Mewtwo, Gardevoir) in Survival mode.
2. Pillar up ~10 blocks and jump off with your partner nearby (`<= 14` blocks).
3. After falling 5+ blocks, the partner dives in with wind/psychic particles and sound, slowing your fall to a gentle drop with zero fall damage.
4. Immediately jumping again within 60 seconds does not trigger the rescue (cooldown).

## Safety
- Never changes blocks or items.
- Restores partner gravity on finish, recall, disconnect, and server stop.
- Audio is wired server-side; not heard in headless tests.
