# A mind of its own

[Watch the 13.6 second silent client capture](idle.mp4). Both partners are level 30 with friendship 70. The trainer sends no orders. On the left, Naive closes in on the flowers and sniffs. On the right, Relaxed curls up. They wake or turn to play as their needs change.

| Before on b44b7fb | After |
| --- | --- |
| ![Two standing partners](before.png) | ![One sniffing and one resting](after.png) |

The stills show tick 92 of two fresh demo worlds. The cleared patch, flowers and spawn offsets match. Surrounding terrain and natural AI vary. The film crops the center of the 854 × 480 client every other tick, starting at tick 20. This is an automated capture. Sound was not heard.

## Try it

Stand within six blocks of a free partner, with small flowers nearby. Leave it off duty for a few seconds. A curious partner approaches a flower, a playful one hops near another free partner, and a tired one can nap on dry ground. They also watch mobs, look toward a lit campfire without walking into it, or come over for attention. The trainer sees private reactions. Giving an order takes priority.

Pet your partner with empty hands within eight seconds of a successful come or fetch. For two minutes it favors a visit or a game of fetch, respectively. For fetch, both field work switches must be on. Throw an item two to five blocks away. Only your own visible, settled throw aged two to twelve seconds can qualify. It must fit in your inventory. Turn field work off to opt out. The original dropped entity travels back, just as on an explicit fetch. A recent attacker can draw a wary look once within thirty seconds, without a new attack.

Decisions are local to the server, staggered every 80–98 ticks after the first choice. The search covers a four-block neighborhood and at most 147 loaded block positions per decision. Memories stay in RAM with the Pokémon and reset on trainer change or server restart. No new network request or save format.

## Reproduce the scene

Use the [standalone probe](../../../tools/mind/MindProbe.java) only in a fresh disposable demo directory. Compile with Java 21 against the same intermediary classpath as `lab.py probe`. Package its classes as a client-only Fabric mod with entrypoint `dev.companions.check.MindProbe` and id `mindprobe`. Use it as the only probe alongside profile A, with `--demo --width 854 --height 480`, `-Dfieldlab.disposableDemo=true` and `-Dcompanions.trace=true`. Check the server log for the two natures and the first SNIFF and NAP. From the new game directory:

```sh
ffmpeg -framerate 10 -pattern_type glob -i 'screenshots/mind_*.png' -vf 'trim=start_frame=9:end_frame=145,setpts=PTS-STARTPTS,crop=560:250:146:110' -an -c:v libx264 -pix_fmt yuv420p -crf 21 -movflags +faststart idle.mp4
```
