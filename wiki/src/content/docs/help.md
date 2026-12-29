---
title: Help
description: Fix the most common problems.
---

If Minecraft won't open, start with [missing dependencies](#fabric-reports-a-missing-dependency) or [crashes](#the-game-crashed). The keys below are the defaults. If you changed them, check **Options → Controls → Key Binds**.

## A quick check in the world

Send out one partner with **R**. Stand a few blocks away on open ground and type `/companions order come here` in chat. Watch for your partner to walk toward you. Then try the same order by voice. Close chat, hold **V**, say *come here* and release **V**.

- If typing works but speaking fails, check the microphone and language below.
- If neither works, go to [partner orders](#my-partner-ignores-an-order).
- If your partner comes over but won't change a block, check [field work](#field-work-does-nothing).

## I can't get the microphone to work

Hold **V** with no menu open and the HUD visible. Look for a microphone above your partner or above the hotbar. Its bars should move as you speak. If nothing appears, check the binding for **Voice • Push-to-Talk (hold)**.

| What you see | What to try |
|---|---|
| “Getting voice, just once” | The first use needs an internet connection. Wait for “Ready! Hold and speak” and hold **V** again. |
| “Download failed. Press again” | Check your connection and press **V** to retry setup. |
| “Your microphone is silent” | Unmute the mic, select it as the system's default input and check that the input meter moves in your sound settings. |
| “Voice failed. Check your microphone” | Connect the mic, allow desktop apps to use it and retry. If it fails again, look for `Voice failed` in `logs/latest.log`. |
| “Voice does not run on this system” | Use the **Y** wheel or type orders in chat. |

## The microphone works but the order isn't understood

A question bubble can appear instead of “Could not understand the voice command.” or “Did not hear that clearly. Repeat the order.”

1. Open **Y → Settings → Voice language**. Choose **English** or **Portuguese** to match the language you speak.
2. Close the wheel. Hold **V** for the whole phrase and release it as soon as you finish. If you see “Time up. Release to retry”, release **V** and try a shorter phrase.
3. Try *come here* in English or *vem aqui* in Portuguese. If that works, check [supported phrases and moves](../voice/) or choose the move from the wheel.

## My partner ignores an order

| What you see | What to try |
|---|---|
| “Send out a Pokémon first (R key).” | Send out your Pokémon. With several out, press **H** to cycle through them and check the active name. |
| “Move closer to an available partner.” | Walk closer to your partner and try again when it is free. |
| “Partner is catching its breath.” | Wait for the cooldown to end before ordering another move. |
| “Could not find a path to you.” | Move to the same side of obstacles as your partner and repeat the order. |
| “Step out of your partner's line of fire.” | Move to one side so your partner has a clear shot at the target. |

To cancel a running order, press **Backspace** or type `/companions stop`. If **G** starts work when you want a move, type `/companions work off`.

## Field work does nothing

Field work changes the world. Back up the world before enabling it for the first time.

1. The single-player owner or a server operator runs `/companions work allow` once for the world. If you see “This server does not allow field work”, ask the operator.
2. Send out a partner and type `/companions work on`. **Shift + G** toggles your own setting. If you see “Field work off”, you just turned it off. Check for the badge beside the hotbar after rejoining.
3. With the default recipes, send out a Fire type, aim at an unlit, dry campfire within 16 blocks and tap **G** without sneaking. Watch for the campfire to light.

“You cannot change things here” means the area is protected. Try somewhere you can build. If your partner has nothing to do there, check the [type and target combinations](../field-work/). Servers can change recipes with data packs.

## Fabric reports a missing dependency

Read the first missing mod or version named by Fabric. Check the instance you actually launched against these requirements.

| Component | Version |
|---|---|
| Minecraft | 1.21.1 |
| Java | Use a current Java 21 patch release |
| Fabric Loader | 0.19.5 or newer |
| Fabric API | 0.116.18 or newer for Minecraft 1.21.1 |
| Cobblemon | 1.8.4+1.21.1 for Fabric |
| Fabric Language Kotlin | 1.13.6 or newer, bundled with Cobblemon |

Check for duplicate versions in that instance's `mods` folder. If you see “Install the same version of Beyond Battle on your client”, match your client to the server's Beyond Battle version.

## The game crashed

Before launching again, open the affected instance's game folder and copy the following files. A new launch can replace the latest log.

- `logs/latest.log` from the failed run, even if Minecraft never reached the title screen.
- The matching `crash-reports/crash-*.txt`, if one exists.
- The matching `hs_err_pid*.log` if Java closed abruptly and left one in the game folder.

Send the full files with the steps that caused the crash, the exact message, your mod list and versions, and whether you played alone or on a server. If the server crashed, ask its operator for the server log and crash report from the same time. Remove private details such as server addresses and access tokens before sharing.

[Open an issue](https://github.com/takaokensei/cobblemon-beyond-battle/issues/new/choose) and attach them there.
