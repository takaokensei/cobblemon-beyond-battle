# Strike bodies

> Closed. Attacks now use the [shared motions](../shared-motions.md), and 59 of these clips moved to [the archive](../experiments/first-strikes/README.md). The paths of their scripts below are the old ones.

For a fast, cheap model. One agent takes one row. Read [the queue rules](README.md) first.

Many moves already have Cobblemon's particles and sound, but the species uses a generic body for them. Here one species gets its own body for one move: it gathers, strikes and recovers. The game shows it when the player gives the order with G, and when the partner defends its trainer.

**Result.** One script, `tools/blender/strike_<species>_<move>.py`, and the clip that it writes, `animation.companions_<species>.<move>` in `src/main/resources/assets/companions/bedrock/animations/companions_<species>.animation.json`. The game finds it by its name. **Change no Kotlin**, and no particles or sounds.

**How.** Copy `tools/blender/strike_electabuzz_thunderpunch.py`, the [example](../experiments/strike-electabuzz/strike_electabuzz_thunderpunch.jpg), and run it with a folder for the pictures. Read the comments at the top of `tools/blender/charge_rig.py` and the ones of `Strike`. `strike()` does the timing. You choose the poses.

- `IMPACT`: copy it from the row. It is the second in which Cobblemon's effect reaches the target. Do not change it.
- `TURNS`: bone, turn while it gathers, turn at the hit. Degrees in the space of the model: x pitches up, y rolls, z yaws to the left.
- `MOVES`: how far a bone moves, in blocks. Move `body` or the root so that the weight goes back, then forward.
- `REACHES`: where a hand, foot, paw or claw goes, in blocks from its rest. Use it for every foot that stays on the floor and for hands and paws that strike. It is easier than angles.
- Load the model with the folder in the row. Add `model=` when the row names one. Print the real bone names first. If the idle clip is not `ground_idle`, use the one that the species has.
- The model faces +y. The target is in front of it, about four blocks away. A partner that strikes by contact is already next to it.
- When the model cannot do the row, because a part is missing, make another strike that fits its body, and say so.

**Rules**

- The gathered pose and the hit must look like opposites. The weight goes back, then forward. Move the hips, the chest and the head, not only an arm.
- Read it at 150 px. Someone who sees only the picture of the hit must say what kind of blow it is. If you cannot tell, double the main angles.
- Look from behind and above too, where the player usually is.
- Both ends are the idle pose. No foot slides, nothing sinks into the floor, no part comes loose and nothing cuts through the body.
- The script prints how far each pose moves the body. **`TOO WEAK` means that the player will not see it**: raise the angles and distances of the hips, the chest and the neck, and run it again until both poses pass. A snake or a heavy body needs large angles too. The gathered pose is the one that most often comes out too small.
- The numbers are the least, not the aim. A pose that passes and looks bad is still bad.
- Move the camera back until the whole body fits in every picture, with the tail and the horns.
- Improve it at least twice after you look at it.

**Checks, once each:** `python3 -m unittest discover -s tools -p 'test_*.py'`; the file is valid JSON; the printed floor values are never below -0.03, unless the body floats or falls on purpose; `git diff --check`. You need bpy 5.3.1 on Python 3.13 and `local/cobblemon.jar`. The reviewer builds the mod and films many species at once, so do not spend time on Gradle, xvfb or PulseAudio.

**Picture.** The sheet that the script makes, at most 300 KB, in `docs/experiments/strike-<species>/`.

| Species | Move | Branch | `IMPACT` | What it looks like |
|---|---|---|---|---|
| Raichu (`0026_raichu`, `model="raichu_male"`) | `thunderbolt` | `ai/strike-raichu` | 1.32 | It crosses its arms, sparks gather on its cheeks, and it throws both arms open |
| Electivire (`0466_electivire`) | `thunderpunch` | `ai/strike-electivire` | 1.17 | It swings its whole back into one huge fist |
| Manectric (`0310_manectric`) | `thunderfang` | `ai/strike-manectric` | 1.05 | It crouches, leaps on its front feet and bites |
| Magmar (`0126_magmar`) | `firepunch` | `ai/strike-magmar` | 1.17 | It breathes in, twists its hips and punches upward |
| Growlithe (`0058_growlithe`) | `flamewheel` | `ai/strike-growlithe` | 1.25 | It curls down, then throws its body forward with its head low |
| Vulpix (`0037_vulpix`) | `ember` | `ai/strike-vulpix` | 1.75 | It sneezes with its whole small body, and its tails fan out |
| Ponyta (`0077_ponyta`) | `stomp` | `ai/strike-ponyta` | 1.2 | It rears up on its back legs and drops both front hooves |
| Quilava (`0156_quilava`) | `flamewheel` | `ai/strike-quilava` | 1.25 | It curls into a ball shape and lunges |
| Combusken (`0256_combusken`, `model="combusken_male"`) | `flamecharge` | `ai/strike-combusken` | 1.25 | It scrapes the ground, then kicks forward with one leg |
| Ceruledge (`0937_ceruledge`) | `shadowclaw` | `ai/strike-ceruledge` | 1.2 | It draws one blade back, turns, and cuts across |
| Hitmonchan (`0107_hitmonchan`) | `icepunch` | `ai/strike-hitmonchan` | 1.17 | A quick guard, a short jab to measure, then a straight punch |
| Hitmonlee (`0106_hitmonlee`) | `closecombat` | `ai/strike-hitmonlee` | 1.43 | It balances on one leg and stretches the other in a wide kick |
| Primeape (`0057_primeape`) | `closecombat` | `ai/strike-primeape` | 1.43 | It stamps in anger and swings both fists, one after the other |
| Poliwrath (`0062_poliwrath`) | `bodyslam` | `ai/strike-poliwrath` | 1.2 | It bends its knees, jumps a little and falls belly first |
| Gallade (`0475_gallade`) | `aerialace` | `ai/strike-gallade` | 1.25 | It puts one arm blade across its chest and slices outward |
| Machoke (`0067_machoke`) | `seismictoss` | `ai/strike-machoke` | 0.78 | It grabs, lifts with both arms over its head and throws down |
| Zangoose (`0335_zangoose`) | `scratch` | `ai/strike-zangoose` | 1.2 | It arches its back, raises a claw high and rakes down |
| Bisharp (`0625_bisharp`) | `scratch` | `ai/strike-bisharp` | 1.2 | It turns its shoulder and cuts with the blade of its forearm |
| Haxorus (`0612_haxorus`) | `dragonclaw` | `ai/strike-haxorus` | 1.2 | It leans back, raises one arm and tears down with its full weight |
| Flygon (`0330_flygon`) | `dragonbreath` | `ai/strike-flygon` | 1.5 | It pulls its neck back like a bow and breathes with its wings open |
| Altaria (`0334_altaria`) | `dragonbreath` | `ai/strike-altaria` | 1.5 | It fluffs its wings, raises its neck and breathes out |
| Kingdra (`0230_kingdra`) | `hydropump` | `ai/strike-kingdra` | 1.55 | It coils its tail, points its snout and recoils |
| Seadra (`0117_seadra`) | `bubblebeam` | `ai/strike-seadra` | 1.82 | It nods back and puffs its cheeks, then blows with small shakes |
| Wartortle (`0008_wartortle`) | `watergun` | `ai/strike-wartortle` | 1.54 | It plants its feet, fills its cheeks and spits a jet |
| Croconaw (`0159_croconaw`) | `bite` | `ai/strike-croconaw` | 1.05 | It opens its jaw as wide as its head and snaps forward |
| Floatzel (`0419_floatzel`, `model="floatzel_male"`) | `icefang` | `ai/strike-floatzel` | 1.05 | It twists like in water and bites from the side |
| Empoleon (`0395_empoleon`) | `hydropump` | `ai/strike-empoleon` | 1.55 | It opens its wings with pride, lifts its beak and fires |
| Inteleon (`0818_inteleon`) | `watergun` | `ai/strike-inteleon` | 1.54 | It aims one finger like a sniper, closes an eye and recoils |
| Starmie (`0121_starmie`) | `psybeam` | `ai/strike-starmie` | 1.43 | It tilts, its back star spins, and it stops hard at the hit |
| Golduck (`0055_golduck`) | `confusion` | `ai/strike-golduck` | 2.15 | It touches its forehead, and its other hand pushes forward |
| Slowbro (`0080_slowbro`) | `watergun` | `ai/strike-slowbro` | 1.54 | It looks away, remembers what it is doing, and spits late but strong |
| Alakazam (`0065_alakazam`, `model="alakazam_male"`) | `psybeam` | `ai/strike-alakazam` | 1.43 | It crosses its spoons in front, then pushes them forward |
| Kadabra (`0064_kadabra`, `model="kadabra_male"`) | `confusion` | `ai/strike-kadabra` | 2.15 | It raises its spoon slowly and points it |
| Kirlia (`0281_kirlia`) | `psybeam` | `ai/strike-kirlia` | 1.43 | It spins on one foot and opens both arms |
| Noctowl (`0164_noctowl`) | `hypnosis` | `ai/strike-noctowl` | 2.15 | It opens its wings slowly and leans forward with a still head |
| Misdreavus (`0200_misdreavus`) | `shadowball` | `ai/strike-misdreavus` | 2.02 | It gathers itself, hair raised, and throws its head forward |
| Banette (`0354_banette`) | `shadowball` | `ai/strike-banette` | 2.02 | It holds the dark between its hands and tosses it with a giggle |
| Gastly (`0092_gastly`) | `lick` | `ai/strike-gastly` | 1.15 | It backs away, then lunges with its mouth open |
| Arbok (`0024_arbok`) | `acid` | `ai/strike-arbok` | 1.83 | It raises its hood, sways once and spits |
| Ekans (`0023_ekans`) | `bite` | `ai/strike-ekans` | 1.05 | It coils, stays very still and shoots its head forward |
| Weezing (`0110_weezing`) | `sludgebomb` | `ai/strike-weezing` | 2.15 | Both heads breathe in, swell and cough forward |
| Nidoking (`0034_nidoking`) | `hornattack` | `ai/strike-nidoking` | 1.49 | It lowers its horn, stamps and drives upward |
| Tauros (`0128_tauros`) | `hornattack` | `ai/strike-tauros` | 1.49 | It scrapes the ground, drops its head and rams |
| Rhyhorn (`0111_rhyhorn`, `model="rhyhorn_male"`) | `hornattack` | `ai/strike-rhyhorn` | 1.49 | It leans on its back legs and rams with its horn |
| Onix (`0095_onix`) | `rockthrow` | `ai/strike-onix` | 1.75 | It lifts its head high, winds its body and whips forward |
| Geodude (`0074_geodude`) | `rockthrow` | `ai/strike-geodude` | 1.75 | It leans back on one hand and throws with the other |
| Graveler (`0075_graveler`) | `rockthrow` | `ai/strike-graveler` | 1.75 | It raises two arms and throws with both |
| Sudowoodo (`0185_sudowoodo`, `model="sudowoodo_male"`) | `rockthrow` | `ai/strike-sudowoodo` | 1.75 | It drops its disguise, looks around and throws |
| Aggron (`0306_aggron`) | `rockslide` | `ai/strike-aggron` | 1.05 | It roars with its chest out and stamps with both arms down |
| Sandslash (`0028_sandslash`) | `scratch` | `ai/strike-sandslash` | 1.2 | It curls a little, then opens and rakes with both claws |
| Dugtrio (`0051_dugtrio`) | `mudbomb` | `ai/strike-dugtrio` | 2.15 | The three heads dip one after another and pop up together |
| Quagsire (`0195_quagsire`, `model="quagsire_male"`) | `mudbomb` | `ai/strike-quagsire` | 2.15 | It leans back slowly with a happy face and spits |
| Meganium (`0154_meganium`) | `razorleaf` | `ai/strike-meganium` | 1.5 | It lowers its neck in a circle and flings its petals forward |
| Bayleef (`0153_bayleef`) | `razorleaf` | `ai/strike-bayleef` | 1.5 | It swings its head leaf like a whip |
| Ivysaur (`0002_ivysaur`, `model="ivysaur_male"`) | `razorleaf` | `ai/strike-ivysaur` | 1.5 | It bends its front legs and shakes the bud forward |
| Grovyle (`0253_grovyle`) | `absorb` | `ai/strike-grovyle` | 1.2 | It crosses its arm leaves and opens them toward the target |
| Leafeon (`0470_leafeon`) | `razorleaf` | `ai/strike-leafeon` | 1.5 | It turns on its front feet and flicks its tail leaf |
| Roserade (`0407_roserade`, `model="roserade_male"`) | `magicalleaf` | `ai/strike-roserade` | 1.5 | It bows, crosses its bouquets and throws them open like a dancer |
| Ludicolo (`0272_ludicolo`, `model="ludicolo_male"`) | `bubblebeam` | `ai/strike-ludicolo` | 1.82 | Two dance steps, hands up, and it blows on the beat |
| Rillaboom (`0812_rillaboom`) | `razorleaf` | `ai/strike-rillaboom` | 1.5 | It beats its chest twice and swings both arms down |
| Raticate (`0020_raticate`, `model="raticate_male"`) | `superfang` | `ai/strike-raticate` | 1.05 | It shows its teeth, pulls its head back and bites |
| Furret (`0162_furret`) | `quickattack` | `ai/strike-furret` | 1.34 | It stands tall like a post, then folds and darts |
| Kangaskhan (`0115_kangaskhan`) | `pound` | `ai/strike-kangaskhan` | 1.25 | It guards its pouch with one arm and swings the other |
| Ursaring (`0217_ursaring`) | `scratch` | `ai/strike-ursaring` | 1.2 | It rises to its full height and drops one heavy paw |
| Persian (`0053_persian`) | `scratch` | `ai/strike-persian` | 1.2 | It stretches low, flicks its tail and swipes once |
| Lopunny (`0428_lopunny`) | `pound` | `ai/strike-lopunny` | 1.25 | It bounces twice and swings its ears with its whole body |
| Bibarel (`0400_bibarel`, `model="bibarel_male"`) | `superfang` | `ai/strike-bibarel` | 1.05 | It chews twice, leans in and bites |
| Clefairy (`0035_clefairy`) | `pound` | `ai/strike-clefairy` | 1.25 | It winds its small arm in circles and hits, a little proud |
| Wigglytuff (`0040_wigglytuff`) | `bodyslam` | `ai/strike-wigglytuff` | 1.2 | It breathes in until it is round, bounces and drops |
| Chansey (`0113_chansey`) | `eggbomb` | `ai/strike-chansey` | 1.8 | It takes its egg with both hands, says sorry and throws it |
| Togekiss (`0468_togekiss`) | `fairywind` | `ai/strike-togekiss` | 1.65 | It lifts both wings and lets one wide, soft beat go |
| Mawile (`0303_mawile`) | `crunch` | `ai/strike-mawile` | 1.05 | It turns its back, and the big jaw on its head snaps over |
| Swellow (`0277_swellow`) | `aerialace` | `ai/strike-swellow` | 1.25 | It folds its wings, tips forward and cuts through |
| Staraptor (`0398_staraptor`, `model="staraptor_male"`) | `closecombat` | `ai/strike-staraptor` | 1.43 | It beats its wings hard and strikes with its claws first |
| Fearow (`0022_fearow`) | `aerialace` | `ai/strike-fearow` | 1.25 | It pulls back its long neck and stabs with its beak |
| Lycanroc (`0745_lycanroc`, `model="lycanroc_midday"`) | `crunch` | `ai/strike-lycanroc` | 1.05 | It lowers its chest, shows its teeth and jumps into the bite |
| Incineroar (`0727_incineroar`) | `firefang` | `ai/strike-incineroar` | 1.05 | It flexes, steps in and bites with its shoulders behind it |
| Grimmsnarl (`0861_grimmsnarl`) | `playrough` | `ai/strike-grimmsnarl` | 1.32 | It sweeps its hair back and swings an oversized fist |
| Toxtricity (`0849_toxtricity`, `model="toxtricity_amped"`) | `thundershock` | `ai/strike-toxtricity` | 1.22 | It strums its chest like a guitar, and the last chord is the shock |
| Walrein (`0365_walrein`) | `icefang` | `ai/strike-walrein` | 1.05 | It lifts its heavy head and drops its tusks |
| Mamoswine (`0473_mamoswine`, `model="mamoswine_male"`) | `powdersnow` | `ai/strike-mamoswine` | 1.83 | It lowers its tusks, swings its trunk up and blows |
| Froslass (`0478_froslass`) | `icywind` | `ai/strike-froslass` | 1.85 | It hides behind its sleeve, then blows from an open hand |
| Venomoth (`0049_venomoth`) | `psybeam` | `ai/strike-venomoth` | 1.43 | It raises its wings, holds, and pushes the air with one beat |
| Galvantula (`0596_galvantula`) | `stringshot` | `ai/strike-galvantula` | 1.25 | It lifts its back and fires with its front legs planted |
| Vikavolt (`0738_vikavolt`) | `thunderbolt` | `ai/strike-vikavolt` | 1.32 | It lowers its jaws like a rail gun and is pushed back |
| Electrode (`0101_electrode`) | `thundershock` | `ai/strike-electrode` | 1.22 | It rolls back a little, shakes and snaps forward |
| Magneton (`0082_magneton`) | `thundershock` | `ai/strike-magneton` | 1.22 | Its three bodies draw close, turn, and spring apart |
