---
title: Data packs
description: Change or turn off any field work recipe.
---

Each type of field work is one file:

```
data/companions/companions/field_work/<type>.json
```

Put a file with the same path in your data pack to replace it. Steps are tried in order, so leave one out to turn it off. A wrong block, item, particle or sound name is reported in the log.

For example, this makes Bug types only spin cobwebs:

```json
{
  "move": "stringshot",
  "boosts": ["cobblemon:silver_powder"],
  "particle": "minecraft:happy_villager",
  "sound": "minecraft:block.cobweb.place",
  "steps": [
    { "do": "convert", "says": "web", "from": "minecraft:string", "to": "minecraft:cobweb", "per": 4, "cooldown": 100 }
  ]
}
```

## Common steps

| Step | What it does | Settings |
|---|---|---|
| `replace` | Turns blocks into others | `blocks`, `open_above` |
| `convert` | Turns dropped items into others | `from`, `to`, `per`, `limit` |
| `smelt` | Uses the furnace recipes, from any mod | |
| `grow` | Works like bone meal | `blocks`, `times` |
| `pick` | Harvests fruit and keeps the plant | `blocks` |
| `shake` | Shakes leaves for drops | `blocks` |
| `sweep` | Clears plants and gathers the drops | `blocks` |
| `fell` | Cuts one tree | `blocks`, `leaves` |

Every step also takes `spread` (reaches connected blocks), `reach` (how much farther), `cooldown` in ticks and `says` (the message key).

The files of the mod are a good start: [see them on GitHub](https://github.com/takaokensei/cobblemon-beyond-battle/tree/main/src/main/resources/data/companions/companions/field_work).
