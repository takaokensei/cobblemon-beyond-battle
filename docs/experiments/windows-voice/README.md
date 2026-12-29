# Windows voice launcher verification

> Archived. The launcher and its Python bridge were replaced by [voice inside the mod](../../voice.md).

| Check | Before (8ea8f6d) | With launcher |
|---|---|---|
| Getting started | Running the bridge alone exited with `Provide --vosk-model <dir> for offline STT or --mock-transcript <text> for testing.` | The extracted kit's Python entry point installed its own packages, verified the official archive and reached `Ready` without a model argument. |
| Running offline | The player supplied a local model path. | The second launch reached `Ready` with the pip and download calls replaced by functions that fail if called. |
| Missing key release | The buffer stopped growing at eight seconds but the device stayed open. | The timeout test closed the substitute input, discarded the recording and accepted the next press. |

## Reproduction

Run `python -m unittest discover -v -s tools/voice`. Six tests passed on Linux with Python 3.12, including an equal-length corrupt download rejected before startup. The original four protocol tests also passed on the base.

For the integration check, I extracted the ZIP from `profiles.voice_kit()` into a temporary game folder with spaces and an accent. I ran `start_voice.launch` with a new cache and the real pip, HTTPS download, Vosk recognizer and loopback server. A substitute sounddevice input supplied synthetic Brazilian Portuguese speech (eSpeak NG, 135 words/min, resampled to mono PCM16 at 16 kHz). I sent authenticated start and stop requests, interrupted the bridge, then repeated using the cache.

| Attempt | Start / stop HTTP | Confidence | Console | Discovery after Ctrl+C |
|---|---|---|---|---|
| First | 200 / 200 | 0.412 | Low confidence | Removed |
| Cached | 200 / 200 | 0.387 | Low confidence | Removed |

Both attempts misrecognized the synthetic Flamethrower order. Short synthetic partner orders also produced partial or empty results. This verifies setup and transport only. No successful in-game voice order, Windows batch execution, physical microphone or human listening was verified.

## Package and game checks

The first CI build produced `Companions-Voice-0.2.0-m2-Windows.zip` with SHA-256 `a7409020a88141f0a82234e082509805ad24c9654565898b38d9077f6c60a3de`, identical to the ZIP used above. To compare a new build, run `Get-FileHash -Algorithm SHA256 .\Companions-Voice-0.2.0-m2-Windows.zip` against its own `SHA256SUMS`.

The original client run missed the mouth alignment threshold, as did its base. After #24 changed the turn timing, main passed alignment but did not complete both casts. Check the latest PR run for both casts, cancellation, fetch and presence. The game probe does not exercise the microphone.

## Windows check still needed

Import a disposable profile, run the launcher and wait for `Ready`. Hold **V** for a short order, release and check the in-game response. Close with Ctrl+C. Start again offline. Repeat with the game closed during capture and verify that the microphone indicator switches off within eight seconds.
