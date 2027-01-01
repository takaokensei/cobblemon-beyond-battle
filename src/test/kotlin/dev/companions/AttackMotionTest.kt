package dev.companions

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class AttackMotionTest {
    @Test fun preservesMoveAndPosePriorityWithoutEditingTheTemplate() {
        val names = linkedSetOf("watergun", "spray", "beam", "special")
        val result = AttackMotion.candidates(names, "squirtle", false).toList()
        assertEquals(listOf("watergun", "spray", "beam", "special"), result.take(4))
        assertEquals(4, names.size)
        assertTrue(result.indexOf("squirtle:animation.squirtle.special") in 4 until result.indexOf("cry"))
        assertTrue(result.indexOf("battle_cry") in result.indexOf("cry") until result.lastIndex)
    }

    @Test fun ourOwnClipComesFirstAndOnlyForItsMove() {
        for (species in listOf("pikachu", "zapdos")) {
            val names = AttackMotion.candidates(setOf("thunderbolt", "special"), species, false, "thunderbolt")
            assertEquals("companions_$species:animation.companions_$species.thunderbolt", names.first())
            // Thunder is the same strike, so it shares the clip. The weaker shock does not.
            assertEquals(names.first(), AttackMotion.candidates(setOf("special"), species, false, "thunder").first())
            assertEquals("special", AttackMotion.candidates(setOf("special"), species, false, "thundershock").first())
        }
        assertEquals("special", AttackMotion.candidates(setOf("special"), "dedenne", false, "thunderbolt").first())
    }

    @Test fun aSharedBiteFillsInOnlyWhereNobodyAnimatedIt() {
        val bite = "companions_bite:animation.companions_bite."
        val names = AttackMotion.candidates(setOf("crunch", "bite", "fang", "physical"), "mightyena", true, "crunch").toList()
        assertEquals(listOf("crunch", "bite", "fang", "physical"), names.take(4))
        assertEquals("mightyena:animation.mightyena.physical", names[4])
        assertEquals(bite + "mightyena", names[5])
        // Other moves and other species keep what they had, and a clip of our own still wins.
        assertTrue(AttackMotion.candidates(setOf("tackle", "physical"), "mightyena", true, "tackle").none { bite in it })
        assertTrue(AttackMotion.candidates(setOf("bite", "physical"), "chansey", true, "bite").none { bite in it })
        for (species in listOf("growlithe", "gyarados", "eevee", "snorlax")) {
            assertEquals(bite + species, AttackMotion.candidates(setOf("bite", "physical"), species, true, "bite").toList()[3])
        }
        assertEquals("companions_tyranitar:animation.companions_tyranitar.crunch",
            AttackMotion.candidates(setOf("crunch", "physical"), "tyranitar", true, "crunch").first())
    }

    @Test fun everyKindOfMovePlaysTheMotionOfTheBodyAtItsOwnTick() {
        fun names(move: String, species: String, contact: Boolean, vararg asked: String) =
            AttackMotion.candidates(linkedSetOf(*asked), species, contact, move).toList()
        // A clip of the species for the asked category comes first, then ours, and the cry after it.
        val powder = names("sleeppowder", "ivysaur", false, "sleeppowder", "powder", "status", "cry")
        val ours = "companions_fling:animation.companions_fling.ivysaur_at25"
        assertTrue(powder.indexOf("ivysaur:animation.ivysaur.status") in 0 until powder.indexOf(ours))
        assertTrue(powder.indexOf(ours) < powder.indexOf("cry"))
        val tackle = names("tackle", "rattata", true, "tackle", "physical")
        assertEquals("companions_ram:animation.companions_ram.rattata_at25",
            tackle[tackle.indexOf("rattata:animation.rattata.physical") + 1])
        // The clip without a suffix is the one that already hits at the tick of the move.
        assertTrue("companions_ram:animation.companions_ram.rattata" in names("frustration", "rattata", true, "physical"))
        assertEquals(SharedMotion(SharedKind.BREATH, Timing.EMIT, Timing.FIRE_TICKS), SharedMotion.of("flamethrower"))
        // Growl is the cry itself, and these three have a show of their own.
        for (move in listOf("growl", "surf", "waterfall", "withdraw")) assertEquals(null, SharedMotion.of(move))
    }

    @Test fun everySharedMotionNamesAMoveAndLeavesTheBodyTimeToMove() {
        val known = dev.companions.action.MoveCatalog.all().map { it.id }.toSet()
        for ((move, motion) in SharedMotion.all) {
            assertTrue(move in known, "$move is not a move of the mod")
            assertTrue(motion.tick in 6..36, "$move at ${motion.tick}")
        }
        // Amnesia has no body step in Cobblemon, and Cut mows the grass.
        assertEquals(setOf("growl", "surf", "waterfall", "withdraw", "amnesia", "cut"), known - SharedMotion.all.keys)
    }

    @Test fun sharedClipsStartAndEndAtRest() {
        for (kind in SharedKind.entries) {
            val path = "/assets/companions/bedrock/animations/${kind.group}.animation.json"
            val clips = checkNotNull(javaClass.getResourceAsStream(path)).reader().use {
                com.google.gson.JsonParser.parseReader(it).asJsonObject.getAsJsonObject("animations")
            }
            assertTrue(clips.size() > 200 && clips.size() == kind.species.size, "$kind has ${clips.size()}")
            for ((name, clip) in clips.entrySet()) for ((bone, tracks) in clip.asJsonObject.getAsJsonObject("bones").entrySet()) {
                for ((channel, track) in tracks.asJsonObject.entrySet()) {
                    val rest = if (channel == "scale") 1.0 else 0.0
                    val keys = track.asJsonObject.entrySet().sortedBy { it.key.toDouble() }
                    for (edge in listOf(keys.first(), keys.last())) {
                        assertTrue(edge.value.asJsonArray.all { kotlin.math.abs(it.asDouble - rest) < 0.02 }, "$name $bone $channel ${edge.key}")
                    }
                }
            }
        }
    }

    @Test fun sharedBitesCloseWithTheHitAndEndAtRest() {
        val path = "/assets/companions/bedrock/animations/companions_bite.animation.json"
        val clips = checkNotNull(javaClass.getResourceAsStream(path)).reader().use {
            com.google.gson.JsonParser.parseReader(it).asJsonObject.getAsJsonObject("animations")
        }
        var jaws = 0
        var mouths = 0
        for ((name, clip) in clips.entrySet()) {
            val bones = clip.asJsonObject.getAsJsonObject("bones")
            for ((bone, tracks) in bones.entrySet()) for ((_, track) in tracks.asJsonObject.entrySet()) {
                val keys = track.asJsonObject.entrySet().sortedBy { it.key.toDouble() }
                for (edge in listOf(keys.first(), keys.last())) {
                    assertTrue(edge.value.asJsonArray.all { kotlin.math.abs(it.asDouble) < 0.01 }, "$name $bone does not rest")
                }
            }
            val jaw = bones.entrySet().filter { "jaw" in it.key }.mapNotNull { it.value.asJsonObject.getAsJsonObject("rotation") }
            if (jaw.isNotEmpty()) {
                jaws++
                val gape = jaw.map { track -> track.entrySet().associate { it.key.toDouble() to kotlin.math.abs(it.value.asJsonArray[0].asDouble) } }
                assertTrue(gape.any { one -> one.filterKeys { it in 0.85..1.0 }.values.max() > 18 }, "$name never opens its jaws")
                assertTrue(gape.all { one -> one.minBy { kotlin.math.abs(it.key - 1.05) }.value < 5 }, "$name is still open on the hit")
            }
            // Models without a jaw show the open mouth that they already have, and hide it on the hit.
            for ((bone, tracks) in bones.entrySet()) if (bone.startsWith("mouth_")) {
                val shown = tracks.asJsonObject.getAsJsonObject("position") ?: continue
                mouths++
                assertTrue(shown.getAsJsonArray("0.825")[2].asDouble < 0, "$name keeps its mouth hidden")
                assertEquals(0.0, shown.getAsJsonArray("1.05")[2].asDouble, "$name is still open on the hit")
            }
        }
        assertTrue(clips.size() > 200 && jaws > 90 && mouths > 40, "${clips.size()} bites, $jaws jaws, $mouths mouths")
    }

    @Test fun eachBodyHasTwoShippedFallbacks() {
        val path = "/assets/companions/bedrock/animations/companions_body.animation.json"
        val clips = checkNotNull(javaClass.getResourceAsStream(path)).bufferedReader().use { it.readText() }
        val bodies = mapOf("scraggy" to "biped", "shinx" to "quadruped", "mothim" to "flying",
            "solosis" to "floating", "huntail" to "serpentine", "unknown" to "biped")
        for ((species, shape) in bodies) for (contact in listOf(false, true)) {
            val names = AttackMotion.candidates(emptySet(), species, contact)
            val style = if (contact) "contact" else "ranged"
            val key = "animation.companions_body.${shape}_$style"
            assertEquals("companions_body:$key", names.last())
            assertTrue("\"$key\"" in clips)
        }
    }
}
