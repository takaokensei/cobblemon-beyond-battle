# Fixes from the play tests

The owner played `4e9beeb` on Windows on December 28, 2026. These come before new gestures, poses and sounds: a player already saw them. For a stronger model, except the rows marked *small*. Read [the queue rules](README.md) first.

On December 29 the owner played the second batch (`43e9251`). Pikachu danced to a jukebox in the rain, and the rest of what was tried worked, except the two problems below.

**What worked, keep it:** Squirtle's Water Gun and Hydro Pump, the charge bodies of Greninja and Luxray, and the farm.

## From the third play test

| Fix | Branch | What the owner saw, and where to start |
|---|---|---|
| Taking turns must attack | `ai/fix-duo-turns` | **Do this first.** With two partners out, the turn changes but the partner does not get to attack the enemy. In `fight/DuoTurnCoordinator.kt` nothing gives the active partner an attack: the code only stops the waiting one, every 10 ticks. A hit also seems never to end the turn, because `AFTER_DAMAGE` compares the entity's UUID with the Pokémon's (`activeId` is `pokemon.uuid`). And 20 health counts as strong, so every zombie starts it. The active partner must walk in and use its best move through `Defense`, the swap comes after the hit, and an order of the trainer wins. Test with real damage from both partners, not only the state |

## Moves

| Fix | Branch | What the owner saw, and where to start |
|---|---|---|
| Ice Beam with weight | `ai/fix-ice-beam` | **Done.** A thick beam with cold mist, growing ice and frost that stays, for every species with the move |
| Zapdos worthy of its name | `ai/fix-zapdos-bolt` | **Done.** A clip, wings that discharge and strikes from the sky. Thunder uses them too: it is the move a wild Zapdos knows, and only Thunderbolt had our effect |
| Big bodies, big moves | `ai/fix-move-scale` | Compare every move that has a renderer of ours between a small and a large species, in one film. Fix the ones where the large one looks weak |
| Charge bodies in the air | `ai/fix-hold-flying` | **Clips done, not seen in play.** The three birds have flying clips. In the film they landed before the charge, so the flying ones never showed. Make a bird that is flying stay in the air while G is held, and film it |

## Life in the world

| Fix | Branch | What the owner saw, and where to start |
|---|---|---|
| Gestures that nobody sees | `ai/fix-happy-gesture` | **Done.** `Gesture.kt` has hop, lean, shake and dance clips that move the body, head and tail of any species. Always use it instead of a named `happy` or `sad` |
| A real dance | `ai/fix-dance` | **Done.** Five dances by body shape, on one beat for everyone near, for as long as the disc plays |
| Rain you notice *small* | `ai/fix-rain` | After the first row. Only Water, Grass and Fire react, once per rain. Every type gets an answer that shows in the body, and it comes back while it rains |
| The edge of the water | `ai/fix-water-edge` | Standing by the water changed nothing. `Mirror.kt` needs a still partner within 3.5 blocks of a source block and lasts two seconds. Make it walk to the edge, lean over and stay |
| The open chest | `ai/fix-chest` | *Small.* It cries and nothing else. It should come closer, stretch its neck and look inside |
| It sleeps too much | `ai/fix-sleepy` | **Done.** The nap comes after a random one to four minutes, sooner at night and for sleepy natures, with a small action before it |
| Eye contact and petting | `ai/fix-touch` | Worked "more or less". The three places must feel different at a glance |

## The farm as a team

The owner liked the farm and wants an ecosystem: each partner does the part that fits it, and together they run a field.

| Feature | Branch | What the player sees |
|---|---|---|
| Roles on one field | `ai/farm-team` | **Done.** Jobs, no shared blocks, and the wheel shows who does what. Tilling and sowing are only assigned: the rows below make them real |
| Golem opens the field | `ai/farm-till` | **Done.** The wheel gives Golem the job, but no code does it. Ground and Rock types turn the soil next to the field into farmland, one block at a time, up to a size the trainer sets, and only where water reaches |
| Venusaur sows | `ai/farm-sow` | **Done.** Grass types take seeds from the chest and plant every empty farmland block |
| Blastoise waters | `ai/farm-water` | **Done.** Water types keep the whole field wet, with a wide spray instead of block by block |
| Scyther harvests | `ai/farm-scythe` | **Done.** Scyther gets "carry", because `assignRoles` in `FarmTeam.kt` looks only at types, and `Helping.kt` lets only Grass types harvest. Choose the job by body and moves too. Fast partners with blades cut a whole row of ripe crops in one dash |
| Someone carries | `ai/farm-carry` | **Done.** A partner with free hands takes the harvest to the chest |

## Sound

A full sound redesign comes after these. The worst ones first.

| Fix | Branch | What the owner heard |
|---|---|---|
| Garchomp's moves *small* | `ai/fix-sound-garchomp` | "Very bad". Bulldoze needs a deep hit, earth that cracks along its path, and no high noise |
| Snorlax's Body Slam *small* | `ai/fix-sound-snorlax` | "Okay". Heavier: air before the fall, then a low and short boom |
| Sound redesign | `ai/sound-redesign` | **Blocked** until the owner starts it. One mix for all moves: gathering, throw, travel and hit |

## Unstable GameTests

In the check `A`, about half of the runs fail one or two of these, and a repeat passes. Branch `ai/stable-gestures-tests`. Fix the tests, not the game, unless you prove that the game is wrong.

- `DanceChecks.partnersDanceOnBeat...` and `MindChecks.hurtComfortProtectAndObey` fail together. Their arenas were 13 blocks apart, and the monsters of one seem to alert the partners of the other. Give them separate batches.
- `LifeThunderChecks.closeStrike...`, `HeatRestGameTest.hotRestStarts...` and `MindChecks.firePartnerRests...` need a partner that stands still, and it may be strolling. Stop its walk before the event.
- `WelcomeBackGameTest.welcomeRunsAndJumps` and `WorkChecks.partnerDefendsItsTrainer` failed once each. Cause unknown.
