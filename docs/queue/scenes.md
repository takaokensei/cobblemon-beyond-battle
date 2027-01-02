# Scenes and wild fights

For a stronger model that can build with Java 21, animate in bpy 5.3.1 and film the real game. Read [the queue rules](README.md) first. One agent takes one row. If one of these tools is missing, stop and report it: do not take a row.

**Only rows in a part marked Open are free.** The owner opens the next part after approving the films of the one before. An agent never opens a part.

## First: a fight with a wild Pokémon

**Open.** Branch: `ai/fight-wild`. It has priority over every scene. The idea is an episode of the anime: the trainer stays the trainer, calls the moves and the dodge, and the partner does the fighting. The player never controls the body of the Pokémon. Other mods do that already.

Build the smallest version that can be played for five minutes, to learn whether it is fun:

1. **Start.** A new game rule, `companionsWildFights`, off by default. With it on, aim at a wild Pokémon that is free and order an attack. It notices, turns, cries and accepts, or runs away if it is much weaker. One partner against one wild Pokémon.
2. **Numbers from Cobblemon.** HP, level, types, attack and defense of both sides come from the Pokémon themselves, and HP stays changed afterwards. Put the damage formula in one pure class with domain tests. A normal hit takes about a tenth to a quarter of the health of an equal opponent.
3. **It fights back.** It picks one of its own moves that we can already play, walks into range, shows a wind-up that can be read for at least 0.7 s, and attacks. Each move has a cooldown, longer for stronger ones.
4. **Dodge.** A new order, by key, wheel and voice: "dodge", "desvia". The partner steps aside. In time, the hit misses. The step has a cooldown.
5. **The end.** At zero HP the loser faints through Cobblemon. A beaten wild Pokémon stays down for some seconds, so that a Poké Ball can still be thrown. Experience comes through Cobblemon's own API. Recall, distance, death, disconnect or the order to stop end the fight at once, and the wild one calms down.
6. **On the screen.** One small health bar for each side, only during the fight. No menus.

**Never:** a player, a Pokémon that has an owner, an NPC trainer, or a wild Pokémon that is in a Cobblemon battle, sleeping in a pasture or held by another mod. Never start a Cobblemon battle at the same time. The server decides every hit. PvP, fire that spreads, block damage and PP stay off.

GameTests: starts only with the rule on, each target above is refused, HP changes on the right side, a dodge in time avoids the hit, one cooldown, faint, recall and disconnect in the middle, two trainers on the same target. Film one whole fight. In the pull request, say what felt slow or unclear.

Read `Defense.kt`, `fight/`, `Session.kt`, `Targeting.kt` and [reuse first](../reuse.md). Other mods have real-time fights too: read their public pages, copy nothing.

## Then: 20 scenes

A scene is a move that takes over the picture for four to five seconds: its own camera, sky, light and body. Four exist and the owner approved them: Gengar (`Umbra.kt`), Mewtwo (`Mindbreak.kt`), Dragonite (`Starfall.kt`) and Articuno (`Stillness.kt`). See them [on the wiki](https://takaokensei.github.io/cobblemon-beyond-battle/moves/) before you start. That is the level.

**What the owner already decided**

- No interface, clouds, rain or trainer in the picture. `Scenes.kt` does this for you.
- The effect has volume and lives in the world, drawn by a shader from the depth of the picture. An early black hole was rejected because it "looked like a PNG".
- It changes what the player sees of the world: the sky, the light, the ground. Particles over a normal meadow are not a scene.
- The body acts from the first tick to the last, with weight. A gesture of half a second in a scene of five was rejected.
- Style of Cobblemon: hard pixels and color steps. No rune circles, neon rings or lens flashes.
- Inspired by the series, never a copy of one of its shots, sounds or texts.
- Nothing flashes more than three times in a second over the whole screen. Blocks never change.

**What one scene is made of**

| Part | Where |
|---|---|
| The scene: clock, camera, uniforms | `spectacle/<Name>.kt`, a subclass of `Scene`. One line in the map and one name in the shader list of `Scenes.kt` |
| The picture | `shaders/core/<name>.fsh` and `.json`, with the shared `include/scene.glsl` |
| The body, 100 to 115 ticks | `tools/blender/<species>_<move>.py` with bpy 5.3.1, exported as `animation.companions_<species>.<move>` |
| The hit | `data/companions/action_effects/<move>_<species>.json`. The steps before the first one on the target add up to the hit in the table |
| The time the partner is busy | `SignatureScene.kt`, equal to the length of the clip |
| The move itself, when the table says *new* | Cobblemon has no effect for it. Add it to the catalog as Aura Sphere was, so that every species that knows it has a simple version |
| The test | One line in `SignatureSceneTest.kt`. Let it skip the two recordings when a scene has none |

**Sound comes last, with the owner.** Do not make or add audio. Without recordings a scene keeps the sounds of the move. In the pull request, give the ticks of the breath, the throw, the hit and the silence, so that the recordings can be made later. For a *new* move, use sounds that Cobblemon has.

**Proof.** Build, Python tests, `A` and `client`. Film the scene with `lab.py flame` at normal speed and in slow motion: on a meadow by day, at night, and in a narrow place. Look at the frames yourself and improve the scene at least twice. Also film a cancel in the middle, and check that the older effect plays with *move scenes* off. Put a sheet of frames and a video in the pull request, and leave it there. **Do not merge, and do not touch the wiki or its previews.**

### Part 1: Open

| Species | Move | Branch | Hit | The story |
|---|---|---|---|---|
| Mega Charizard X | `flareblitz` *new* | `ai/scene-charizard-x` | 72 | Blue fire leaks from its jaw. The world turns to night and only its flames light it. It wraps its wings around itself, becomes a blue comet, circles high above and falls on the target. The ground glows like glass. Read [Mega Showdown](#mega-showdown) |
| Greninja, Ash's form where it has it | `watershuriken` | `ai/scene-greninja` | 66 | Rain hangs still in the air. Every drop flies to its back and becomes one huge star of water that turns faster and faster. One throw, a cut through the whole picture, and then the rain falls |
| Pikachu | `thunderbolt` | `ai/scene-pikachu` | 64 | Cheeks spark, and dust and grass rise around it. The sky closes. It curls up, throws itself open, and for a moment the world is only black and yellow |
| Tyranitar | `stoneedge` *new* | `ai/scene-tyranitar` | 70 | A sandstorm swallows the sun. It stamps once, and silence. Towers of stone burst out of the ground in a line to the target, each one larger, the last one under it |

### Part 2: Closed

| Species | Move | Branch | Hit | The story |
|---|---|---|---|---|
| Rayquaza | `dragonascent` *new* | `ai/scene-rayquaza` | 78 | It climbs out of the picture, and the camera follows to the edge of space. A green line of light comes back through the clouds and opens a ring in them |
| Lugia | `aeroblast` *new* | `ai/scene-lugia` | 74 | The world sinks under a dark sea. It breathes in and the water is pulled to its mouth. A spiral of air opens a tunnel through the sea |
| Ho-Oh | `sacredfire` *new* | `ai/scene-hooh` | 74 | Dawn comes in a second. A rainbow opens behind its wings, every feather lights up, and fire of all colors falls slowly and then all at once |
| Zapdos | `thunder` | `ai/scene-zapdos` | 72 | Night falls and its wings are the only light. Small bolts climb from the ground to the clouds. One answer comes down, as wide as a house |

### Part 3: Closed

| Species | Move | Branch | Hit | The story |
|---|---|---|---|---|
| Moltres | `fireblast` | `ai/scene-moltres` | 72 | It folds its wings over a small sun. Air shimmers, shadows turn around it. The sun opens in five arms and rolls to the target |
| Garchomp | `earthquake` | `ai/scene-garchomp` | 68 | It dives into the ground. Only a fin runs through a trembling field. It breaks out under the target with the whole ground around it in the air |
| Gyarados | `hyperbeam` | `ai/scene-gyarados` | 76 | Black water to the horizon, and two red eyes in it. It rises higher than the picture. A white line cuts the sea in two |
| Gardevoir | `moonblast` *new* | `ai/scene-gardevoir` | 74 | It dances alone in the dark. The moon comes down behind it until it fills the sky. It gives it a soft push |

### Part 4: Closed

| Species | Move | Branch | Hit | The story |
|---|---|---|---|---|
| Metagross | `meteormash` *new* | `ai/scene-metagross` | 72 | Lines of light measure the field while it floats up. It folds its legs, glows and falls as a star of steel, claw first |
| Sceptile | `leafstorm` | `ai/scene-sceptile` | 70 | A forest grows around the target in the dark. It runs from trunk to trunk, only its eyes visible. The whole forest becomes blades |
| Blaziken | `blazekick` *new* | `ai/scene-blaziken` | 66 | Fire runs from its wrists to its feet. It jumps past the sun, hangs there as a shadow, and comes down with one burning heel |
| Infernape | `closecombat` | `ai/scene-infernape` | 72 | Its flame goes out. Silence. It lights again, white, and ten blows come as still pictures of fire, each from another side |

### Part 5: Closed

| Species | Move | Branch | Hit | The story |
|---|---|---|---|---|
| Zoroark | `nightdaze` *new* | `ai/scene-zoroark` | 72 | The world peels off like a stage set, and behind it is a red and black night. Five Zoroark stand around the target. Only one of them casts a shadow |
| Aegislash | `sacredsword` *new* | `ai/scene-aegislash` | 68 | A hall of stone and candles. It lowers the shield and bows. One line of light, and the picture slides apart along it |
| Volcarona | `fierydance` *new* | `ai/scene-volcarona` | 74 | Scales of fire fall like snow in the dark. With each beat of its wings they join into a larger ring, until a small sun closes on the target |
| Snorlax | `gigaimpact` *new* | `ai/scene-snorlax` | 76 | The funny one. It yawns, scratches itself, and jumps. It leaves the sky, its shadow grows over the target for far too long, and the ground answers with one wave. It falls asleep there |

## Mega Showdown

[Cobblemon: Mega Showdown](https://modrinth.com/mod/cobblemon-mega-showdown) has the model of Mega Charizard X. It is optional: our mod must start and work without it.

- **Try it:** `LAB_WITH=M python3 tools/lab.py client` runs the client checks with it, and `LAB_WITH=M FLAME_SPECIES="charizard mega_evolution=mega_x" FLAME_MOVE=flamethrower python3 tools/lab.py flame` films it. The versions are pinned in `reference/test-deps.json`, and the jar stays out of the repository. `profiles.py --comparators` builds profile M, for playing.
- **No GameTest run with it.** Mega Showdown 1.4 crashes a GameTest server by itself while starting (`GMAX_REGISTRY` is null). Write the GameTests without it.
- **Its license** allows mods that work next to it, and forbids copying its code. Its models and textures are CC BY-NC-SA 4.0. Copy nothing: no model, texture, animation or code, also not in a `.blend` file or a preview. Refer to what is installed.
- **The form.** A mega keeps the species `charizard` and has the aspect `mega_x`. Today `Scenes.kt`, `SceneVoice.kt`, `SignatureScene.kt`, `OfficialEffect.kt` and `AttackMotion.kt` look only at the species. The Charizard task adds one shared helper that returns `charizard_mega_x` for this form, and nothing changes for other partners. Normal Charizard gets the simple Flare Blitz.
- **Seen on January 2, 2027:** our Flamethrower clip fits its body: wings, neck and mouth are in place. Its fire is still orange. Blue fire for this form belongs to the same task.
