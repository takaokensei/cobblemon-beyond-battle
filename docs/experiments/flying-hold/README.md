# Flying Hold — Keeping Airborne Partners in the Air

## Context
Merged PR #276 added the airborne `hold_flying` / `release_flying` animation clips for Articuno, Zapdos, and Moltres and switched to them in `ChargeUp.kt` when the entity is in `PoseType.FLY` or `PoseType.HOVER`.

However, on the server side (`Session.kt`), entering `AIM`/`CHARGE`/`FIRE`/`REST` stopped navigation and zeroed movement speed without holding gravity or vertical velocity, so airborne flyers dropped and landed before charging when holding `G`.

## Fix
- **`Session.shouldHoldAirborne(...)`** (`src/main/kotlin/dev/companions/Session.kt`): pure helper returning `true` when `holding` or in `AIM`/`CHARGE`/`FIRE`/`REST` and the partner is in a flying/hover pose or airborne with `canFly()`. Grounded partners stay grounded.
- **`updateAirborneHold(actor)`** (called on `hold()` and in `beforeEntityTick()`): saves the partner's original `isNoGravity`, enables `isNoGravity = true`, resets `fallDistance`, and gently damps vertical motion toward the hover height `hoverY`.
- **`releaseAirborneHold(partner)`** (called on `Phase.RETURN`, `Phase.DONE`, and `stop()`): always restores the original `isNoGravity` state so a flyer is never left stuck hovering after a cast or cancel.

## Tests
- Unit: `src/test/kotlin/dev/companions/SessionHoldFlightTest.kt`
- GameTest: `FieldChecks.airborneFlyerStaysUpWhileHoldingAndRestoresGravity` (batch `hold_flying_1`)
