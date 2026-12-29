# Field utilities

What every type can do in the world outside battle. The owner approved this scope on 2026-12-27: everything players had in Cobblemon Environment Interactions 3.1.0, and more. That mod stopped in June 2026 and its users report crashes on Cobblemon 1.8.x. Its jar is under Apache-2.0, so its logic may be studied and reused with credit. See [what we learned](#what-we-learned-from-it).

**What makes ours different:** the partner walks there, performs the move with its own animation, effect and sound, and brings back what it made. It works with several partners out, by key, wheel, text or voice.

**Status:** pack 1 works. [How to use it](#using-it).

## Using it

1. Once per world, the host or an operator allows it: `/companions work allow`. This is the game rule `companionsFieldWork`.
2. Turn it on with **Shift + G**, `liga o trabalho` (text or voice) or `/companions work on`. A badge beside the hotbar shows while it is on.
3. Aim at a block, or at items on the ground, and press **G** or say `trabalha`.

While it is on, G does field work instead of an attack. It turns off when you leave the world and when your last partner is recalled. If your chosen partner cannot help, another one that is out does it. Items it makes come back to you.

**Wood:** any partner cuts trees. Aim at one and press **G**, or say `pega madeira pra mim`. The whole trunk falls from the top down and the partner brings the logs. A stronger partner cuts taller trees: 16 to 128 logs per order. Logs without natural leaves are left alone, so log houses are safe.

**Far away:** `pega madeira`, `minere pedra`, `quebra minério` or `pega ferro` need no aiming. The partner looks for the closest one up to 160 blocks away, as far as the world around the trainer is running, goes there, works and brings the items back. Start with a name, as in `Squirtle, minere pedra`, to choose who goes. Voice knows the names of [36 species](experiments/names-by-ear/README.md). For the others, the active partner goes. Flyers crouch, take off and fly over the land, brushing through leaves. The others run up to 96 blocks. `para` or a recall ends the trip. Partners do not see through rock: ore counts only under the open sky or in the trainer's sight. A flyer that finds no ground to stand on works in the air.

**Flying** partners use Gust to pick fruit. Aim at fully ripe sweet berries, a mature cocoa pod or glow berries and press **G**. A stronger partner reaches more connected plants of the same kind. Sharp Beak and Flying Gem boost its reach. Bushes and cave vines stay in place. Each cocoa pod keeps one bean to regrow on the same face of its log. The partner brings the harvest back.

Aim at natural leaves to shake the canopy. The leaves stay put and may drop saplings, sticks or apples. Up to three nearby wild Bug types look toward the partner and call out. Shaking leaves has a 20-second cooldown. Aim at a cobweb, short grass or a fern to sweep a path instead. Webs yield string. Cancel before contact with **Backspace**.

**Ice** partners use Ice Beam. Aim at open water to freeze a patch of the surface. Water below stays liquid. Aim at the ice again after the cooldown to make packed ice. Stronger partners cover a wider patch. The held items Never-Melt Ice and Ice Gem boost this work.

For powder snow, aim at a water cauldron. It keeps its fill level, so a full one is ready for a bucket. On the ground, a snow block turns into powder snow and powder snow packs back into a solid snow block. Only the targeted block changes. Keep clear of the spot because powder snow gives way underfoot. Cancel with **Backspace** before contact to leave the blocks unchanged.

**Data packs:** each type is one file, `data/companions/companions/field_work/<type>.json`. Ship the same file to change it, and leave a step out to turn it off. Steps are tried in order.

| Step | Does | Settings |
|---|---|---|
| `replace` | Turns blocks into others | `blocks` maps a block or `#tag` to a block, `open_above` |
| `convert` | Turns dropped items into others | `from`, `to`, `per`, `limit` |
| `smelt` | Uses the furnace recipes, from any mod | |
| `grow` | Works like bone meal | `blocks`, `times` |
| `light`, `douse`, `fill_cauldron`, `hydrate`, `cool_lava`, `harvest`, `vine`, `strike`, `toggle_bulb`, `scrape` | What the name says | |
| `pick` | Harvests fruit, keeping the plant in place | `blocks` selects sweet berry bushes, cocoa or the two cave vine segments |
| `shake` | Rolls leaf drops without cutting the tree | `blocks` selects nonpersistent vanilla leaves connected to logs |
| `sweep` | Clears a patch and gathers its drops | `blocks` selects short grass, ferns and cobwebs |
| `fell` | Cuts one tree. `chop.json` gives it to every type | `blocks`, `leaves` |

Watered soil stays wet for one Minecraft day, even without water near, and the first watering grows the crop one stage.

Every step also takes `spread` (reaches connected open blocks, by power), `reach` (extra blocks for `spread`), `cooldown` in ticks, and `says`, the text key under `work.companions.done`.

## Rules for every utility

- **Off by default.** Changing the world needs two switches: the server allows it, and the player turns on field work. The state is always visible. It turns off when joining a world and when the last partner is recalled.
- **One reason to say no.** Check `ProtectionHook` and the block-break event for each block, and never touch block entities unless the utility is about them. Spawn protection, adventure mode and claims win.
- **No loss, no duplication.** Change items and blocks once, at the contact tick, on the server. Cancel, recall, death and disconnect leave everything as it was before contact.
- **Nothing hidden.** Do not change blocks behind a solid cover. Preserve ores in tunnels by default.
- **Separate inputs.** Mining and utility have different keys. An order already running finishes its animation before the next one.
- **Power is readable.** The better of Attack and Special Attack sets strength, Speed sets cooldown, and a held item of the type gives a bonus and picks the type of a dual-type partner. Without one, use the first type that can act on the target. A dual type must never do nothing.
- **Look up items by registry id,** never through `CobblemonItems` fields. Cobblemon 1.8.4 changed the class of `MAGNET`, which breaks mods compiled against the older field.
- **Recipes are data.** Conversions live in JSON, so a pack can change or remove one. Strong ones have a long cooldown, and each can be turned off.
- Still off: damage, PvP, automatic combat, PP use and fire that spreads. A utility may light only the exact block that was targeted.

## What we learned from it

Read on 2026-12-27 from a decompiled 3.1.0 jar (`cobblemon-environment-interactions-fabric-3.1.0-fabric.jar` on Modrinth, Apache-2.0, copyright 2026 heb75sushi). Its source was never published. We did not run it.

**Reuse rule.** Prefer our own code. If you copy or adapt a part, say so in the file header, add the Apache license and its NOTICE to our jar, and state what changed. Never take its icon, texts or images, and never commit the jar or the decompiled files.

**The best find: official move effects work without a battle.** It looks up a move in `ActionEffects.INSTANCE.getActionEffects()` and runs the `ActionEffectTimeline` with an `ActionEffectContext` that has a `UsersProvider` and a `TargetsProvider`. That plays the species' own animation, the particles and the sound, and returns a future that completes at the end. Cobblemon 1.8.4 ships more than 100 of these. Ours is in `OfficialEffect.kt`, written from this idea without copying code.

- To aim at a block it spawns an invisible target entity. That entity must always be removed. Ours is never saved.
- It repeats the target particles with timers calculated from the JSON. Ours replaces those steps in the loaded timeline, so they cannot drift. More [traps](reuse.md#traps-of-the-official-effects).
- Some moves have no effect: `surf`, `earthquake`, `cut`, `vinewhip`, `raindance`, `sunnyday`.

| It does | We do |
|---|---|
| The partner acts from where it stands, up to 12 blocks from the trainer, and snaps to face the target | Walk into range, turn smoothly, then act |
| Refuses when two partners are near | Use the partner chosen with H |
| Uses the first type that is not Normal, unless a held item says otherwise. If it has no action for the target, nothing happens | Try the held item's type, then each type of the partner, until one has an action |
| Applies the change when the visual ends, or at a timeout | Apply at the contact tick, when the player sees the hit |
| Checks `mayInteract` for blocks, but fires the break event only when it breaks one. Dropped items have no check | Ask `ProtectionHook` for every change, and check who may pick up each dropped item |
| Plants random crops from nothing | Replant what was harvested, using one seed from the drops |
| Fire on a flammable block with no other action starts a real fire | Never start a loose fire |
| Lights TNT | Off, waiting for the owner |
| Fixed text in English | Language files |

Default numbers worth starting from: utility cooldown 0 to 200 ticks by Speed, items within 2.5 blocks of the target, and 8, 16, 32 or 64 items and radius 0 to 3 at power 50, 150 and 300.

It also has a feature its page does not mention: at an active beacon, Fire clears the weather, Water brings rain and Electric brings a storm. It is off by default there.

## Pack 1 in detail

One order, "field work", on the aimed block or drops. It tries the actions below from top to bottom and performs the first that applies. If none does, the partner looks at the target, shakes its head and says why.

| Type | Move shown | Order of actions |
|---|---|---|
| Fire | `flamethrower` | Light a campfire or candle, smelt drops or fill buckets with lava, melt snow and ice, evaporate the targeted water |
| Water | `watergun` | Put out fire and campfires, fill a cauldron, hydrate farmland, cool lava to obsidian or cobblestone, harden concrete and make mud, fill dropped buckets and bottles |
| Grass | `leechseed` or `razorleaf` | Harvest and replant ripe crops, grow young ones, turn stone mossy, turn dirt to grass, grow a sapling or vine |
| Electric | `thunderbolt` | Lightning on a rod, toggle a copper bulb, clean one step of oxidation, torches to redstone torches, sand to redstone |

- **Leave out for now:** filling holes with lava or water, waterlogging blocks around the target, and TNT.
- **Lightning** can hurt, set fires and change mobs. Make it visual only and give the rod its signal, unless the owner allows more.
- **Prove:** one GameTest per type for the world change, one for a protected block, one for cancel before contact, and item counts before and after. The client check captures one image per type.
- **Done when** a player with a Charmander, Squirtle, Bulbasaur and Pikachu can cook, water, harvest and switch on a lamp, and can tell what happened without reading the chat.

## Packs

Each pack is one PR that a player can enjoy on its own. Take them in order. If a pack is too big for a run, deliver whole types, never half of one.

| Pack | Type | Does |
|---|---|---|
| **1. Camp and farm** | Fire | Smelts dropped items, lights campfires and candles, melts snow and ice, evaporates the targeted water, fills a bucket with lava |
| | Water | Puts out fire, cools lava, hydrates farmland, fills buckets, bottles and cauldrons, hardens concrete powder, makes mud |
| | Grass | Harvests and replants, grows crops and saplings, places vines, turns dirt to grass and stone to its mossy form |
| | Electric | Toggles copper bulbs, cleans oxidized copper, calls lightning on a lightning rod, turns torches to redstone torches and sand to redstone |
| **2. Mine and build** | Any | Mines the aimed block. Radius and range grow with power |
| | Rock | Carves a tunnel in the direction you look, and keeps ores |
| | Steel | Prospects for bonus ore materials in a 3x3 area that gets deeper, repairs anvils |
| | Ground | Tills, turns sand to sandstone and mud to packed mud, fills small holes with gravel |
| | Fighting | Repairs dropped gear, enchanted gear too, splits logs to planks, cracks stone, stonecutter shapes |
| **3. Sky and frost** | Ice | Ice Beam freezes water, packs ice and snow, and makes powder snow on the ground or in a cauldron |
| | Flying | [Gust](experiments/gust-harvest/) picks berries and cocoa, shakes leaves for drops, stirs nearby wild Bug types and clears light plants and cobwebs |
| | Bug | Harvests hives, makes and places cobwebs, composts drops to bone meal |
| | Normal | Cooks a meal at a lit campfire. Better partners cook better food |
| | Psychic | Pulls drops to you, blinks you, and your mount, to a safe spot |
| **4. Strange crafts** | Poison | Brews negative potions and tipped arrows, rots food, spreads mycelium, grows mushrooms and nether wart, makes slime |
| | Ghost | Makes sculk, haunts pumpkins, condenses amethyst to echo shards |
| | Dark | Turns lights to soul lights, glass to tinted glass, sand and dirt to soul blocks, stone to blackstone |
| | Dragon | Makes dragon's breath, crying obsidian, end stone, chorus, ender pearls and shulker shells |
| | Fairy | Enchants dropped items, grows flowers, brews positive potions, upgrades golden apples |
| **5. In the saddle** | Any | Mining and every utility while riding, with the same keys |

## And more

Requests from that mod's public board, plus our own ideas. They come after pack 1, in the order that suits the pack being built.

| Idea | Source | Notes |
|---|---|---|
| Partners that glow give off light | Client lighting | [Glowing partners](experiments/partner-glow/) use the form’s own light level. No blocks are placed. |
| Fire types feed furnaces, Electric types power machines | Board | Furnaces first. Create and energy mods only as optional support |
| A partner cures another one's status | Board | Water washes a burn, mud grounds paralysis |
| Weather moves | Board, done there | Sunny Day, Rain Dance and Hail around the partner. Must change spawns, not only the look |
| Species tricks | Board | Steelix as scaffolding |
| Claims support | Board | Through `ProtectionHook`, no hard dependency |
| Water in the Nether | Board, planned there | A server switch. Follows vanilla by default |
| Few settings on the first screen | Board, done there | The rest under advanced |
| NeoForge | Board, done there | Large. Not before the Fabric version is stable. Ask the owner first |
| Partners attack mobs | Board | Waiting for the owner, like all damage |
| Partner brings the result to you | Ours | Reuses the fetch order and the item in its hand |
| Two partners share a job | Ours | One harvests, one carries |
