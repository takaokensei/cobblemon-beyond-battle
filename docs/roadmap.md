# Roadmap

The idea: Pokémon feel alive outside battle. They follow you, attack what you point at (mobs, players or blocks), gather things and bring them to you, by key, text or voice.

## Where we are

| Idea | Status |
|---|---|
| Order an attack on a block or mob | Works for Flamethrower, Aura Sphere and 126 moves with Cobblemon's own effects, as a visual effect without damage |
| Turn, open the mouth, jet from the mouth | Works in the automated client. Charmeleon and Charizard have their own clips |
| Simple keys and cancel | Backspace and `/companions stop` cancel. Text and voice also recognize negated move and gathering verbs, such as “não dispare” and “não colete” |
| Fetch and follow | **Done.** Aim at the ground and say or type `busca`. The partner carries one visible stack per trip and hands it over. [Controls and limits](Windows.md#partner-orders) |
| Follow the trainer | `vem` calls the partner once, `fica` holds its position and `segue` follows a moving trainer |
| Gather wood, stone and ore | Any partner finds the nearest one as far as the world is running, up to 160 blocks, goes there and brings it back. Flyers fly, the others run up to 96 blocks. Off by default, like the other field work |
| Many moves | Any partner can perform the listed moves it knows, by name or with the order key. [List](../src/main/kotlin/dev/companions/action/OfficialMoveCatalog.kt) |
| Field work | **Done** across 16 data packs (universal wood felling & mining, plus Fire, Water, Grass, Electric, Poison, Dragon, Dark, Fairy, Fighting, Ghost, Ground, Ice, Rock, Steel), off by default. [How to use it](field-utilities.md#using-it) |
| Voice | Works with a real microphone, and accepts natural phrases. Not played by the owner since that change. [Voice](voice.md) |
| Damage | Approved for hostile monsters only, with automatic defense of the trainer. In progress |
| Players as targets, real fire | Off, waiting for an owner decision |

## First play test

The owner played `00d60ff` on Windows on December 27, 2026, and is happy with the result overall. Bulbasaur harvesting and growing a tree, Pikachu on a copper bulb, Squirtle on a cauldron, Charizard on a campfire and the order wheel all worked. What still holds the mod back:

| Bottleneck | Who |
|---|---|
| Voice needs exact and very clear phrases, and loses the first word | Done in #64, waiting for the owner to play it |
| Squirtle waters one block and it dries at once | Done in #64, waiting for the owner to play it |
| Partners do not fight back when a monster attacks | Done in #66, waiting for the owner to play it |
| "Corta a árvore" only simulates. Wood must really be cut and delivered | Done in #67, waiting for the owner to play it |
| Charizard folds over itself when it lights a campfire at its feet. Its own `special` clip bends the torso and neck about 70° and the look at the target adds up to 45° more, which probably is the cause | Probable fix in #66, not seen in the game yet |
| The order wheel looks dated, and its help line overlaps the hotbar | **Done**, [#68](experiments/radial-orders/) |
| Partners cannot help on their own, as in Palworld | **Done**, item 3 |
| Many messages on the screen are still in Portuguese | **Done** (`en_us.json` + `pt_br.json` keys); commands and parser phrases stay Portuguese |
| "Squirtle, minere pedra" was not understood, and trees farther than 12 blocks were not found | Done with the far gathering, waiting for the owner to play it |
| The new Flamethrower is very good, and the other moves look weak next to it | Seven types are done. The rest is **free**, item 1 |
| The reply lines and the voice transcription box still look experimental | [Partner replies and voice meter](experiments/partner-answers/) implemented, awaiting player feedback |

## Second play test

The owner played `4e9beeb`, with 64 pull requests joined, on December 28, 2026. Water Gun, Hydro Pump, the charge bodies of Greninja and Luxray, and the farm were liked. Every problem has a task in [play test fixes](queue/play-test.md):

- **Done.** Ice Beam and Zapdos looked much weaker than Pikachu.
- **Done.** Partners fell asleep in seconds, every time.
- Dancing, rain and the chest showed nothing, because the animation that they asked for does not exist. **They have visible gestures now.** Each one, and the water's edge, still has a task to make it better.
- The sounds of Garchomp and Snorlax are weak. A sound redesign comes later.
- New: a farm run by a team. **Sharing the jobs is done.** Next: Golem tills, Venusaur sows, Blastoise waters and Scyther harvests.

## Third play test

The owner played `43e9251`, with 45 more pull requests, on December 29, 2026. The dance works, and most of what was tried works.

- **Done.** Two partners that take turns did not attack.
- **Done.** The farm team has real work for Golem, Venusaur, Blastoise and Scyther.
- New moves that Cobblemon does not have, with **[Surf](queue/big-tasks.md#surf) first**, then Waterfall, Earthquake, Hyper Beam, Aura Sphere, Moonblast and X-Scissor.

## Version 1.0

Every open pull request was joined for 1.0.0. The [changelog](../CHANGELOG.md) says what is in it. Still open from [the list before 1.0](queue/before-1.0.md): doors, ladders and boats, a check of old worlds and settings, Earthquake, Aura Sphere, bond levels, and "lead me home".

## Before 1.0

The mod has enough content for 1.0. What it needs is [this short list](queue/before-1.0.md): two players, servers, updates, calmer gestures, four new moves and three features. After it come weeks of play by other people without a crash. The rest of the queue can wait for later versions.

## Feature queue

**The work that agents claim now lives in [the queue](queue/README.md)**, with about 320 tasks: [life in the world, sound and help](queue/small-tasks.md), [species habits](queue/habits.md), [strike bodies](queue/strikes.md), [new features](queue/features.md), [signature moves](queue/moves.md), [big tasks](queue/big-tasks.md) and a short list of [charge poses](queue/charge-bodies.md). The list below is the history and the general direction.

Look for what already exists before building: [reuse first](reuse.md).

Agents take the first item that is not done, not in an open PR and not blocked by files another PR has reserved. Each item ends in something the player sees. Mark it as done in the PR that delivers it. How it should feel is in the `<taste>` block of the [prompt](autonomous-prompt.md).

1. **Signature moves:** one spectacular move per type at the level of [Flamethrower](experiments/flamethrower/README.md), one per PR. Done: Fire, [Electric](experiments/thunderbolt/README.md), [Water](experiments/water-gun/README.md), [Grass](experiments/solar-beam/README.md), [Ice](experiments/ice-beam/), [Ghost](experiments/shadow-ball/README.md), [Psychic](experiments/mewtwo-psychic/README.md), [Poison](experiments/sludge-bomb/README.md), [Fairy](experiments/disarming-voice/captures.md), Dark ([Crunch](experiments/tyranitar-crunch/)) and Steel (Bullet Punch). [Mission](autonomous-prompt.md#missions)
2. **Done.** [Modern order wheel](experiments/radial-orders/). Hold Y, point and release. Orders and moves share a ring around the partner and field switch.
3. **Works on its own:** **Done** for watering, harvesting and bringing drops ([help here](experiments/help-here/README.md)). It is on the wheel, and Fire partners cook dropped food and feed idle furnaces ([pictures](../tools/work/proof/README.md)). Smokers are still free.
4. **Done.** [The partner answers](experiments/partner-answers/). Look for a question bubble when an order is unclear. Hold V for a live microphone meter.
5. **English first:** **Done** for player-facing messages (all routed through `en_us.json` with `pt_br.json` parity). Typed and [spoken](voice.md) orders work in both languages.
6. **Done.** [A mind of its own](experiments/partner-mind/). Off duty, partners act on curiosity, energy, affection and boredom. Nature, friendship, praise and recent threats change their choices.
7. **Everyone travels in style:** every flyer has takeoff, boost and landing clips. Gallop and swimming clips are still free. [Mission](autonomous-prompt.md#missions)
8. **Done.** [Names by ear](experiments/names-by-ear/README.md). Voice recognizes 36 species when they are out.
9. **Done.** Build: Fighting, Rock, Steel and Ground.
10. **Sleep and mood:** done. Hurt, loneliness and anger show in the body, with a stamp and a lowered head ([partner-emotions](experiments/partner-emotions/proof.md)). Next: gestures for bodies without matching legs.
11. **Sky and frost:** Bug, Normal and Psychic. Ice and [Flying](experiments/gust-harvest/) are done.
12. **Done.** Strange crafts: Poison, Ghost, Dark, Dragon and Fairy.
13. **In the saddle:** mining and utilities while riding.
14. **Richer sound:** variants for each move, distance and material of the impact.
15. **And more:** furnaces, curing status, weather and species tricks, from [the list](field-utilities.md#and-more).
16. **Charged moves:** done for every move. Hold G for up to two seconds for a stronger hit, up to 60% on hostile monsters only. The server measures the time. Pikachu has a body animation for the wait and its Thunderbolt grows. Next: a bigger strike for the other partners with their own moves. Wait poses are only for popular species. Charizard and Charmeleon have their own wait too ([charged-flame](experiments/charged-flame/README.md)), and so do Machamp, Blastoise, Gengar, Mewtwo ([charged-trio](experiments/charged-trio/README.md)), Scizor, Tyranitar and Gardevoir.
17. **Partner voices:** open, for Pikachu and other favorites. The partner calls out while the trainer holds G and shouts at the release, like "pikaaaa" and "chuuuu". The playback works in branch `ai/partner-voice` (hold, release, louder with more charge), but its stretched Cobblemon cry was rejected by the owner because it has no syllables. It waits for new recordings, which the owner will make with AI: two parts per species, a held vowel and a shout. Never clone a voice actor or use anime audio, and note the tool and its license for each file. Do not merge the branch with the old sound.

**Done:** fetch and follow, mining, far gathering, 126 moves, camp and farm, attack bodies, [glow](experiments/partner-glow/), shared gaze and [nap](experiments/partner-nap/README.md), [items in the hand](experiments/hand-carry/README.md), send-out and milestone reactions, voice inside the mod.

**Waiting for the owner:** players as targets, and fire that spreads.
