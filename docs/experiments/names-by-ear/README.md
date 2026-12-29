# Names by ear

Offline speech recognition uses `vosk-model-small-pt-0.3`, which does not contain Pokémon names. Previously, calling `"Charizard, usa lança chamas"` or `"Squirtle, busca os itens"` dropped the partner name (`0/42` named orders).

## How it works

1. **Verified sound-alike table** (`VoicePhrases.soundAlikes`): maps 36 popular species to short Portuguese word sequences that the pinned Vosk model actually knows (checked with `vosk_set_log_level(0)` — 127/127 unique words present, 0 ignored).
2. **Active partners only** (`VoicePhrases.forPartners` / `VoicePhrases.shortForPartners`): `VoiceInput` snapshots only sent-out, non-fainted partners on press-to-talk from `CobblemonClient.storage.party` and passes their phrases to `SpeechRecognizer.recognize(audio, extra, extraRetry)` without reloading the 56 MB model.
3. **Canonical rewrite & safety** (`VoicePhrases.resolveHeard` + `Orders.parseOrder`): rewrites a leading sound-alike back to the active species name only when followed by a command word (accent-insensitive, longest prefix first). `Orders.parseOrder` also forwards `name` on Flamethrower and official moves.
4. **Offline only:** audio never leaves the player's computer.

Note: `"minera"` and `"minere"` are missing from `vosk-model-small-pt-0.3`, so the grammar uses its known forms (`"minério pedra"`, `"mineira pedra"`, `"quebra pedra"`).

## Before / after benchmark

Measured with `tools/voice/NamesByEarBench.java` using the real `SpeechRecognizer`, `VoicePhrases.all`, and `Orders.parseOrder` on synthetic Brazilian Portuguese audio from two CC0 Piper voices (`pt_BR-faber-medium` and `pt_BR-cadu-medium`), with **3 partners out at once**:

| Metric | Before (`VoicePhrases.all` only) | After (active partner sound-alikes) |
| --- | --- | --- |
| Positive orders capturing **exact partner + action** (`42` samples, 21 orders × 2 voices) | `0 / 42` (`0.0%`) | **`33 / 42` (`78.6%`)** |
| Average decode latency (3 active partners) | — | **`85 ms`** |
| False orders on conversation + sound-alike traps (`40` samples, 20 sentences × 2 voices) | `6 / 40` | **`6 / 40`** (no net increase) |

### 2/2 across both voices
`Charizard` (`usa lança chamas`, `para`), `Bulbasaur`, `Venusaur`, `Machamp`, `Lucario`, `Eevee`, `Umbreon`, `Charmeleon`, `Charmander`, `Mewtwo`, `Dragonite`, `Lapras`, `Snorlax`.

### Remaining misses (honest limits)
- **`Squirtle, minere pedra`** (0/2): English-text Piper pronunciation drops the name and returns `"minério pedra"`; Brazilian `"Esquírtou"` was heard as `"escrito"` in open-vocab discovery, and `"Squirtle, busca os itens"` matched Faber via `"esquilo"`.
- **`Pikachu`** (1/2): Cadu matched `"pique show"`; Faber dropped the first syllable to `"show"`.
- **`Blastoise`** (0/2), **`Gengar`** (1/2), **`Glaceon`** (1/2): still miss in one or both voices under the full grammar.
- **Pre-existing conversation false positives (`6/40`):** phrases such as `"a carne está pronta na mesa"` and `"olha aquela árvore lá atrás"` already matched `VoicePhrases.all`'s `everyday` grammar before this change. One new case (`"o charizard é muito forte mesmo"` on Cadu) matched `"charles arte manda refletir"` while Faber improved from `EXECUTE` to `IGNORE`.
- **Not tested:** real human voices, physical microphones or background noise.
