# Signature moves

For a stronger model. One species, one move, complete: body, effect, sound, charge and impact. One agent takes one row. Read [the queue rules](README.md) and `.agents/skills/signature-move/SKILL.md` first.

The approved [Flamethrower](../experiments/flamethrower/README.md) is the level. A move is a small story of about two seconds: the body prepares, strikes with its whole weight, and recovers. The world answers at the hit.

- **Body:** `animation.companions_<species>.<move>`, plus `.hold` (5.6 s, full at 2 s) and `.release` (0.35 s), made in Blender. Keep the other clips of the file.
- **Effect:** one new file in `src/client/kotlin/dev/companions/spectacle/` and one register line in `FieldWorkBadge.java`. It grows with `CastFrame.power`. Hard pixels and Cobblemon's own sprites. No rune circles, neon rings, smooth ribbons or soft glow.
- **Sound:** gather, travel and hit, from sounds that exist.
- **Safe:** nothing changes real blocks. Cancel, recall and disconnect stop everything at once.
- **Proof:** a film from the real game at a quarter, half and full charge, seen by you. If your machine cannot, say so, and the reviewer films it.

If the move has an effect file already, make the new body fit it and improve the effect only where it is weak.

| Species | Move | Branch | The story |
|---|---|---|---|
| Greninja | `watershuriken` | `ai/move-greninja-shuriken` | Three stars of water form between its palms and fly in curves, one after another |
| Dragonite | `dracometeor` | `ai/move-dragonite-meteor` | It roars at the sky, and meteors fall around the target, the biggest one last |
| Zapdos | `thunder` | `ai/move-zapdos-thunder` | The sky darkens for a moment. One huge bolt comes down, and feathers of light fall |
| Articuno | `blizzard` | `ai/move-articuno-blizzard` | Slow wingbeats push a wall of snow. Ice crystals grow on the target and break |
| Moltres | `fireblast` | `ai/move-moltres-fireblast` | A burning star opens in five arms and rolls to the target |
| Sceptile | `leafstorm` | `ai/move-sceptile-leafstorm` | It turns on one foot, and a storm of blades spirals out from its tail |
| Typhlosion | `eruption` | `ai/move-typhlosion-eruption` | The collar bursts like a volcano and embers rain in arcs |
| Cinderace | `pyroball` | `ai/move-cinderace-pyroball` | It juggles a pebble, sets it on fire and kicks it with a full turn |
| Tinkaton | `playrough` | `ai/move-tinkaton-playrough` | A dance with the hammer that ends in one swing far too big for its body |
| Jigglypuff | `sing` | `ai/move-jigglypuff-sing` | Notes drift over the ground, and it gets angry if nobody listens |
| Volcarona | `firespin` | `ai/move-volcarona-firespin` | Burning scales circle the target and close into a pillar |
| Heracross | `hornattack` | `ai/move-heracross-horn` | It hooks the target from below and throws its whole body up |
| Garchomp | `dragonclaw` | `ai/move-garchomp-claw` | A low sprint, two crossing cuts that stay in the air for a moment, and a skid |
| Breloom | `drainpunch` | `ai/move-breloom-drain` | The arm stretches out, and green light flows back into it |
| Luxray | `thunderfang` | `ai/move-luxray-fang` | A leap in the dark, eyes first, and jaws of lightning |
| Weavile | `iceshard` | `ai/move-weavile-shard` | Splinters of ice appear between its claws and fly almost too fast to see |
| Absol | `suckerpunch` | `ai/move-absol-sucker` | It looks away, is gone, and stands on the other side when the hit lands |
| Mimikyu | `shadowclaw` | `ai/move-mimikyu-claw` | The disguise flops over, and something large reaches out from below |
| Hypno | `hypnosis` | `ai/move-hypno-hypnosis` | The pendulum slows down, and the world around the target sways with it |
| Butterfree | `sleeppowder` | `ai/move-butterfree-powder` | Glittering powder falls in curtains with each wingbeat |
| Ninetales | `willowisp` | `ai/move-ninetales-wisp` | Nine small flames wake at the tips of its tails and wander to the target |
| Talonflame | `aerialace` | `ai/move-talonflame-ace` | It climbs out of view and comes back as one line of heat |
| Excadrill | `horndrill` | `ai/move-excadrill-drill` | It closes into a drill and grinds, with sparks that fit the block |
| Milotic | `waterpulse` | `ai/move-milotic-pulse` | Water gathers in a perfect ball, beats like a heart and bursts in waves |
| Eevee | `quickattack` | `ai/move-eevee-quick` | Three playful zigzags, one hit, and a proud pose |
| Sableye | `leer` | `ai/move-sableye-leer` | Its gem eyes flash and the light goes out around the target |
| Gyarados | `hydropump` | `ai/move-gyarados-pump` | It rises to its full height and the jet bends the grass on its way |
| Ariados | `stringshot` | `ai/ariados-stringshot` | See [big tasks](big-tasks.md): the full text is there |
| Pidgeot | `gust` | `ai/pidgeot-gust` | See [big tasks](big-tasks.md): the full text is there |

## Moves that Cobblemon does not have yet

Cobblemon has no effect for these, so our own entry in the catalog, timing, effect and sound come with the move. Every species that knows it can use it. The first body is the one named here.

| Species | Move | Branch | What it looks like |
|---|---|---|---|
| Lapras, Blastoise | `surf` | `ai/move-surf` | **First.** See [big tasks](big-tasks.md): the full text is there |
| Gyarados | `waterfall` | `ai/move-waterfall` | It dives into a column of water that rises under the target and carries both up |
| Golem | `earthquake` | `ai/move-earthquake` | It drops its whole weight. Rings of ground jump outward and settle again, and no block changes |
| Dragonite | `hyperbeam` | `ai/move-hyperbeam` | Light is pulled into the mouth, silence, then a beam as wide as its head. It has to rest after it |
| Lucario | `aurasphere` | `ai/move-aurasphere` | A blue sphere grows between the palms and follows its target around a corner |
| Clefable | `moonblast` | `ai/move-moonblast` | A small moon rises behind it, fills with light and falls on the target |
| Scyther | `xscissor` | `ai/move-xscissor` | Two crossing blades of green light, with a dash through the target |
