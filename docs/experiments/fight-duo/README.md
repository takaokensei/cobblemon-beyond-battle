# Two on one (Duo turn coordination)

Feature from `docs/queue/features.md` (`ai/fight-duo`).

## What the player can do

Send out two (or more) partners with defense allowed (`Defense.fights(player)`). When a strong hostile `Monster` (`maxHealth >= 20` or custom-named) is within 14 blocks:

- One partner takes the active turn while the second holds back at a flanking point (~4.2 blocks opposite the target), watching the monster.
- Turns alternate after the active partner lands a hit (with a 15-tick cooldown) or after 60 ticks (3 seconds).
- Check current state anytime with `/companionsduo status`.

## Safety

- Hostile `Monster` only; never affects players, animals, villagers, or Pokémon.
- Gated behind existing `Defense.fights(player)`.
- Zero block changes, zero extra damage or PP consumption.
- Clears on recall, disconnect, target death, or server stop.

## Checks run

- `DuoTurnTest` (domain policy tests)
- `DuoChecks`: `twoPartnersAlternateOnStrongMonster`
- `prepare`, `./gradlew build`, Python unittest (11/11), `A`, `client`
