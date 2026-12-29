---
title: Servers
description: Install on a server, choose what is allowed and set limits.
---

Install the same version of the mod on the server and on every client.

## What players can do by default

- Give orders and use moves. Moves hurt hostile monsters only.
- **Not** change blocks or items. An operator allows it with `/companions work allow`.

Field work asks for permission at each block, so spawn protection and adventure mode apply. Claim mods were not tested.

No group of people has played on a server yet. If you do, please [tell us how it went](https://github.com/takaokensei/cobblemon-beyond-battle/issues).

## Limits

Cobblemon Beyond Battle reads server-wide limits from one file:

```
config/companions-server.json
```

When the server starts and the file does not exist yet, the mod writes a default copy automatically. Running `/reload` reloads the file without restarting the server.

## Default file

```json
{
  "_doc": "reach: trainerAimBlocks (2..64), partnerControlBlocks (4..96). cooldowns: moveScale & workScale (0..10), minTicks (0..1200). work: allowed (true/false), disabledTypes (list of work types to block). Invalid values fall back to defaults with one log warning.",
  "reach": {
    "trainerAimBlocks": 16.0,
    "partnerControlBlocks": 22.0
  },
  "cooldowns": {
    "moveScale": 1.0,
    "workScale": 1.0,
    "minTicks": 0
  },
  "work": {
    "allowed": true,
    "disabledTypes": []
  }
}
```

## Keys and valid ranges

| Key | Default | Valid range | Effect |
| --- | --- | --- | --- |
| `reach.trainerAimBlocks` | `16.0` | `2.0` to `64.0` | Maximum crosshair distance (in blocks) for aiming moves, attacks, and field work. |
| `reach.partnerControlBlocks` | `22.0` | `4.0` to `96.0` | Maximum distance (in blocks) between trainer and partner for orders and field work. |
| `cooldowns.moveScale` | `1.0` | `0.0` to `10.0` | Multiplier applied to combat/move cooldown ticks (`0.0` removes move cooldown unless `minTicks` is set). |
| `cooldowns.workScale` | `1.0` | `0.0` to `10.0` | Multiplier applied to field-work cooldown ticks. |
| `cooldowns.minTicks` | `0` | `0` to `1200` | Minimum cooldown in ticks (20 ticks = 1 second) after any move or field-work action. |
| `work.allowed` | `true` | `true` or `false` | Server-wide switch for field work. Setting `false` blocks all field work even if the `companionsFieldWork` game rule is `true`. Setting `true` still requires the world's `companionsFieldWork` game rule and the player's own field-work switch. |
| `work.disabledTypes` | `[]` | Array of work type names | Blocks specific field-work types while leaving the rest enabled. Valid names: `bug`, `chop`, `dark`, `dragon`, `electric`, `fairy`, `fighting`, `fire`, `flying`, `ghost`, `grass`, `ground`, `ice`, `mine`, `normal`, `poison`, `rock`, `steel`, `telekinesis`, `water`. |

## Bad values and recovery

- Missing sections or keys keep their default values silently.
- Any wrong type, out-of-range number, unknown work type, or broken JSON logs **one clear warning line** under `companions/server-settings`, falls back to the default for that setting, and never stops the server.
- Other valid settings in the same file still apply.
