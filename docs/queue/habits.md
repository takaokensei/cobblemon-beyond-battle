# Species habits

For a fast, cheap model. One agent takes one row. Read [the queue rules](README.md) first.

**Everything here is taken?** Go on with [strike bodies](strikes.md), for the same kind of model.

A partner that waits next to its trainer does something that only its species would do. It plays now and then, 20 to 45 seconds apart, while nothing else happens. An order always wins.

**Result.** One new file, `src/main/resources/assets/companions/bedrock/animations/companions_habit_<species>.animation.json`, with one clip, `animation.companions_habit_<species>.habit`. `Habits.kt` finds it by its name. Change no Kotlin, and never touch `companions_<species>.animation.json`: other agents work there.

**How.** Copy `tools/blender/habit_pikachu.py` to `tools/blender/habit_<species>.py`. It calls `habit()` in `charge_rig.py`, which goes into the pose, keeps it alive and comes back to idle. Read the comments at the top of `charge_rig.py` first.

- `TURNS`: bone, turn in degrees in the space of the model (x pitches up, y rolls, z yaws to the left), how late it starts, and how far it swings while the gesture lasts.
- `PLANTS`: the feet that stay on the floor, and hands that go to a place, in blocks from where they rest. To rub something, keep the hands there and move the head.
- `seconds`: from 2 to 4.
- Load the model with the folder in the row, for example `Pokemon(JAR, "0025_pikachu", "ground_idle", model="pikachu_male")`. Use `model=` only when the files in the jar have a second name. Print the real bone names first. If the idle clip has another name, use the one that the species has.
- When the model cannot do the row, because a part is missing, make another gesture that people know from that species, and say so.

**Rules**

- A player who sees it for the first time must be able to name what it does. Shrink the pictures to 150 px and ask yourself. If you cannot tell, double the main angles.
- Render the front and also from behind and above, where the player usually is.
- The first and the last frame are exactly the idle pose. Nothing sinks into the floor, no part comes loose and nothing cuts through the body.
- Improve it at least twice after you look at it.

**Checks, once each:** `python3 -m unittest discover -s tools -p 'test_*.py'`; the file is valid JSON; every animated bone exists in the model; the printed floor values are never below -0.02; `git diff --check`. You need bpy 5.3.1 on Python 3.13 and `local/cobblemon.jar`. The reviewer builds the mod and films many species at once, so do not spend time on Gradle, xvfb or PulseAudio.

**Picture.** One file of at most 300 KB in `docs/experiments/habit-<species>/`, with five moments in both views.

| Species | Branch | What it does |
|---|---|---|
| Bulbasaur (`0001_bulbasaur`) | `ai/habit-bulbasaur` | It sniffs the ground, then the bulb on its back wobbles |
| Charmander (`0004_charmander`) | `ai/habit-charmander` | It holds its tail in front and blows gently on the flame |
| Squirtle (`0007_squirtle`) | `ai/habit-squirtle` | It pulls its head into the shell and peeks out twice |
| Eevee (`0133_eevee`) | `ai/habit-eevee` | It sits and scratches behind its ear with a back foot |
| Arcanine (`0059_arcanine`) | `ai/habit-arcanine` | It stretches with the front low and the back high, then shakes its mane |
| Growlithe (`0058_growlithe`) | `ai/habit-growlithe` | It turns after its own tail and stops, a little ashamed |
| Vulpix (`0037_vulpix`) | `ai/habit-vulpix` | It licks a front paw while its tails open and close |
| Meowth (`0052_meowth`) | `ai/habit-meowth` | It flips its coin up with a paw and looks at it |
| Psyduck (`0054_psyduck`) | `ai/habit-psyduck` | It holds its head with both hands and sways |
| Machamp (`0068_machamp`) | `ai/habit-machamp` | It flexes one pair of arms, then the other |
| Gengar (`0094_gengar`) | `ai/habit-gengar` | It laughs without a sound, with its shoulders and belly shaking |
| Haunter (`0093_haunter`) | `ai/habit-haunter` | Its hands drift away, wave at each other and come back |
| Cubone (`0104_cubone`) | `ai/habit-cubone` | It looks down, taps its bone on the ground and holds it close |
| Snorlax (`0143_snorlax`) | `ai/habit-snorlax` | It scratches its belly slowly and yawns |
| Lapras (`0131_lapras`) | `ai/habit-lapras` | It raises its neck and sways it as if it sings |
| Dragonite (`0149_dragonite`) | `ai/habit-dragonite` | It stretches both wings, one after the other |
| Dratini (`0147_dratini`) | `ai/habit-dratini` | It rises like a question mark and wiggles its ear fins |
| Mew (`0151_mew`) | `ai/habit-mew` | It curls up in the air and rolls over |
| Togepi (`0175_togepi`) | `ai/habit-togepi` | It rocks from side to side until it almost falls |
| Totodile (`0158_totodile`) | `ai/habit-totodile` | It snaps its jaws at the air and hops |
| Cyndaquil (`0155_cyndaquil`) | `ai/habit-cyndaquil` | It curls up, trembles and opens again |
| Chikorita (`0152_chikorita`) | `ai/habit-chikorita` | It swings the leaf on its head in circles |
| Wooper (`0194_wooper`) | `ai/habit-wooper` | It sways its whole body and smiles |
| Mudkip (`0258_mudkip`) | `ai/habit-mudkip` | It raises its head fin and turns it, feeling the air |
| Torchic (`0255_torchic`) | `ai/habit-torchic` | It scratches the ground with one foot, then the other |
| Treecko (`0252_treecko`) | `ai/habit-treecko` | It leans back with its arms crossed and looks away |
| Ralts (`0280_ralts`) | `ai/habit-ralts` | It holds the edge of its dress and bows a little |
| Skitty (`0300_skitty`) | `ai/habit-skitty` | It tries to catch the end of its tail with its paws |
| Absol (`0359_absol`) | `ai/habit-absol` | It raises its head and stares at the horizon, very still, with only the fur moving |
| Bagon (`0371_bagon`) | `ai/habit-bagon` | It bangs its head forward as if it practices to fly |
| Piplup (`0393_piplup`) | `ai/habit-piplup` | It puffs up its chest and pats it |
| Chimchar (`0390_chimchar`) | `ai/habit-chimchar` | It scratches its head and its side at the same time |
| Turtwig (`0387_turtwig`) | `ai/habit-turtwig` | It digs one front foot in and basks with its head up |
| Riolu (`0447_riolu`) | `ai/habit-riolu` | It throws two quick punches and settles its guard |
| Gible (`0443_gible`) | `ai/habit-gible` | It opens its mouth very wide and shuts it |
| Munchlax (`0446_munchlax`) | `ai/habit-munchlax` | It looks for food in its own fur |
| Oshawott (`0501_oshawott`) | `ai/habit-oshawott` | It takes the shell off its belly and polishes it |
| Snivy (`0495_snivy`) | `ai/habit-snivy` | It crosses its arms and lifts its nose |
| Tepig (`0498_tepig`) | `ai/habit-tepig` | It sneezes and jumps back in surprise |
| Zorua (`0570_zorua`) | `ai/habit-zorua` | It looks over its shoulder and covers a laugh with a paw |
| Litwick (`0607_litwick`) | `ai/habit-litwick` | Its flame leans to one side and the body follows |
| Axew (`0610_axew`) | `ai/habit-axew` | It sharpens its tusks with quick turns of the head |
| Froakie (`0656_froakie`) | `ai/habit-froakie` | It adjusts the foam around its neck |
| Fennekin (`0653_fennekin`) | `ai/habit-fennekin` | It brushes the fur of its ears with a paw |
| Rowlet (`0722_rowlet`) | `ai/habit-rowlet` | It turns its head almost all the way round and back |
| Litten (`0725_litten`) | `ai/habit-litten` | It washes its face like a cat |
| Popplio (`0728_popplio`) | `ai/habit-popplio` | It claps its flippers and balances its nose |
| Rockruff (`0744_rockruff`) | `ai/habit-rockruff` | It rubs its neck on the ground |
| Mimikyu (`0778_mimikyu`) | `ai/habit-mimikyu` | It tidies its cloth and straightens the head |
| Scorbunny (`0813_scorbunny`) | `ai/habit-scorbunny` | It bounces on its feet to warm up and kicks |
| Sobble (`0816_sobble`) | `ai/habit-sobble` | It hides its face behind its hands and peeks |
| Grookey (`0810_grookey`) | `ai/habit-grookey` | It drums on the ground with both hands |
| Yamper (`0835_yamper`) | `ai/habit-yamper` | It spins once and pants |
| Wooloo (`0831_wooloo`) | `ai/habit-wooloo` | It rolls a little to one side and comes back |
| Sprigatito (`0906_sprigatito`) | `ai/habit-sprigatito` | It kneads the ground with its front paws |
| Fuecoco (`0909_fuecoco`) | `ai/habit-fuecoco` | It swings its head to a song that only it hears |
| Quaxly (`0912_quaxly`) | `ai/habit-quaxly` | It combs the feathers on its head with a wing |
| Pawniard (`0624_pawniard`) | `ai/habit-pawniard` | It scrapes one blade against the other |
