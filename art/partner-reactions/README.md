# Say hello to a partner

Send out a partner and use `/companions order segue` or `/companions order fica`. Stop within five blocks, look at the partner and hold your sneak key for about half a second. The greeting leaves the action bar free for delivery confirmations and other messages.

The partner answers with rising pink hearts and its species' cry animation where supported. A held key gives one response. Release it and wait four seconds to greet again. With the two of you idle, a small sleep effect accompanies the head dip. Turn to wake the partner. Backspace cancels the order.

| Before | After |
| --- | --- |
| ![Crouch without a response](before.png) | ![Partner greets the trainer](answer.png) |
| ![Rest without a cue](rest-before.png) | ![Idle partner](rest.png) |

## How it works

The existing server gaze check samples eye contact through unobstructed blocks. Three crouching samples trigger the response. The server sends Cobblemon's animation and entity particle packets to the trainer only. No new client requests, status conditions, friendship gains or inventory changes. The first trial of `infatuate_actor` covered the face at close range. The smaller `infatuate_actorresidual` keeps the face clearer. The `sleep_actor` emitter starts shortly before the head dips. Its last particles can outlast the turn.

The 22-block limit still applies to new orders, fetch and come. A running stay or follow continues past that radius while the partner is active in the same dimension. Follow navigates in short legs. It never teleports or forces chunks to load. A recall or removed partner ends the order.

## Repeat the check

Run `python3 tools/reactions/capture.py` after assembling the JAR. The extra disposable probe presses the bound sneak key during the final eye contact of the existing demo, reads the active Bedrock clip and captures two close-ups. It keeps the normal client assertions. Compare `fetch_03_handoff.png` and `presence_01_greeting.png` in `run/screenshots` to verify that the greeting leaves the delivery confirmation alone. Look for `REACTION age=` in the client log and check the hearts in `reaction_189.png`. The captures come from separate disposable worlds. No third-party animation, model, particle or sound file is bundled here.
