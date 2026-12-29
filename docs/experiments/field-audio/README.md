# Flamethrower audio

Cobblemon Fabric 1.8.4 supplies both sounds. The two entries in
`assets/companions/sounds.json` preserve localized subtitles and delegate
to the official events by ID. No move recordings are copied.

| In the field | Cobblemon event |
| --- | --- |
| Start charging at the partner | `cobblemon:move.flamethrower.actor` |
| First confirmed contact at the target | `cobblemon:move.flamethrower.target` |

The field move has its own server clock. The actor clip rises over roughly
0.4 seconds, matching the eight charge ticks. It plays once. Ignition raises
the gain and starts following the animated mouth every tick. At rest the
mouth tracking loop stops and the same voice fades over six ticks. Only the actor and target events submit sounds to Minecraft.
Cancellation stops both instances immediately without playing a tail.

No additional surface layer is enabled. The previous material experiment
is in commit 4c53628. Only reconsider it after a level-matched listening
test shows clearer contact without masking the official hit.

## Check the resolved audio

Run `python3 tools/lab.py client` in a disposable instance for phase order,
cancel, alignment and safety. The demo probe uses the isolated PulseAudio sink and microphone to exercise the sound engine
without speakers. A sound listener records the actual file chosen after
resource resolution. The test checks these results.

- The first cast resolves exactly one `flamethrower_actor.ogg` and one
  `flamethrower_target.ogg` under `cobblemon:sounds/move/flamethrower/`.
- The second cast resolves the actor once. Cancel before contact and check
  that the actor becomes inactive without a second target sound.
- For manual listening, use a disposable world. Aim at stone, wood and
  iron in turn and press **G**. Each hit should have the same official
  timbre. Press **Backspace** during wind-up and again during a new jet.
  No extra impact should follow cancellation.
