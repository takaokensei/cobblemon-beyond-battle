package dev.companions

import kotlin.test.Test
import kotlin.test.assertEquals

class FullMoonGesturesTest {
    @Test fun fullMoonChoosesSpeciesGestureAndOnlyEligiblePartnersReact() {
        assertEquals(FullMoonReaction.HOWL, FullMoonGestures.action("growlithe", false, true))
        assertEquals(FullMoonReaction.SPIN, FullMoonGestures.action("clefairy", true, true))
        assertEquals(FullMoonReaction.NONE, FullMoonGestures.action("pikachu", false, true))
        assertEquals(FullMoonReaction.NONE, FullMoonGestures.action("growlithe", false, false))
    }
}
