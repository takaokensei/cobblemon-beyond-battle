# The partner answers

Read the pictures left to right. The top row shows **stay** and **unknown order**. Below are the **full inventory warning** and **push to talk**. The tutorial and TM notices belong to the base game and Cobblemon.

## Before

![Stay and rejection text, long warning and listening panel](before.jpg)

## After

![Partner response, question bubble, short warning and microphone](after.jpg)

## Reproduce

1. Send out one partner and face it. Try `/companions order fica`, then `/companions order xyzzy`. Watch the head and the space just above it. Try `/companions stop` while the stay order is active.
2. Hold V and say “vem aqui”. Check the two sides of the microphone while speaking, then release. See [voice setup and local debugging](../../voice.md).
3. With a full inventory, ask the partner to fetch a dropped item that cannot stack. Check the ground and the short warning. The screenshot exercises only the warning.

## Capture notes

The first three views use [AnswerProbe.java](../../../tools/answers/AnswerProbe.java) as the sole test client entry point in a fresh demo instance with `-Dfieldlab.disposableDemo=true`, GUI scale 2 and an 854 × 480 window. The first two orders go through the server. The third injects the translated warning into the GUI. The last image comes from `python3 tools/lab.py client` with a virtual microphone. Both sets use the same probes. Before is `d39cdf3` and after is `5ac8d03`.

Cobblemon supplies the partner, name and existing cry action. The client briefly adjusts the normal look direction during entity rendering and restores it afterward. An attack keeps its own performance. The question particle in Amnesia belongs to a timed move, so the client draws a small bubble anchored to the visible partner instead. No assets are copied. The meter uses the same audio samples as recognition.

The server sends ordinary reply text without a partner ID. The client prefers the partner name selected with H, otherwise the nearest visible owned partner within its search box. Identically named partners and orders addressed to another partner can make the visual cue ambiguous. This does not select the server actor. Head movement depends on the species rig. Screenshots cannot establish sound quality or microphone responsiveness on physical hardware.
