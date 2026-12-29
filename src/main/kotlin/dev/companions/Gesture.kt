package dev.companions

/**
 * Gestures that any species can do. They move `body`, `head` and `tail`, and nearly every Cobblemon model has a `body`.
 *
 * Cobblemon has clips called `happy`, but no poser names one, and they only swap the eyes. Never ask for Gesture.HAPPY:
 * nothing plays, or only the cry behind it.
 */
internal object Gesture {
    const val HAPPY = "companions_joy:animation.companions_joy.happy"
    const val CURIOUS = "companions_joy:animation.companions_joy.curious"
    const val SHAKE = "companions_joy:animation.companions_joy.shake"
    const val WAKE = "companions_wake:animation.companions_wake.shake"
    const val DANCE = "companions_joy:animation.companions_joy.dance"

    fun habit(species: String) = "companions_habit_$species:animation.companions_habit_$species.habit"
    const val EDGE_WINGS = "companions_edge:animation.companions_edge.wings"
}
