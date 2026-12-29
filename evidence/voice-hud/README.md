# Push-to-talk feedback

> Archived. This describes the caption when it still used a Python bridge. See [voice](../../docs/voice.md).

Hold the voice key (default **V**) with the local voice bridge running. Wait for the microphone and countdown, speak, then release the key. The bar turns amber for the last two seconds. Release before eight seconds or the client discards the recording. The caption shows what the bridge heard for three seconds. An amber question mark indicates confidence below the parser's 0.72 threshold. Watch the game's existing order prompt for the action taken.

The caption is local. The normal voice order still sends the transcript and confidence to the game server. The HUD does not keep a history. The cancel key (default **Backspace**), opening a menu or disconnecting discards an unfinished utterance.

## Disposable client preview

| Before pressing V | Listening | After release |
|---|---|---|
| ![Idle view](before.png) | ![Timer with 6.2 seconds left](listening.png) | ![Test transcript with 91 percent confidence](caption.png) |

On the original client a successful press had no on-screen microphone, timer or transcript. The left image is the idle view in the same preview run. CI preview used the real game, the real client bridge and a loopback fixture with a fixed reply. The log reported `VOICE_RESULT matched=true`. All 14 regular game checks passed.

A notification touched the top of the timer. The final HUD sits 12 GUI units lower, uses localized labels and adds a question mark for uncertain speech. These pictures predate that adjustment. The preview hook is absent from the final mod.

## Checks and limits

- **Domain** — `VoiceFeedbackTest` covers the timer, confidence boundary, a blank result and late replies after cancellation or replacement. An isolated JVM check with substitute game callbacks and an HTTP stub also exercised quick release, cancel, menu, disconnect and a rejected start.
- **Server** — No packet, parser, ownership or world rule changes. The existing GameTests check the ordinary partner actions separately.
- **Automated client** — The preview intercepts the local result before gameplay dispatch. The standard client run exercises casting, cancellation, retrieval and presence, without speech.
- **Manual** — No live microphone, human listening, Windows or two-player session. Test with two trainers and check that only the speaker sees the caption. Repeat with a menu open and after disconnecting during recognition.
