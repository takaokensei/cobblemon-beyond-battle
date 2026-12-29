# Repair anvils with a Steel partner

Once the host allows field work with `/companions work allow`, turn it on with **Shift + G**. Choose a Steel partner, aim at a damaged or chipped anvil and press **G** or give the Portuguese work order *trabalha*. The partner uses Bullet Punch. Metal Coat and Steel Gem boost field strength.

- **Placed anvils** stay in place and keep their facing. Stronger partners reach more connected anvils. Each block needs permission.
- **Loose anvils** come back as items. Drop a stack and aim at the ground beside it. One order repairs up to four of one damage grade, one for one. Damaged items take priority over chipped ones. Named or otherwise customized stacks are excluded.
- The [recipe](../../../src/main/resources/data/companions/companions/field_work/steel.json) uses the existing field cooldown with a six-second minimum. Ore prospecting is separate.

## Comparison

On main at `9e86e86`, G left all three anvils unchanged. The frames below show the same arrangement in one run of the new recipe. The left and center anvils lose their cracks. The anvil on the right stays damaged because a Fabric listener vetoes its repair.

| Before G | Bullet Punch | After |
| --- | --- | --- |
| ![Two damaged anvils and one chipped anvil](before.png) | ![Bullet Punch lands on the center anvil](impact.png) | ![Only the protected anvil is still cracked](after.png) |

![Two repaired anvils delivered to the hotbar](delivery.png)

## Reproduce after building

- `python3 tools/steel/capture.py --baseline /path/to/main.jar` checks the old behavior.
- `python3 tools/steel/capture.py` uses the real key and checks the integrated server for facing, protection, delivery and cancellation. Only the first scene hides the HUD.
- `python3 tools/steel/server.py` appends four extra cases to a disposable copy of the GameTest suite. The last case counts anvils on the ground and in the inventory throughout the trip. The standard runner and its expected count remain unchanged.

These are automated runs. The claim is simulated and sound was not heard.
