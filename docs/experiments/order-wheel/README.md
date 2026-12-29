# Partner orders from the crosshair

Send out a partner and aim at the ground near a drop. Press **Y** to open the wheel. The camera stays aimed at the world while you move the pointer. The world keeps running. Click a sector or use its number.

| Key | Direction | Order | Result |
| --- | --- | --- | --- |
| 1 | Up | Fetch | Bring back eligible drops near the aimed block. |
| 2 | Right | Follow | Keep up as the trainer moves. |
| 3 | Down | Stay | Wait at the partner's current position. |
| 4 | Left | Come | Approach the trainer once. |

Escape, right-click and clicks outside the sectors dismiss the menu without issuing an order. Backspace in the world cancels a running order. Use **H** before opening the wheel to change the active partner. Rebind **Open order wheel** in Controls under Companions.

The wheel sends the same four fixed phrases as the chat commands. The server resolves the active partner and target at selection time. Recalling a partner while the menu is open can change which available partner the server chooses. The client sends no item, position or partner ID.

## Reproduce

Run the build and `python3 tools/lab.py client` in a disposable environment. The additional probe uses the default Y mapping before the first cast, captures the closed menu, open menu and Fetch hover, checks Escape and clicks Stay after the existing fetch handoff screenshot. The installable mod contains neither probe. The original fetch test still uses the text packet.

Regenerate the wheel texture with `java art/order-wheel/DrawWheel.java` from the repository root. The four icons and selection sound come from the running game.

## Captures from the disposable client

| Before pressing Y | With the order wheel open |
| --- | --- |
| ![The aimed wall](wheel_before.png) | ![The same aim through the open menu](wheel_open.png) |

Run 52056135359 captured the neutral menu and logged Escape, diamond delivery and a click on Stay. The build, benchmark and 23 GameTests per profile (A, C1, C2) passed. The client reported 8/10 checks, with a minimum mouth alignment of 0.817 and five of six cast screenshots. These captures predate the hover descriptions and reply logging. No manual play or listening test was performed.

Run 52056872203 confirmed a server reply to Stay. The headless window ignored a cursor warp, so the probe now sends the screen a mouse-move event in GUI coordinates, just as it does for the click. All six cast screenshots were present, but the second cast reached 0.813 mouth alignment against the 0.85 minimum.

## Flamethrower capture dependency

Test the wheel together with #24 until its recovery fix lands on main. Checking out the wheel branch alone at its original base omits that fix.

In run 52057579250, the server fell 145 ticks behind. The client sent the second order during the first charge and canceled the first jet. Both fire views and the recovery frame were missing. The wheel had already closed.

The shared probe in 4d9103b waits for the recovery capture and DONE, then measures 70 server ticks before the repeat order. Verify all six distinct `m2_*.png` files and `aim_repeat.png` in the same run. The first cast must complete before the second begins. Only the second cast should be canceled. The 0.85 mouth alignment threshold applies to both casts.
