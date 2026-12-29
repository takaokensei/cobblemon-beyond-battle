# First field partner

On the first appearance of an owned, non-battling party member in the trainer's world, the action bar briefly shows the configured order-wheel key. The default is Y. The hint uses a hidden advancement for per-player, per-world persistence. The player can always open the wheel without having seen the hint.

The earlier clickable chat card, book interaction and chime have been removed following review. No new order, item use, command, sound or chat output is involved. The key component is resolved by the client.

## Disposable client check

Run the build and `python3 tools/lab.py client`. The wheel probe uses the default English setup. Check the single `WHEEL first hint` entry and `wheel_hint.png`. Compare with `wheel_open.png` and `wheel_fetch.png`. Escape should close the wheel. The existing probe clicks Stay after the diamond handoff, then the move showcase sends out additional partners without repeating the hint.

For a manual check in a fresh disposable world, rebind Open order wheel before sending out the first partner. Check the displayed key and the Portuguese translation. Recall and send out again, then reconnect. The line should stay gone. A second trainer should see it on their own first send-out.
