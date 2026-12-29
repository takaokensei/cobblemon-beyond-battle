# Partner Memory (It remembers)

Feature from `docs/queue/features.md` (`ai/bond-memory`).

## What the player can do

- **Automatic memories:**
  - `FIRST_MET`: recorded the first time a party partner is sent out in the world.
  - `BIG_FIGHT`: recorded when a hostile `Monster` dies within 12 blocks of an active partner (keeps up to 4 spaced spots).
- **Commands:**
  - `/partnermemory spot`: save the current position as the active partner's favorite spot.
  - `/partnermemory list`: show the partner's saved memories.
  - `/partnermemory forget`: clear the partner's saved memories.
- **Return reactions:** When a calm/idle partner returns within 10 blocks of a remembered spot after having moved at least 20 blocks away (2-minute cooldown), it looks toward the spot, emits hearts/enchant particles (plus a soft chime/cry for first meeting or favorite spot), and sends a subtle localized action-bar message.

## Safety & Persistence

- Stored in world `SavedData` (`companions_partner_memories`) on the overworld so memories survive restarts.
- Bounded to at most `6` memories per partner (`FIRST_MET` and `FAVORITE_SPOT` are never evicted by new fights).
- Never changes blocks, never grants combat buffs, never interrupts orders, naps, battles, or field work.

## Checks run

- `PartnerMemoryTest` (domain policy tests)
- `MemoryChecks`: `partnerRemembersFirstMeeting`, `partnerRemembersSpotAndClears`
- `prepare`, `./gradlew build`, Python unittest (11/11), `A`, `client`
