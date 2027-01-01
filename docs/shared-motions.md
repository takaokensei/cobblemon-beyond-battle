# Shared motions

One performance, written once as curves and fitted to every body. The bite works like this on [245 species](experiments/body-bite/README.md). This page is the brief for the other kinds of attack. One agent takes one kind, and no two agents change the same file.

## In the game

All seven kinds play since #28. `SharedMotion.kt` says which move uses which kind and at which tick after the start it hits or lets go. The files hold one clip for each body. When a move needs another tick, the server asks for `<clip>_at<tick>` and the client speeds up or slows down the wind-up (`RetimedClips.kt`). A clip of the species itself, from us or from Cobblemon, comes first. 59 older clips for one species left the game because the shared motion looked better, and [an archive](experiments/first-strikes/README.md) keeps them. Growl keeps the cry, and Amnesia has no body step.

The table below is the brief of the six PRs. The ticks in the game differ for moves in which the first event is only a charge.

## The kinds

The number is the second in which the blow lands or the shot leaves.

| Kind | Moves | When |
| --- | --- | --- |
| `ram` | 12 | **0.05** suckerpunch<br>**0.30** pursuit<br>**1.20** frustration, horndrill<br>**1.25** tackle, flamecharge, flamewheel, aerialace<br>**1.35** quickattack, playrough<br>**1.40** return<br>**1.50** hornattack |
| `strike` | 10 | **1.15** firepunch, icepunch, thunderpunch<br>**1.20** scratch, dragonclaw, shadowclaw, drainpunch<br>**1.25** pound, bulletpunch<br>**1.45** closecombat |
| `breath` | 33 | **0.10** growl<br>**0.40** flamethrower<br>**0.70** mysticalfire<br>**0.80** aurorabeam<br>**1.15** sing<br>**1.20** watergun<br>**1.25** hydropump, bubble, bubblebeam, ember, dragonbreath, dragonrage, fireblast, firespin, flameburst, pyroball, acid, acidspray, sludge, sludgebomb, mudbomb, poisongas, smokescreen, powdersnow, blizzard, sonicboom, stringshot, supersonic, disarmingvoice<br>**1.28** frostbreath<br>**1.35** icywind, icebeam<br>**1.45** hyperbeam |
| `fling` | 21 | **0.00** iceshard<br>**0.38** razorleaf, magicalleaf<br>**0.75** present<br>**0.80** tailwhip<br>**1.10** ragepowder<br>**1.15** powder<br>**1.20** leafstorm<br>**1.25** leafage, rockthrow, sandattack, watershuriken, gust, fairywind, leechseed, seedbomb, eggbomb, sleeppowder, stunspore, poisonpowder, spore |
| `slam` | 9 | **0.40** bulldoze<br>**0.80** seismictoss<br>**1.00** mudsport, watersport<br>**1.05** rockslide<br>**1.20** stomp, bodyslam<br>**1.25** lavaplume, eruption |
| `cast` | 33 | **0.00** amnesia, nastyplot<br>**0.01** shadowball<br>**0.05** cottonguard, swordsdance<br>**0.10** kinesis<br>**0.40** protect<br>**0.45** doubleteam<br>**0.50** haze, infestation, mist, waterpulse<br>**0.55** thundershock<br>**0.65** scaryface<br>**0.75** lightscreen, reflect<br>**0.80** psybeam<br>**1.00** thunder<br>**1.10** solarbeam<br>**1.15** hypnosis, thunderwave, toxic<br>**1.17** dracometeor<br>**1.18** thunderbolt<br>**1.20** absorb, confusion, gigadrain, hiddenpower, megadrain, psychic<br>**1.25** nightshade, willowisp<br>**1.35** leer |

- **ram**: the whole body is the weapon. Gather low with the weight back, drive off the hind legs, hit with the head, shoulder or chest, recoil and settle.
- **strike**: the front limb is the weapon. Wind up on one side, throw the chest and then the arm, paw, claw, wing or pincer. A body without one swings its head or flank.
- **breath**: something leaves the mouth. Draw in air with the chest and neck, throw the head forward with the mouth open, hold against the recoil, close and let go. The hold must be easy to stretch, because Flamethrower lasts longer than Ember.
- **fling**: the body throws something off itself. Coil, then whip the tail or turn the flank and let go. Tail Whip uses the same swing. A body without a tail whips the strongest thing it has, such as leaves, wings, ears or a shell.
- **slam**: the weight goes into the ground. Rise or rear up, hang for a moment, come down hard and let the body absorb it. Swimmers and floaters drop and stop short.
- **cast**: calm and dense. Rise, close the body in, hold while the power builds, open with the head and chest. Little travel, clear silhouette.

Left out: the eight bites are done. Surf, Waterfall and Withdraw need a motion of their own. Lick and Leech Life will reuse the bite.

## Your files

Only these, with your kind in place of `<kind>`:

- `tools/blender/retarget/<kind>.py`, the generator
- `src/main/resources/assets/companions/bedrock/animations/companions_<kind>.animation.json`, with clips named `animation.companions_<kind>.<species>`
- `docs/experiments/shared-<kind>/`, with a short README, one sheet and one video

Do not change `bite.py`, `anatomy.py`, `solve.py`, `charge_rig.py`, `AttackMotion.kt`, the wiki or the changelog. If one of them blocks you, write what you need in the PR and work around it in your own file. The names of the six files are already registered in the wiki build. The reviewer connects new kinds in the game.

## How

Read `tools/blender/retarget/bite.py` first. It is the example and the library: import `load`, `learners`, `prepare`, `thin`, `compact`, `passes` and the helpers that find feet, jaws, heads and hidden mouths. Write your own curves and your own action, step, fit, bake and check. `learners({moves}, "physical")` lists the species for ram, strike and slam. Use `"special"` for breath, fling and cast.

- The blow lands, or the shot leaves, on tick 24 (1.2 s). Keep that tick in one constant that also moves the curves before it, because the reviewer bakes other times from it.
- Start and end at rest. Key the whole chain: hips, chest, neck, head, then limbs and tail a little later. Anticipation goes the opposite way of the blow.
- Nothing names a species. If a body lacks a part, decide by what the rig has.
- Feet stay planted or take a real step. The limits are in `passes`: one model pixel into the floor and 0.15 block of sliding.
- **It is animation, not recording.** Filming what Cobblemon already plays, or keeping the cry, is not a result.

Look at it after every change:

```sh
~/bpy/bin/python tools/blender/retarget/preview.py companions_<kind>.animation.json build/look mightyena gyarados snorlax
```

It writes `build/look.png` and `build/look.mp4`. At 150 px somebody who sees only the blow must know what kind it is. If not, make the main angles larger.

## Stage 1: six bodies

Mightyena, Feraligatr, Aerodactyl, Seviper, Sharpedo and Snorlax, whether or not they learn your moves. `learners(None, None)` lists every species. Improve it at least twice after looking. Put the video and the sheet in the PR, tell the owner what to look at, and **stop**. Do not go on without the owner's approval.

## Stage 2: everybody

After the approval, run it on all species of `learners`. Look at every one of them in sheets. Fix what is wrong in the general rule, not by species. Species that still fail stay out, and the README names them and says why. Keep the file under 4 MB.

## Checks

The Python tests, `./gradlew build`, `node tests/integrity.mjs` after the wiki build, and `git diff --check`. The reviewer runs the server and client checks when the clips enter the game, so skip them here. Say in the PR what you did not check.
