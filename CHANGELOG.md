# Changelog

## 1.2.0

Four moves are now a whole scene, and Aura Sphere is a new order. Settings, worlds and partners from 1.1.0 work as before.

**Move scenes**

- **Gengar's Shadow Ball** is a black hole, **Mewtwo's Psychic** breaks the world like glass, **Dragonite's Draco Meteor** opens the sky, and **Articuno's Blizzard** stops time.
- Each scene has its own camera, effects, body motion and sound. The interface hides while it plays. The sounds are partly made with AI (ElevenLabs).
- Turn them off with *move scenes* in the settings. With a shader pack on, the older effects and sounds play instead.

**New order**

- **Aura Sphere,** for any partner that knows it. Lucario has its own motion for it: it gathers aura between its paws, the sphere swings it round, it stops low, throws, and turns its back to the burst.

**Known issues**

- In a scene, the partner cannot take another order until it ends, about five seconds.
- The scenes were not measured on a real graphics card. If the game slows down, turn off *move scenes*.
- Nobody has watched another player's scene on a server yet, and the switch to the older effects was not tried with a real shader pack.

See the scenes with sound on the [moves page](https://takaokensei.github.io/cobblemon-beyond-battle/moves/).

## 1.1.0

Attacks look like attacks now. Settings, worlds and partners from 1.0.0 work as before.

**New attack animations**

- **Seven motions, fitted to every body.** Bites, charges, strikes, slams, breaths, throws and casts are real gestures now. Each one is adapted to the legs, arms, wings, tail and mouth of the Pokémon that uses it, up to 777 of them. Before, most only played their cry or a generic push.
- **On time.** Each motion hits, or lets go, at the moment of its move. 126 moves use them.
- Cobblemon's own attack animations still come first where they exist.
- 59 older animations made for a single species gave way to these motions. The best ones stay, such as Inteleon's finger shot and Ponyta's stomp.

**Closer combat**

- **Contact moves make contact.** A partner walks up to its target and stops where its own body reaches it. Before, a small one could hit from three blocks away.

**Fixed**

- An attack keeps its animation when the partner stops after a run.

**Known issues**

- Tests with two simulated players pass, but no group of people has played it on a server yet.
- Many big moves at once were not measured. If the game slows down, turn off *big effects* in the settings.
- Shaders and other Cobblemon addons were not tested.

See the new motions in 3D on the [moves page](https://takaokensei.github.io/cobblemon-beyond-battle/moves/).

## 1.0.0

The biggest update so far: 204 joined pull requests. Settings and permissions of the beta are read as before, but back up your world first.

**New moves**

- **Surf.** Hold G to build a wave, then let it run over steps and sweep monsters along. Ride it yourself, for a moment on land and farther on water.
- **Waterfall** lifts a monster on a column of water, and puts out fire.
- **Hyper Beam** fires one huge beam. The partner has to rest after it.
- **More than 80 species have their own attack**, made for their body, instead of one shared movement. Eevee zigzags into Quick Attack.
- Effects grow with the size of the partner, and moves leave a mark of their element where they hit.

**Beside you**

- **Orders from the saddle.** Press G while you ride: your mount attacks, cuts or mines what is ahead.
- **Swim together.** Choose *Dive* on the wheel. A Water partner gives you air and pulls you up when you run out.
- **Dig for treasure.** Ground types and partners with a good nose find one small treasure a day: `/companions dig`.
- **Family photo.** Ask for it, and your partners line up and look at you.
- **Combo.** Hit a monster right after your partner, and it answers with a quick second hit.
- **Caught in the air.** A close Flying or Psychic partner slows a deadly fall.
- The Warden and the Wither get a reaction that depends on nature. Partners watch the sunset, the full moon, your fishing line and arrows. They beg for food, mind bells and village children, shake off water, leave wet footprints and play with each other.
- **Calmer partners.** They rest between gestures, and neighbours do not repeat the same one. An order never waits, and it wakes a napping partner.
- 59 species have a habit of their own.

**The farm team really works**

- Golem tills, Venusaur sows from the chest, Blastoise waters with a wide spray, Scyther cuts whole rows, and free hands carry the harvest. Set the field with `/companionsfarm size <1-8>`.

**Easier to understand**

- A preview of the aim while you hold G, a card for the partner you look at, a sign for far or resting partners, and the state of the voice.
- [A guide for the first ten minutes](docs/guide.md) and [help when something goes wrong](docs/help.md). Everything is also in Spanish. No native speaker has read it yet.
- Servers can limit reach, cooldowns and work in [one file](docs/server-settings.md).

**Fixed**

- With two partners out, the active one now attacks.
- Flying partners stay in the air while they charge a move.
- Rain, dance, chest and water's edge gestures are visible. The three petting spots feel different.
- Bulldoze and Body Slam sound heavier, and Rock, Ground and Steel moves too. Sounds echo under stone.

**Known issues**

- Tests with two simulated players pass, but no group of people has played it on a server yet.
- Six partners and many big moves at once were not measured. If the game slows down, turn off *big effects* in the settings.
- Shaders and other Cobblemon addons were not tested.

## 0.3.0-beta.1

First beta, and a new name: **Cobblemon Beyond Battle**. The commands stay `/companions`. Back up your world before you turn on field work. If you come from the alpha, note that the commands have new names.

**Known issues**

- With two partners out near a strong monster, they take turns, but the active one often does not attack. Keep one partner out for a hard fight.
- Golem and other Rock or Ground types get the "till" job in a farm team, but they do not till yet. Nobody sows as a separate job either.
- Articuno, Zapdos and Moltres land before they charge a move.
- Multiplayer has not been tested.

**New**

- **Gestures you can see.** Dancing, rain, a chest and petting asked for an animation that no Pokémon has. Now every species hops, leans, shakes and dances with its body, head and tail.
- **Dancing** lasts as long as the disc plays. Everyone near the jukebox shares the beat, with five styles by body shape.
- **Naps** come after one to four quiet minutes, not after four seconds.
- **Farm team.** "Farm this field" with several partners gives each one a job, and the wheel shows who does what. Tilling and sowing are only assigned for now.
- **Ice Beam** is a real beam for every species that knows it, with frost that stays for a moment. **Zapdos** opens its wings and calls several bolts from the sky.
- Articuno, Zapdos and Moltres charge with open wings in the air. Dragapult and Zoroark have their own body while you hold G.
- Twelve more species have a habit of their own, from Skitty and Lapras to Froakie and Grookey.
- More to notice: a welcome when you come back, a look back before the ball, a map, fireworks, magma, a portal, a new biome, cold water, your pets, and a run beside your horse.
- Advancements for the first order, tree, full charge, defense, and one partner of every type.
- **Partners live with you.** They enjoy or flee the rain, shiver in the cold, look for shade, startle at thunder, dance to a jukebox, look at themselves in the water, lean over a chest, greet wild cousins, watch the night, and say good morning. A small bird sits on a fence next to you. One gesture at a time, and an order always wins.
- **They care about you.** A partner stays close and worried while you are badly hurt, warns you about a monster behind your back, and a shy one hides behind you. Look it in the eyes for two seconds, or pet the head, the back or the chin: each gets its own answer.
- **Farmhand.** Say "farm this field" with a Water or Grass type. It waters, harvests, replants and stores in the chest next to the field.
- Garchomp's Bulldoze runs along the ground, Snorlax falls on its belly for Body Slam, Lapras throws its neck into Ice Beam, and Squirtle swells up for Water Gun. All of them grow with the charge.
- Rock Slide, Sludge Bomb and Dragon Breath are bigger when you hold G.
- Twenty-two more partners have their own body while you hold G, from Vaporeon and Blaziken to Zapdos, Moltres and Articuno.
- Arcanine and Rapidash crouch, push off, gallop and brake on long trips.
- Sound with more body: a far move is a low rumble, Dragon, Flying, Normal and Fighting moves gather and travel, and work sounds like the partner that does it.
- Fast runners leave dust, petals or sparks, splashes follow the size, and a heavy flyer lands with a ring of dust.
- Four short hints for the first minutes, tooltips on the wheel, a reason when an order cannot be done, and Spanish. No native speaker has read the Spanish yet.
- A partner at rest can have a habit of its own species. Pikachu lifts its hands and rubs its cheeks now and then.
- **Settings.** Click *Settings* on the order wheel, or open them from Mod Menu. Choose the voice language, the camera shake, the big effects and the light from partners.
- **All commands are in English now**, and the Portuguese ones are gone: `/companions stop`, `partner`, `order <phrase>`, `work on|off|allow|deny` and `defense on|off|allow|deny`. The phrases of an order still work in English and Portuguese.
- Thirteen more partners have their own body while you hold G: Venusaur, Lucario, Dragonair, Muk, Jolteon, Umbreon, Sylveon, Ampharos, Ninetales, Typhlosion, Golem, Gyarados and Steelix.
- Holding G now works for Solar Beam. Before, there was no pose, no particles and no bar.
- A partner that walks to its target keeps its charge pose. Before, it lost it on arrival.
- Voice understands English too. Hold V and say "come here", "chop that tree" or "use thunderbolt". Portuguese works as before.
- Blastoise, Gengar and Mewtwo have their own body while you hold G, and a charged Hydro Pump, Shadow Ball or Psychic is clearly bigger.
- Tyranitar's Crunch: two heavy steps, the head goes back, and dark jaws snap shut around the target.
- Gardevoir sings Disarming Voice with open arms, and waves of hearts close around the target.
- Scizor throws the four punches of Bullet Punch with its own claws, one for each spark.
- Hits on walls and monsters are heard now. Before, most moves only had an impact sound against a Pokémon. Rock Slide has sound for each rock.
- **Hold G to charge a move.** A tap works as before. While you hold, the partner gathers its element, the ground shakes and a small bar fills under the crosshair. After two seconds it is full: the hit does up to 60% more damage to monsters. Pikachu braces and trembles with its own animation, and its Thunderbolt grows with the charge.
- Charizard and Charmeleon breathe in while you hold G, with fire leaking out of the mouth, and a charged Flamethrower is clearly bigger.
- Machamp stays in sight for Close Combat: a flurry with four arms that gets faster, then one heavy blow that shakes the screen and leaves cracks that fade. No block changes.
- Golem brings both arms down for Rock Slide, and the first stone starts to fall at that moment.
- Blastoise fires Hydro Pump from both cannons.
- Bullet Punch has a steel glint, four quick strikes and a dent that fades.
- A hurt or lonely partner lowers its head, and one that sees a monster growls and stamps. Pet it to calm it.
- The game no longer crashes when a partner uses Psychic on a block or a monster.
- Mewtwo has its own Psychic: it gathers the wave, throws both palms forward and holds them until the last ring leaves.
- Tell a partner "ajuda aqui" and it keeps working around that spot: it waters dry soil, harvests and replants ripe crops, and brings you the drops.
- The partner answers in the world. It looks at you and cries to confirm, shows a question bubble when it did not understand, and carries a small live microphone while you hold V. The old voice box is gone.
- Muk has its own Sludge Bomb: it gathers the sludge, heaves it with its whole body and leaves a puddle that fades.
- Pikachu's Thunderbolt is several times bigger: a thick bolt wrapped in smaller ones, arcs that burst out of its body, and a strike that spreads over blocks of ground.
- Dragonair has its own Dragon Breath, and it coils before takeoff, sends a wave down its tail in flight and brakes to land.
- Rock Slide drops tumbling boulders that bounce, break into rubble and fade.
- Moves of all 18 types gather their element before the strike and leave their own burst on what they hit.
- Type orders in English or Portuguese with `/companions order`.
- Choose **Help here** on the wheel. Fire partners cook the raw food you drop in the patch and feed coal to an idle furnace.
- Arcanine kicks up dust from the ground when it runs far for you.
- Flyers take off and fly to a tree even when leaves cover them or the tree. Before, they walked there and flew only on the way back. A big flyer caught between trunks now rises straight out instead of teleporting home.
- A partner that touches you no longer gets stuck there and leaves items behind.
- A partner that reaches a far rock no longer gives up because it stands in front of another side of it.
- A big flyer no longer hangs in the air next to a tree because the tip of a wing touches the leaves.
- A flyer works in the air when there is no ground to stand on next to the tree or the rock, or when it cannot get down to it. It also flies down for what falls off a ledge.
- A monster near the partner no longer ends its trip for wood or stone. If one hurts you while the partner is on its way, it still turns back to defend you.
- A nap lasts 45 to 90 seconds instead of four. Danger, petting, an order, a thrown toy or a trainer that walks away ends it.
- Canceling Psychic, Shadow Ball or Thunderbolt also stops the gesture of the Pokémon that have their own animation.
- Ore mined by a partner gives experience, and it goes straight to you.
- A helper also picks up what falls just outside the edge of the field. Before, some of the harvest could stay on the ground.

**Known issues**

- Playing with other people is not tested yet.
- Java 21.0.7 on Windows crashed twice with the first alpha. Please use a newer Java 21.
- Most species still use Cobblemon's standard attack animations.
- In English, voice understands only the names Pikachu and Golem. Other partners take the order without a name.
- Mods that replace the light engine, such as ScalableLux or Starlight, are not recommended.

This mod is made with the help of AI tools, under the direction of its author.

## 0.3.0-alpha.2

First alpha. Expect bugs, and back up your world before you turn on field work.

**What it does**

- Order a partner by key, wheel, text or voice to use more than 100 of its moves outside battle. Flamethrower, Thunderbolt, Water Gun, Solar Beam, Ice Beam and Shadow Ball have effects of their own.
- Fetch, come, stay and follow. Partners pick up items and bring them to you.
- Ask for wood, stone or ore. A partner finds it up to 160 blocks away and brings it back. Charizard, Pidgeot and Dragonite have their own flight animations, and the other flyers use one that fits their kind of body.
- Partners hurt hostile monsters and defend their trainer. Hits ring on armor, rattle on bone and splash on slimes.
- Field work by type: smelt, water, harvest, mine, build, brew, cook and more. It is off until the world and the player both allow it.
- Off duty, partners look around, nap with their eyes closed, and react to petting, flowers and praise. They wake up to watch danger and come to you when worried.
- Data packs with a wrong block, item, particle or sound name are now reported in the log.
- Offline voice orders in Portuguese. The audio never leaves your computer.

**Known issues**

- Playing with other people is not tested yet.
- Java 21.0.7 on Windows crashed twice while a partner searched for stone. The code that triggered it is gone, but please use a newer Java 21.
- Voice and typed orders are only in Portuguese. The wheel and the keys work in any language.
- Most species still use Cobblemon's standard attack animations.
- Ore mined by a partner gives no experience.
- Mods that replace the light engine, such as ScalableLux or Starlight, are not recommended.

This mod is made with the help of AI tools, under the direction of its author.
