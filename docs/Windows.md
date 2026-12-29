# Install and test on Windows with Prism Launcher (`0.2.0-m2`)

This guide uses the isolated **Profile A** in a new world. All destructive behavior stays **off by default**: no damage, terrain fire, broken blocks, PP consumption, PvP or real wood gathering.

> **Status:** **M2 (`0.2.0-m2`)** review build. The product is **not accepted yet**. The goal of this guide is to validate, by eye and by ear, the five defects fixed since `0.1.2-m1`.

## 1. SHA-256 hashes for this version

| File | SHA-256 |
|---|---|
| `companions-0.2.0-m2.jar` | `bc081ed21c7a927c7980273a7c3f50ea3b54db25e9e469ef48b7e2da7e14ede0` |
| `Companions-A-0.2.0-m2.mrpack` | `74d246ba7d2566baa46b1239ae936c822a861a95da676cdc1f6211c6e50dbdf7` |
| `Companions-B-0.2.0-m2-Windows.zip` | `0c04e0450b791f7289c4186c9f7f770e6b411db6289378dd42f821caf1a1ec64` |
| `Companions-C1-0.2.0-m2.mrpack` | `9060a8a7d3c96a3134aab9d793afbbdae91fdda0db6cd80f1fc571a42c19a95b` |
| `Companions-C2-0.2.0-m2.mrpack` | `adec5cce636df0ca1a1a4bd7c279bebd29ad01eda8bbedaefe79c1734ad407b5` |

Quick check in PowerShell:

```powershell
Get-FileHash -Algorithm SHA256 .\Companions-A-0.2.0-m2.mrpack
```

**Download without compiling:** open the PR on GitHub, go to **Checks → Verify Companions → Summary** and download `companions-packages`. It is available for 14 days.

Packages downloaded from CI come with their own `SHA256SUMS`. Compare against that file, since a different build machine may produce different hashes.

## 2. Import Profile A

1. Install [Prism Launcher for Windows](https://prismlauncher.org/download/windows/) and sign in with your authorized account. Under **Settings → Java**, keep **Autodetect Java version** and **Auto-download Mojang Java** on (Java 21 64-bit).
2. Click **Add Instance → Import → Browse**, choose `Companions-A-0.2.0-m2.mrpack` and confirm.
3. In the warning about a mod outside Prism's catalog, confirm that the only local entry is `mods/companions-0.2.0-m2.jar`.
4. Under **Edit → Version**, check **Minecraft 1.21.1** and **Fabric Loader 0.19.5**. Under **Mods**, check the three JARs:
   - `fabric-api-0.116.18+1.21.1.jar`
   - `Cobblemon-fabric-1.8.4+1.21.1.jar` (it already includes Fabric Language Kotlin `1.13.6+kotlin.2.2.20`, so do not install a second copy)
   - `companions-0.2.0-m2.jar`
5. Click **Launch**.

## 3. Default controls (no conflict with Cobblemon)

| Key | Action |
|---|---|
| **G** | Order the active partner to the block or mob under the crosshair (also confirms a pending order). Hold to charge a stronger move, let go to strike |
| **Backspace** | Cancel the order immediately, in any phase |
| **H** | Cycle the active partner when more than one Pokémon is out |
| **V** (hold) | Speak an order in Portuguese. The first press sets [voice](voice.md) up |

To change them, open **Controls → Beyond Battle**.

## 4. Quick test script (Survival or Creative)

1. Create a new world called **Companions M2 Training**, in **Survival** or **Creative**, with commands allowed.
2. Put a Charmeleon with Flamethrower in your party (for example `/givepokemon charmeleon level=40 moves=flamethrower`) and send it out with **R**.
3. **Distance and behind-the-trainer test:** build a 3 × 3 stone wall. Stand between Charmeleon and the wall, or leave Charmeleon with its back to the wall, and press **G** while aiming at a wall block.
   - Expected: Charmeleon sidesteps the trainer if needed (`APPROACH`), visibly turns body and head (`AIM`), braces and opens its mouth (`CHARGE`), fires the jet from its mouth to the wall (`FIRE`) and recovers smoothly (`REST`).
4. **Parallax test:** stand 3 blocks to the side of Charmeleon and aim at the same wall block with **G**. Expected: it works without a 5 cm error.
5. **Safe entity test:** aim at a mob (for example a zombie) and press **G**. Expected: a full visual jet with no damage, fire or PP consumption.
6. **Cancellation test:** press **Backspace** during preparation, during the jet and during recovery. Expected: the jet, Snowstorm particles and sound loop stop at once, with no late impact sound if canceled before contact.
7. **Gather wood:** allow [field work](field-utilities.md#using-it), aim at a tree and type `/companions order chop that tree`. The partner cuts it and brings the logs. `/companions order pega madeira pra mim` finds the closest tree by itself.
8. **Safety and audio check:** confirm that health, blocks and PP are unchanged. Judge on headphones or speakers whether the five original sounds (`charge`, `ignite`, `loop`, `impact`, `tail`) sound natural, without clicks at the loop seam or abrupt cuts.

### Type an order in English or Portuguese

Send out a partner with **R**, aim, then type `/companions order come here`. It accepts English and Portuguese phrases, and so does [voice](voice.md) with **V**.

| Try after `/companions order` | What happens |
|---|---|
| `fetch`, `pick up those items` | Bring back loose items near the crosshair. |
| `come here`, `stay put`, `follow me` | Come once, wait in place or keep following. |
| `attack that monster`, `guard me`, `stop defending me` | Attack once, enable defense or turn defense off. |
| `use Thunderbolt there`, `Squirtle, use Water Gun` | Use a known move at your aim. Name a partner that is already out. |
| `work here`, `help here` | Do one job or keep helping around this spot. [Field work rules](field-utilities.md#using-it) still apply. |
| `enable field work`, `turn off work` | Change your field work setting. |
| `get some wood`, `Squirtle, mine stone`, `mine ore` | Look for wood, stone or ore. For a specific ore, try `mine iron`. Coal, copper, gold, redstone, lapis, diamond and emerald also work. |
| `yes`, `no` | Confirm or decline a pending question. |
| `stop`, `cancel`, `don't attack` | Cancel the current order and clear a pending question. |

Other commands and Portuguese examples
- `/companions order <phrase>` (for example `/companions order Charmeleon, use flamethrower here`)
- `/companions stop` (cancel)
- `/companions order don't use flamethrower` or `/companions order don't chop that tree` (cancel the current order and discard any pending confirmation). A standalone `não` only declines a pending confirmation.
- `/companions partner` (cycle partner)
- `/companions status`

Diagnostic commands are kept apart in `/companions debug range` and `/companions debug test`.

### Partner orders

Send out a partner with **R**. Select one with **H** if several are out. No particular species, move or held item is required. Type the command or hold **V** and say just the Portuguese phrase.

| Command | What happens |
|---|---|
| `/companions order fetch the items` | Aim at the ground next to loose items. The partner runs over, carries a stack above its head and returns to you. “Pega os itens” works too. |
| `/companions order come here` | Come to me once. |
| `/companions order work here` | Do useful work on the aimed block or items: cook, water, harvest or power things. [Turn it on first](field-utilities.md#using-it). |
| `/companions order help here` | Keep helping around this spot: Water partners water dry soil, Grass partners harvest and replant, and all of them bring you the drops. `/companions stop` or walking away ends it. |
| `/companions order stay` | Wait at the current spot. |
| `/companions order follow me` | Follow me as I move. |
| `/companions order attack` | Use the strongest move on the monster near the crosshair. |
| `/companions defense off` | The partner stops defending you by itself. `on` turns it back on. |
| `/companions status` | Check what the active partner is doing. |

**Try it in 30 seconds.** Use `/companions order follow me`, stop beside your partner and look at it. It answers the call with a note and turns to meet your eyes. Point across the path to have it look with you. Stand still and keep looking down the path for about four seconds. A grounded partner lowers its head and settles into its species’ sleeping pose if available. It sleeps through small steps and a turned head. Walk away or cancel to wake it. Only you see the nap. It never applies sleep status. **F5** gives a wider view. The same gaze works with `fica` when you are close by and in sight.

Use `come here` for a one-time visit. A heart marks arrival. Listen for the arrival cue and watch for the partner’s happy animation or cry when it reaches you or completes a delivery. For a bigger celebration, aim beside a loose item and say `fetch the items`. Watch above the partner as the last stack enters your inventory. Only the trainer receives these particles and sounds. Other players can see the turn.

The server selects up to eight visible drops within three blocks of the aimed point and within 16 blocks of you. One order can make several trips. Wait for a newly tossed item to become collectible. A drop reserved for someone else stays put. If someone gets there first, the partner skips that drop.

Stay within 22 blocks of the partner. For fetch and come, a blocked route times out after 12 seconds per leg at 20 ticks per second. **Backspace**, `/companions stop`, switching partners or a new direction ends the current trip. The original stack falls where the partner was carrying it if interrupted. If the main inventory cannot fit the entire stack, it stays beside the partner on return. Pickup resumes after one second. Creative players need enough room for the whole returned stack.

### Monsters

When a monster hurts you, your partner answers with its strongest move until the monster is gone. A move you order hurts monsters too. Nothing else is hurt: no players, animals, villagers or Pokémon, and nothing catches fire. Endermen, zombified piglins and monsters with a name are left alone until they turn on you. The partner needs a damaging move from [the list](../src/main/kotlin/dev/companions/action/OfficialMoveCatalog.kt) or Flamethrower. The game rule `companionsFightMonsters` turns all of this off for the world.

## 5. Optional profiles (separate)

- **Profile B (Cobbleverse 1.8.1):** extract `Companions-B-0.2.0-m2-Windows.zip` into a new folder and run `.\Montar-Cobbleverse.ps1`. Do not mix or redistribute the assembled `.mrpack`.
- **Profiles C1 and C2:** import `Companions-C1-0.2.0-m2.mrpack` (CobbleStrike in `VISUALS_ONLY`) and `Companions-C2-0.2.0-m2.mrpack` (Fight or Flight with attacks, defense and auto-battle off) into **separate instances**. Never copy comparators into A or B.

## 6. Diagnostics and removal

- For detailed telemetry (`FieldLab`, `mouthDot`, `FieldAudio`), add `-Dcompanions.trace=true` to the test instance's JVM arguments and check `logs/latest.log`.
- To compare particles only, without the drawn light of Flamethrower, add `-Dcompanions.particlesOnly=true`.
- The light camera shake of Flamethrower follows **Options > Accessibility Settings > Distortion Effects**. At 0% it is off.
- To remove it, close the game and delete the test instance, or just disable `companions` under **Mods**.
