package dev.companions

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import kotlin.math.abs

class FamilyPhotoTest {
    @Test
    fun formationSpreadsPartnersSymmetricallyInFrontOfCamera() {
        val one = FamilyPhotoPolicy.formationOffsets(1, 0f)
        assertEquals(1, one.size)
        assertEquals(0.0, one[0].x, 1e-6)
        assertEquals(FamilyPhotoPolicy.BASE_DISTANCE, one[0].z, 1e-6)

        val three = FamilyPhotoPolicy.formationOffsets(3, 0f)
        assertEquals(3, three.size)
        // Outer partners are symmetric on X and slightly closer than center (gentle arc).
        assertEquals(-three[0].x, three[2].x, 1e-6)
        assertTrue(abs(three[0].x) > 1.0)
        assertTrue(three[1].z > three[0].z)
        assertEquals(three[0].z, three[2].z, 1e-6)
    }

    @Test
    fun poseClipsAlwaysUseUniversalGestureConstants() {
        val allowed = setOf(Gesture.HAPPY, Gesture.CURIOUS, Gesture.DANCE)
        for (i in 0..5) {
            for (nature in listOf("hardy", "jolly", "timid", "adamant", "modest")) {
                assertTrue(FamilyPhotoPolicy.poseClip(i, nature) in allowed, "index=$i nature=$nature")
            }
        }
        assertEquals(Gesture.DANCE, FamilyPhotoPolicy.poseClip(0, "jolly"))
        assertEquals(Gesture.CURIOUS, FamilyPhotoPolicy.poseClip(0, "timid"))
    }

    @Test
    fun lookYawFacesCameraDirection() {
        // Partner at (0, 3) looking back at trainer at (0, 0) faces -Z -> yaw +/-180.
        val yaw = FamilyPhotoPolicy.lookYawDegrees(0.0, 3.0, 0.0, 0.0)
        assertEquals(180f, abs(yaw), 0.1f)
    }

    @Test
    fun parsesEnglishAndPortuguesePhotoOrders() {
        for (phrase in listOf("Smile!", "smile", "say cheese", "family photo", "group photo", "sorria", "sorriam", "xis", "foto em familia")) {
            val parsed = Orders.parseOrder(phrase)
            assertEquals(Intent.EXECUTE, parsed.intent, phrase)
            assertEquals(FieldCommand.PHOTO, parsed.fieldCommand, phrase)
        }
        assertEquals(Orders.HARMLESS_CONFIDENCE_THRESHOLD, Orders.voiceThreshold("smile"))
        assertEquals(Orders.HARMLESS_CONFIDENCE_THRESHOLD, Orders.voiceThreshold("sorria"))
    }

    @Test
    fun negatedOrUnrelatedSentencesDoNotTriggerPhoto() {
        assertEquals(Intent.STOP, Orders.parseOrder("don't smile").intent)
        assertEquals(Intent.IGNORE, Orders.parseOrder("I took a nice picture yesterday").intent)
    }
}
