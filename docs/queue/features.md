# Features

For a stronger model. Each row is something new to do with a partner. One agent takes one row. Read [the queue rules](README.md) first, then [what field work promises](../field-utilities.md#rules-for-every-utility).

A feature is done when a player can use it without reading a manual: order it with a key, the wheel, text or voice in both languages, see the partner do it with its body, and understand a refusal. Put the logic in new files and change shared files as little as you can. Anything that changes blocks or items stays behind the two field-work switches, asks `ProtectionHook`, and never loses or doubles an item.

**Checks:** `./gradlew build`, the Python tests, `A` and `client`, as AGENTS.md says. `work` or `trip` too when you touch field work or trips, bench and voice when you touch phrases. Add GameTests for success, protected ground and cancel.

## Work together

| Feature | Branch | What the player can do |
|---|---|---|
| Put it away | `ai/feat-store` | "Put this in that chest." The partner carries drops to the chest you aimed at and sorts them onto matching stacks |
| Bring me | `ai/feat-bring` | "Bring me torches." It takes one stack from a chest you marked and hands it over |
| Fishing partner | `ai/feat-fishing` | A Water type dives at open water and comes back with a fish from the normal fishing loot, at a slow pace |
| Shepherd | `ai/feat-shepherd` | It gathers sheep, cows or chickens and drives them slowly into the pen you aim at |
| Farmhand | `ai/feat-farmhand` | On a marked field it repeats what help here does all day: water, harvest, replant and store |
| Shear and collect | `ai/feat-ranch` | A partner with claws shears sheep, and a careful one picks up eggs |
| Dig for treasure | `ai/feat-dig` | Ground types and good noses find a spot, dig with their paws and bring one small find a day |
| Light the way | `ai/feat-light-way` | On a walk at night, the partner goes ahead and lights the path with its own glow, without placing blocks |
| Lift from afar | `ai/feat-telekinesis` | A Psychic type lifts drops across a gap or out of lava's edge and lets them float to you |
| Clear a path | `ai/feat-path` | It opens a two-block path through leaves and tall grass in the direction you look |
| Bridge of ice | `ai/feat-ice-bridge` | An Ice type freezes the water under your feet while you walk, and it melts behind you |
| Bigger jobs | `ai/feat-jobs` | A short list of work that partners take one after another, shown on the wheel, with cancel |
| Work as a team | `ai/feat-team-work` | Two partners share a job: one cuts and the other carries |

## Explore

| Feature | Branch | What the player can do |
|---|---|---|
| Scout | `ai/feat-scout` | A flyer circles high above, comes back and points to the nearest village, water or cave within loaded chunks |
| Track a scent | `ai/feat-track` | Show it an item, and a partner with a good nose leads you to more of the same, if some is near |
| Catch my fall | `ai/feat-catch` | A flyer or a Psychic type that is close slows a deadly fall. Long cooldown, and you see it dive |
| Work from the saddle | `ai/feat-saddle` | While riding, G gives the mount an order: ram, breathe fire, cut or mine what is ahead |
| Swim escort | `ai/feat-dive` | A Water type leads you under water, leaves bubbles you can breathe and pulls you up when air is low |
| Climb help | `ai/feat-climb` | A strong partner gives you a boost up a wall of three blocks |
| Lead me home | `ai/feat-home` | "Let's go home." It walks ahead to your bed, waits when you fall behind and avoids drops |
| Cave sense | `ai/feat-cave` | In the dark, it stops before a drop or lava and blocks your way with its body |

## Fight beside you

Only against hostile monsters. Never players, villagers, pets or wild Pokémon. The one exception is the [wild fight prototype](scenes.md#first-a-fight-with-a-wild-pokémon), which has its own rule and is off by default.

| Feature | Branch | What the player can do |
|---|---|---|
| Types that matter | `ai/fight-types` | Fire keeps burning for a moment, Ice slows, Electric jumps to a second monster, Water puts fire out and pushes |
| Guard here | `ai/fight-guard` | The partner holds a place, watches all sides and comes back to its post |
| Dodge | `ai/fight-dodge` | Quick partners sidestep a slow hit or an arrow. You see the step, and it costs them time |
| Combo with you | `ai/fight-combo` | Hit a monster right after your partner did, and it answers with a faster second hit |
| Two on one | `ai/fight-duo` | Two partners take turns on a strong monster instead of hitting at the same time |
| Know when to stop | `ai/fight-retreat` | A badly hurt partner breaks off, comes to you and asks to rest |
| Read the enemy | `ai/fight-monsters` | It keeps away from creepers, closes in on skeletons and does not look at endermen |
| Protect the village | `ai/fight-raid` | In a raid it stays between villagers and raiders |
| Big monsters | `ai/fight-boss` | A Warden or a Wither gets a special reaction: fear or anger, by nature |

## Grow together

| Feature | Branch | What the player can do |
|---|---|---|
| A bond you can see | `ai/bond-levels` | Time, care and shared work grow a bond with five steps. Each one unlocks a gesture, not raw power |
| It remembers | `ai/bond-memory` | It remembers a few places and events: where you met, a big fight, its favorite spot. It reacts when you return |
| Favorite things | `ai/bond-favorites` | Each partner has a favorite food, block and weather, found by watching it |
| Call it by its name | `ai/bond-nickname` | Give a nickname by voice or text, and it answers to it in a group |
| A place of its own | `ai/bond-bed` | Aim at a bed, wool or hay and say "this is yours". It sleeps there when you are home |
| Teach a trick | `ai/bond-tricks` | Sit, spin, roar and high five, learned in a few tries with treats |
| Toys | `ai/bond-toys` | Throw a snowball or a slime ball, and it plays, catches and brings it back in its own way |
| Family photo | `ai/bond-photo` | "Smile!" All partners gather, look at the camera and pose for three seconds |
| Diary | `ai/bond-diary` | A small book writes one line a day about what you did together |

## Solid ground

| Feature | Branch | What gets better |
|---|---|---|
| Many partners | `ai/solid-many` | Six partners walk in a loose group without pushing the trainer or blocking doors |
| Two players | `ai/solid-two-players` | An automated check with two clients: both see the same moves, and nobody controls the other's partner |
| Frame time | `ai/solid-frames` | Measure the big moves with six partners, then cap the sprites where it hurts. Numbers before and after |
| Server settings | `ai/solid-server` | A server can choose reach, cooldowns and which work is allowed, in one documented file |
| Dead code | `ai/solid-cleanup` | Remove the simulated cut and `tools/mine-probe`, which nothing uses, with no change in the game |
| Doors and boats | `ai/solid-doors` | A partner follows through doors, up ladders and across water without teleporting in view |
