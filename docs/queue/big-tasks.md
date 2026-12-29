# Big tasks

For a stronger model: complete moves, code and hard bugs. One agent takes one section. Read [the queue rules](README.md) first.

Every section needs `./gradlew build`, the Python tests, `A` and `client`, as in AGENTS.md, plus a film from the real game. If something is missing on your machine, say so in the pull request, and the reviewer runs it.

## Surf

Branch: `ai/move-surf`. **Take this one first: the owner asked for it.** It should be a lot of fun to use.

Cobblemon 1.8.4 has no effect, sound or particles for Surf, and the move is not in our catalog, so everything is ours: the catalog entry, the timing, the wave, the sound and the bodies.

1. **The wave.** Hold G and water gathers under the partner and lifts it. Release, and a wave as wide as the charge rolls forward along the ground, with a curling crest, foam and spray. It climbs one block, falls down steps, breaks against a wall and leaves the ground wet for a moment. A tap makes a knee-high ripple, and a full charge a wave taller than the trainer.
2. **The ride.** The partner surfs on its own wave and slides out at the end. Lapras and Blastoise are the first bodies, made in Blender. Every other species that knows Surf gets a general pose that still looks right.
3. **The hit.** It pushes hostile monsters along with it, and each one is hit once. Damage follows the same rules as our other moves. It puts out fire on monsters.
4. **Limits.** No water block is ever placed and no block changes. Players, pets and other partners are not hit or pushed. The number of sprites has a cap: see `SpriteBudget.kt`.
5. **Second pull request, `ai/feat-surf-ride`:** the trainer rides the partner and surfs along, on land for a short run and on water for longer.

Study `HydroPump.kt`, `Bulldoze.kt` and `PsychicWave.kt` first. New file: `spectacle/SurfWave.kt`. Film a tap, a half and a full charge, on flat ground, over steps and against a wall.

## Pidgeot: Gust

Branch: `ai/pidgeot-gust`

Build the Flying type signature move: Pidgeot's Gust.
1. Body, made in Blender and exported to src/main/resources/assets/companions/bedrock/animations/companions_pidgeot.animation.json as animation.companions_pidgeot.gust, plus .hold (5.6 s, full strength at 2 s) and .release (0.35 s) for the charge with G. Pidgeot rises on its legs, opens the wings wide and beats them twice, the second time with all its strength. Feathers and tail answer late.
2. Effect: new file GustWave.kt: a readable front of wind drawn with pixels, dust and leaves, which travels to the target, breaks against it and rolls around it. It grows with CastFrame.power. Study PsychicWave.kt first.
Kotlin you may change: the new file src/client/kotlin/dev/companions/spectacle/GustWave.kt and one register line in FieldWorkBadge.java. Keep the takeoff, boost and landing clips of Pidgeot exactly as they are.
Load the model with Pokemon(jar, "0018_pidgeot", "ground_idle") from tools/blender/pokemon.py. The game finds all three clips by name. Take the impact tick from the log line "official start move=... impact=...".

**Style:** the approved Flamethrower is the level. Hard pixels, Cobblemon's own sprites and color steps. No rune circles, neon rings, smooth ribbons or soft glow. A new effect on a still body is a failure. No real block changes.
**Rules**

- Nothing sinks into the floor. Check the lowest cubes and any flat plane at y = 0 in every frame.
- Half charge (1 s) and full charge (2 s) must look clearly different, and the body must stay alive from 2 s to 5 s.
- The last key of hold keeps the full pose and the full scale. Release starts exactly from it.
- Limbs arrive after the chest, each at its own moment. No holes between parts and nothing cuts through the body.
- Render previews, LOOK at them and improve the pose at least twice. A stiff or barely visible pose is a failure.

## Ariados: String Shot

Branch: `ai/ariados-stringshot`

Build the Bug type signature move: Ariados's String Shot.
1. Body, made in Blender and exported to src/main/resources/assets/companions/bedrock/animations/companions_ariados.animation.json as animation.companions_ariados.stringshot, plus .hold (5.6 s, full strength at 2 s) and .release (0.35 s) for the charge with G. Ariados plants its legs one after another, lifts the abdomen, jerks and shoots, then pulls the thread tight with its front legs.
2. Effect: new file StringWeb.kt: several pale pixel threads fly in uneven arcs, stick to the target and pull into a small web that sags and fades. It grows with CastFrame.power. It only looks sticky: no slowness and no blocks.
Kotlin you may change: the new file src/client/kotlin/dev/companions/spectacle/StringWeb.kt and one register line in FieldWorkBadge.java.
Load the model with Pokemon(jar, "0168_ariados", "ground_idle") from tools/blender/pokemon.py. The game finds all three clips by name. Take the impact tick from the log line "official start move=... impact=...".

**Style:** the approved Flamethrower is the level. Hard pixels, Cobblemon's own sprites and color steps. No rune circles, neon rings, smooth ribbons or soft glow. A new effect on a still body is a failure. No real block changes.
**Rules**

- Nothing sinks into the floor. Check the lowest cubes and any flat plane at y = 0 in every frame.
- Half charge (1 s) and full charge (2 s) must look clearly different, and the body must stay alive from 2 s to 5 s.
- The last key of hold keeps the full pose and the full scale. Release starts exactly from it.
- Limbs arrive after the chest, each at its own moment. No holes between parts and nothing cuts through the body.
- Render previews, LOOK at them and improve the pose at least twice. A stiff or barely visible pose is a failure.

## Charged strikes that look stronger

Branch: `ai/charged-strikes`

Make a charged move look stronger. A full charge already hits harder, but Rock Slide, Sludge Bomb and Dragon Breath look the same as a quick tap.
Use CastFrame.power, which comes from the server, in RockSlide.kt, SludgeBomb.kt and DragonBreath.kt. HydroPump.kt and ShadowBall.kt show how. Rock Slide gets more and bigger rocks and one last boulder. Sludge Bomb gets a bigger ball, a heavier splash and more drops. Dragon Breath gets a thicker stream and a longer burn.
A tap must look exactly as today. Full power must be obvious side by side, and the strength must stay visible from the mouth or hands to the impact. Keep the timing of each impact.
Kotlin you may change: only those three files. Change no animation clip. Other agents are working on them.

**Style:** hard pixels, Cobblemon's own sprites and color steps. No glow, neon rings or rune circles. Stop everything on cancel, recall and disconnect, and keep the number of sprites bounded.

## Moods for bodies without legs

Branch: `ai/mood-bodies`

Let every body show its mood. Today sadness and anger use one droop and one stamp that need legs, so snakes, floating and swimming partners show little or nothing (roadmap, "Sleep and mood").
Add clips to companions_mood.animation.json for at least two more kinds of body: serpentine, such as Ekans or Dragonair, and floating, such as Gastly or Magnemite. Each needs one sad and one angry gesture. Pick the clip on the server in PartnerPresence.kt and MoodPolicy from the shape of the model. Reuse how the attack clips already tell biped, quadruped, flying, floating and serpentine apart, and do not write a second classifier. Legged partners stay as they are.
Make the bodies in Blender, starting from tools/idle-mood/partner_mood.py. A missing bone must never cause an error. Add domain tests for the choice.
The gesture never interrupts an order, a nap, a battle or field work.

## A furnace test that fails sometimes

Branch: `ai/furnace-flake`

Find and fix a rare failure. The GameTest fireFeedsOnlyAnIdleFurnace in tools/gametest/WorkChecks.java fails about once in nine runs. In it, a Fire partner that helps on its own must feed one coal to the furnace that has raw iron and leave the empty furnace alone.
First reproduce it: run python3 tools/lab.py A until it fails, up to 15 times. Keep the log and result.xml of the failed run before you delete anything. Compare it with a run that passed and write the cause in one sentence, with the lines that prove it.
Then fix the cause. If the game is wrong, fix the game. If only the test is wrong, for example because a slow machine needs more ticks, explain why the player never sees it. Do not only raise a limit, remove an assertion, skip or retry the test.
Start in src/main/kotlin/dev/companions/work/Helping.kt, Scout.kt and FieldPlan.kt. Do not change PartnerOrder.kt or FieldWork.kt: another PR changes them. If the cause is there, describe the fix in the PR instead.
If it never fails in 15 runs, add logging that would show the cause, and say that it is not fixed.

## Wake up for an order

Branch: `ai/wake-for-order`

A partner that sleeps ignores its trainer. In a film at noon, Umbreon fell asleep and an order with G never started, because `PartnerOrder.ready` and `Session.kt` refuse a sleeping Pokémon. First confirm it in the game and see what the player is told.

Then make an order wake the partner: it opens its eyes, shakes itself for about half a second, and carries the order out. A short move of the body tells the story, not a message. Use Cobblemon's own way to end the natural sleep. A Pokémon with the sleep status from battle, one that is healing, in a pasture or in a battle stays asleep, and then one short line says why. Cancel, recall and disconnect during the wake-up leave nothing stuck, and two quick orders wake it once.

Add GameTests for natural sleep, sleep status and cancel. Film the wake-up.
