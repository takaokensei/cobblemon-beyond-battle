# Talking to your partner

Hold **V**, say a short order such as “come here” or “use flamethrower” (or “vem aqui” / “usa lança-chamas” in Portuguese), and let go. There is nothing to install.

The first press downloads the recognizer and **only** the model for your language once (about 58 MB for Portuguese or 67 MB for English). After that voice works offline. It listens in Portuguese when the game or the computer is in Portuguese, or when only the Portuguese voice is installed, and in English otherwise. To choose, open the settings from the order wheel. Hold **V** and watch for a small microphone over your partner. Its bars follow the input volume. If the partner is out of view, look above the hotbar for the microphone and name.

A question bubble means your partner needs another try. If a confirmation appears, answer “yes” / “no” (or “sim” / “não”). A full inventory leaves a short warning so you can find the item.

To see the complete recognized phrase locally for debugging, add `-Dcompanions.debugVoice=true` to the instance's Java arguments and restart. Remove it to hide the transcript again. The phrase may be visible in screenshots while debugging.

| Say (English) | Say (Portuguese) | What happens |
|---|---|---|
| “come here”, “stay”, “follow me”, “fetch the items” | “vem”, “fica”, “segue”, “busca os itens” | [Partner orders](Windows.md#partner-orders) |
| “use”, “cast”, “launch” or “fire” and the move name | “usa”, “solta” or “manda” and the Portuguese name | The partner performs it where you aim |
| “chop that tree”, “get wood”, “mine stone” | “corta essa árvore”, “pega madeira pra mim” | Cuts wood or mines marked ore, when [field work](field-utilities.md#using-it) is on |
| “cook the meat”, “light the campfire”, “harvest the wheat” | “assa essa carne”, “acende a fogueira”, “colhe o trigo” | [Field work](field-utilities.md#using-it), when it is on |
| “stop”, “cancel”, “don't use …” | “para”, “cancela”, “não usa …” | Stops the current order |
| “yes”, “no” | “sim”, “não” | Answers a pending question |

Everyday variations work too (“pick up those items”, “mine some iron”, “pega esses itens pra mim”, “vem cá”, “me acompanha”). Spoken English orders reuse the same `Orders.english()` parser as typed English orders. You can also start with the name of a partner that is currently out — see [Names by ear](experiments/names-by-ear/README.md) for the 36 supported Portuguese species; in English, `pikachu` and `golem` exist directly in the small model vocabulary.

Only known words are recognized. The full closed lists are in [VoicePhrases.kt](../src/main/kotlin/dev/companions/VoicePhrases.kt).

- **English (`vosk-model-small-en-us-0.15`):** Three moves contain words absent from the model and need text or the wheel: *Kinesis*, *Leafage*, and *Water Shuriken*. *Psybeam* is recognized as “psy beam”.
- **Portuguese (`vosk-model-small-pt-0.3`):** Two moves use words that the model does not know, so they need text or the wheel: Water Shuriken (*Shuriken de Água*) and String Shot (*Estilingada*).

## If it does not work

| Message | What to do |
|---|---|
| *Your microphone is silent* / *Seu microfone está mudo* | Check that the right microphone is the system default and that desktop apps may use it |
| *Voice failed. Check your microphone* / *A voz falhou. Confira o microfone* | Connect a microphone, then press **V** again. The log has the reason |
| *Download failed. Press again* / *Não baixou. Aperte de novo* | The download failed or was altered. The next press starts it again |
| *Voice is not supported on this system* / *A voz não roda neste sistema* | The recognizer exists for Windows x64, Linux x64 and macOS |

To remove it, delete `companions-voice` in the game folder.

## Privacy and safety

- The microphone is open only while **V** is held, with no menu open, and for eight seconds at most. 200 ms are added after release, so the last syllable is not cut. While you are in a world the microphone is kept ready but stopped, because opening it takes longer than a syllable.
- The sound is recognized on the player's computer. It is never saved or sent. Only the recognized text and its confidence go to the game server.
- The server treats the text like a typed order: same parser, permissions and [safety policy](../src/main/kotlin/dev/companions/action/SafetyPolicy.kt). Below 0.5 confidence a move asks for confirmation. Orders to follow, come, stay and fetch need 0.35. Stops, “no”, and “não” always count.

## How it works

[VoiceInput.kt](../src/client/kotlin/dev/companions/VoiceInput.kt) records through the OpenAL library that Minecraft already uses and uses the language of the settings, where automatic follows the rules above. [SpeechRecognizer.kt](../src/client/kotlin/dev/companions/speech/SpeechRecognizer.kt) calls [Vosk](https://alphacephei.com/vosk/) through JNA, also part of Minecraft, and releases the previous model via `vosk_model_free` when switching languages. [SpeechFiles.kt](../src/client/kotlin/dev/companions/speech/SpeechFiles.kt) downloads Vosk 0.3.45 from Maven Central (reusing already-installed native files across languages) and either `vosk-model-small-en-us-0.15` (41 MB) or `vosk-model-small-pt-0.3` (32 MB) from Hugging Face mirrors, falling back to `alphacephei.com`. Every download is refused if its size or SHA-256 differs from the pinned value. All packages are Apache-2.0 and are never bundled into the mod JAR.

A closed phrase list is what makes the small model good enough. With 28 Portuguese orders in two synthetic Brazilian voices at two speeds:

| | Right words | Average time |
|---|---|---|
| Any speech | 31 of 112 | 580 ms |
| Phrase list | 104 of 112 | 42 ms |

Four misses are “pega isso”, which is left out on purpose: it is often heard as “isso”, and that would confirm a pending order. The other four are “fica” and “para” in one of the voices. Every miss came back as nothing, never as another order, and none of the 24 samples of ordinary conversation became one.

## Checks

- `python3 tools/lab.py voice` downloads the real files and recognizes ten [Portuguese samples](../tools/voice/samples) and fourteen [English samples](../tools/voice/samples/en) (including three ordinary sentences that must be ignored).
- `python3 tools/lab.py client` opens the real game with a virtual microphone, holds **V** while a sample plays, and expects the partner to perform the move.
- Portuguese samples were made with [Piper](https://github.com/rhasspy/piper) and its `faber` voice (CC0). English samples were made with Piper and `en_US-ljspeech-medium` (LJ Speech dataset, public domain). **Nobody has tested a real voice, a physical microphone or background noise yet.**

The earlier version needed Python and a separate window. Its results are in [the archive](experiments/windows-voice/README.md).
