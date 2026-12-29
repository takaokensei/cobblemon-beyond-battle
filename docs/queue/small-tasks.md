# Small tasks

For a fast, cheap model. One agent takes one row. Read [the queue rules](README.md) first. The [second round](#second-round) is at the end.

**Everything here is taken?** Go on with [strike bodies](strikes.md), for the same kind of model.

A small task is one thing that the player notices within a minute. It is not a framework, a setting or a refactor. Look first at what exists: [reuse](../reuse.md), `PartnerMind.kt`, `PartnerPresence.kt`, `Naps.kt`, `Petting.kt` and `PartnerFootfalls.kt`. If the game already does it, say so in the pull request and improve what is weak.

**How to build it**

- Put the logic in one new file, and add at most one line to `Companions.kt`, `PartnerMind.kt` or a client entry point to register it. Many agents work at the same time, and big edits in shared files collide.
- The body tells the story. Use a clip that Cobblemon already has for the species, or make a small one in Blender with `tools/blender/pokemon.py` for a whole family of bodies: four legs, two legs, wings, snake, floating.
- Vary the moment, the length and the partner. The same gesture every time looks like a machine. Give each one a cooldown.
- An order from the trainer always wins and starts at once. Nothing here changes blocks, items or health.
- Use only sounds that Minecraft or Cobblemon already have. Do not claim that you heard them.
- Text on the screen goes to `en_us.json` and `pt_br.json`. Prefer no text.

**Prove it:** a unit test for the rule that decides when it happens, and one GameTest that shows it start, end and give way to an order. If your machine cannot run the game, say so. The reviewer builds, tests and films.

## Life in the world

| Task | Branch | What the player sees |
|---|---|---|
| Shake off water | `ai/life-shake-dry` | Out of water or rain, a furry or feathered partner shakes itself and drops fly off. Water types do not care |
| Rain by type | `ai/life-rain` | Water and Grass types look up and enjoy the rain. Fire types hurry under the nearest roof and let off steam |
| Snow and cold | `ai/life-snow` | Ice types roll in fresh snow. Others shiver now and then, and their breath shows |
| Heat | `ai/life-heat` | In deserts and the Nether, most partners pant and look for shade. Fire and Ground types stretch out |
| Thunder | `ai/life-thunder` | A close bolt startles small partners, which come to the trainer. Electric types raise their heads and spark |
| Good morning | `ai/life-morning` | When the trainer wakes up, the partner stretches, yawns and comes to say hello |
| Night watch | `ai/life-night` | Dark and Ghost types wake up at dusk. Others move closer to the trainer and to light |
| Dance to music | `ai/life-dance` | Near a jukebox that plays, partners bob, sway or hop, each body in its own way, and stop with the disc |
| Campfire | `ai/life-campfire` | In a quiet moment near a lit campfire, partners sit down around it, turned to the fire, and keep a safe distance |
| Flowers and bees | `ai/life-flowers` | A calm partner smells a flower or follows a bee with its eyes. Bug and Grass types do it more often |
| Follow the gaze | `ai/life-shared-find` | When a rare ore, a chest or a wild shiny is in plain sight, the partner looks at it, then at the trainer, and calls once. Never through walls |
| Hide behind you | `ai/life-hide` | A shy or weak partner steps behind the trainer when a creeper or a strong monster comes near |
| Growl at danger | `ai/life-warn` | A brave partner turns to a monster behind the trainer and warns before it arrives, with body and cry |
| Beg for food | `ai/life-beg` | Hold food it likes, and the partner comes close, looks at your hand and moves its mouth. It gives up politely |
| Sniff the chest | `ai/life-chest` | When you open a chest or a crafting table, a curious partner leans in to look |
| Sit with the trainer | `ai/life-sit` | When the trainer rides a boat, sits or stands still for long, the partner sits or lies down too |
| Welcome back | `ai/life-welcome` | When the trainer joins the world or comes back after a long time, the partner runs to them and jumps |
| Worry | `ai/life-worry` | When the trainer is badly hurt, the partner stays close, looks up and calls softly until they heal |
| Celebrate | `ai/life-celebrate` | An advancement, a level or a capture gets a short jump, spin or roar, by nature |
| Goodbye | `ai/life-recall` | Before it goes back into the ball in a calm moment, the partner looks at the trainer and nods |
| Look at the partner | `ai/life-eye-contact` | Look at its face for two seconds, and it tilts its head, blinks and answers with a small gesture |
| Sneak together | `ai/life-sneak` | When the trainer sneaks, the partner walks low and quiet |
| Swim gestures | `ai/life-swim` | Water types circle, dive and spray a little. Others paddle and shake their head |
| Two friends | `ai/life-two-friends` | Two partners of one trainer greet, chase each other for a few seconds and rest side by side |
| Rivals | `ai/life-rivals` | Two partners with strong natures stare, show off and then look away. Nobody gets hurt |
| Wild neighbors | `ai/life-wild` | A calm wild Pokémon of the same family gets a greeting, and sometimes answers |
| Village manners | `ai/life-village` | Near villagers and their children the partner slows down, and children look at it |
| Mirror | `ai/life-mirror` | A partner at the edge of calm water looks down at itself and reacts by nature |
| Small birds | `ai/life-perch` | A very small flyer sits on a fence or a low branch near a trainer who stands still, and comes back when they walk |
| Bored games | `ai/life-games` | A bored partner chases its tail, digs a little or kicks a pebble. Particles only |

## Traces and touch

| Task | Branch | What the player sees |
|---|---|---|
| Footprints | `ai/trace-prints` | Heavy partners leave prints in snow, sand and mud that fade. Pixels only, no block changes |
| Splashes by size | `ai/trace-splash` | A Pikachu makes a small splash and a Blastoise a wave |
| Dust and grass | `ai/trace-dust` | Fast runners leave something of the ground behind them: dust on dirt, petals in flowers, sparks for Electric types |
| Breath and heat | `ai/trace-breath` | Fire types shimmer at night, Ice types leave cold mist, Ghost types fade at the edges for a moment |
| Landing weight | `ai/trace-landing` | A big flyer that lands pushes out a ring of dust and shakes nearby leaves. No round glow |
| Where you pet | `ai/touch-places` | Petting the head, the back or the chin gives different answers, and each nature has a favorite |

## Sound

| Task | Branch | What the player hears |
|---|---|---|
| Fire and Water moves | `ai/sound-fire-water` | Three layers for each move: gather, travel and hit. Small random changes in pitch, and the hit follows the material |
| Electric and Ice moves | `ai/sound-electric-ice` | The same for these types |
| Grass, Bug and Poison moves | `ai/sound-grass-bug-poison` | The same for these types |
| Rock, Ground and Steel moves | `ai/sound-rock-ground-steel` | The same, with weight. Big partners sound lower |
| Psychic, Ghost, Dark and Fairy moves | `ai/sound-psychic-ghost-dark-fairy` | The same for these types |
| Dragon, Flying, Normal and Fighting moves | `ai/sound-dragon-flying-normal-fighting` | The same for these types |
| Far away | `ai/sound-distance` | A strong move that is far off is a low rumble, and close up it has detail |
| Work sounds | `ai/sound-work` | Chopping, mining, watering and handing over an item each sound like the partner that does it |
| Charge sound | `ai/sound-charge` | Holding G rises in pitch until full, with a clear tick at the top, and cuts off on cancel |

## Clear and friendly

| Task | Branch | What the player sees |
|---|---|---|
| First minutes | `ai/help-first-steps` | Four short hints, each shown once and only when it is useful: order, wheel, hold G, voice |
| Why not | `ai/help-why-not` | When an order cannot be done, the partner points or shakes its head, and one short line gives the reason and the way out |
| Advancements | `ai/help-advancements` | A small tree: first order, first tree, first full charge, first defense, one partner of every type |
| Tooltips on the wheel | `ai/help-wheel` | Each entry says in a few words what it does for this partner, and what is missing |
| Names in more languages | `ai/help-languages` | Spanish, with the same keys as English and no word left out. Say in the pull request that a native speaker has not read it |
| Partner card | `ai/help-partner-card` | Look at your partner while you sneak: name, mood in one icon, what it is doing, and nothing else |

## Second round

The same rules. Each row fits in one new file.

| Task | Branch | What the player notices |
|---|---|---|
| Fireflies of sparks | `ai/life-static` | In dry weather, an Electric partner lets a small spark jump to a lightning rod, copper or iron block next to it |
| Follow the arrow | `ai/life-arrow` | The partner follows your arrow, trident or snowball with its head, and looks back at you when it hits |
| Look at the map | `ai/life-map` | Open a map in your hand and a curious partner leans over to see it |
| Smell the food | `ai/life-kitchen` | Near a furnace or smoker that cooks food, the partner sniffs toward it and licks its lips |
| Fear of heights | `ai/life-edge` | At a long drop, a partner without wings stops, looks down and takes a step back. A flyer opens its wings |
| Curious about pets | `ai/life-pets` | A tame cat, wolf or parrot of yours gets a careful sniff, and both look at each other |
| Horse and rider | `ai/life-horse` | When you ride a horse, a four-legged partner runs beside it with its head up |
| Fishing with you | `ai/life-fishing-watch` | While you fish, the partner sits and stares at the bobber, and jumps up when something bites |
| Goats and slimes | `ai/life-jumpers` | A playful partner copies a slime, frog or rabbit that jumps nearby, two or three hops |
| New place | `ai/life-new-biome` | In a biome it has not seen in this session, the partner stops, looks around and sniffs |
| Sunset | `ai/life-sunset` | With a free view of the west at dusk, the partner turns to the sun and stands still for a moment |
| Full moon | `ai/life-full-moon` | Under a full moon, wolf-like partners howl once and Fairy types spin |
| Fireworks | `ai/life-fireworks` | Partners look up at a rocket. Brave ones cheer, shy ones duck |
| Bell | `ai/life-bell` | A bell or a goat horn makes ears and heads turn toward it at once |
| Totem and near death | `ai/life-relief` | When a totem saves you, the partner runs to you and presses against you |
| Hot blocks | `ai/life-hot-floor` | Near magma or lava, partners lift their feet and step away. Fire types lie down and enjoy it |
| Cold water | `ai/life-cold-swim` | Out of icy water, a partner that dislikes it shivers and comes close to you |
| Leaves in the hair | `ai/life-leaves` | After it walks through leaves, a few cling to it and fall one by one |
| Portal unease | `ai/life-portal` | At a Nether portal, most partners hesitate and look at you. Ghost, Dark and Fire types are drawn to it |
| Warden silence | `ai/life-deep-dark` | On sculk, the partner lowers its body, stops its cries and walks close to you |
| Weight on the ground | `ai/trace-heavy-step` | The steps of very heavy partners make nearby grass and flowers tremble and give a low thud |
| Wet feet | `ai/trace-wet-feet` | Out of water, a partner leaves wet marks on stone and wood that dry one after the other |
| Wind of wings | `ai/trace-wings` | A flyer that hovers low blows grass bits, sand or snow away from under it |
| Embers | `ai/trace-embers` | A Fire partner that shakes, jumps or roars drops a few embers that go out in the air |
| Scorch and frost | `ai/trace-impact` | A Fire, Ice or Electric hit leaves a mark on the block that fades in seconds. Pixels only |
| Bubbles | `ai/trace-bubbles` | Under water, a partner breathes bubbles in the rhythm of its body, more when it hurries |
| Steps by body | `ai/sound-steps` | Claws, hooves, paws and stone feet sound different on the same floor |
| Sleep sounds | `ai/sound-sleep` | A sleeping partner breathes slowly, deeper for big ones, and only close up |
| Cave echo | `ai/sound-echo` | Under a stone roof, cries and strong hits come back once, softer and later |
| Wings | `ai/sound-wings` | Wing beats follow the size: a flutter, a flap or a heavy whoosh, in time with the clip |
| Aim that helps | `ai/help-aim` | While you hold G, a thin outline shows what the partner will hit, in the color of the move |
| Too far, too tired | `ai/help-distance` | When the partner is too far or resting, an arrow or a small clock near its name says so |
| Where is it | `ai/help-find` | When your partner is out of sight, a small arrow at the edge of the screen points to it after an order |
| Heard you | `ai/help-voice-state` | While you hold the voice key, the screen shows listening, understood or not understood, in one small icon |
| Portuguese and English check | `ai/help-text-check` | Every text on the screen reads naturally and fits its box in both languages, with pictures of the ones you changed |
