# Telekinesis (Lift from afar)

Feature from `docs/queue/features.md` (`ai/feat-telekinesis`).

## What the player can do

With a Psychic-type partner out and field work allowed, run `/companions lift` (and `/companions lift cancel` to stop).

The partner lifts an aimed drop (or the nearest drop within 16 blocks, preferring drops over lava or air gaps) along a smooth arc with `LIFT_HEIGHT = 1.6`, emits `PORTAL`/`WITCH` particles and `AMETHYST_BLOCK_CHIME`, and delivers the real `ItemEntity` to the trainer.

## Safety

- Behind both `companionsFieldWork` game rule and the player's field-work switch.
- Checks `VanillaProtectionHook.canActAt(..., mutatesBlock = false)` and `CarriedDrop.companionsAllows`.
- Keyed by `actor.pokemon.uuid` so separate partners never collide.
- Moves the real `ItemEntity` (no shadow stacks, no cloning). Temporarily disables gravity and restores original `isNoGravity` + pickup delay on finish, cancel, recall, disconnect, timeout, or server stop.

## Checks run

- `TelekinesisTest` (arc math, progress clamping, Psychic type filtering)
- `TelekinesisChecks`: `psychicLiftsDropAcrossGap`, `nonPsychicRefusedTelekinesis`, `cancelTelekinesisRestoresGravity`
- `prepare`, `./gradlew build`, Python unittest (11/11), `A` (95/95), `client`
