# Pick a move from the wheel

Aim at a block or mob, then press **Y**. Click a move on the left or press **5–8**. The distance beside each type is the maximum range from the partner. Hover for the full name. Scroll to see the next four moves when several partners are out. **1–4** still select the original orders. Escape and right-click dismiss the wheel. Backspace cancels a running order.

The list uses the local party's sent-out move sets and the existing attack catalog. Cobblemon supplies the translated move and type names, colors and type icons at runtime. Shared moves appear once. Use **H** before opening the wheel to give a partner priority. The server still resolves a partner that knows the move and checks the target, cooldown and safety rules. The client sends only a catalog phrase through the existing order command.

The list stays in place while you aim. A click rechecks the move against the current party. Reopen the wheel to see newly available moves.

## Reproduce

[Original wheel](before.png) from the automated client on main before this change. The only intervening commit on main changed when the disposable demo samples rest.

[Wheel with two attacks](after.png) from the first comparison. The original probe assumed one entry and clicked the gap between the two. It now locates the top row before clicking. In the second run a tutorial toast covered the range caption, so the final version puts the distance inside each row.

Run `python3 tools/lab.py client` in a disposable instance. Compare `wheel_open.png` and `wheel_move.png`. The first partner knows Flamethrower and can roll additional moves. The probe closes the wheel with Escape, reopens it, points at the move, clicks it and sends cancel immediately. It checks both server replies. The normal two casts and the later Stay check still run separately.

For multiple partners, send out two that know a shared move and more than four distinct supported moves in total. Check that scrolling changes the page, the shared move appears once, and a recalled partner's unique move no longer starts.
