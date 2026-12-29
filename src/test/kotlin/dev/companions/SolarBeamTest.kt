package dev.companions

import com.google.gson.JsonParser
import dev.companions.action.MoveCatalog
import kotlin.test.*

class SolarBeamTest {
    @Test fun solarOrderIsExplicitAndCancelable() {
        val spec = MoveCatalog.SOLAR_BEAM
        assertSame(spec, MoveCatalog.get("solarbeam"))
        assertEquals(spec, MoveCatalog.loadResourceOrDefault(spec.id))
        assertFalse(spec.causesFireWhenEnabled || spec.breaksBlocksWhenEnabled || spec.officialEffect)
        for (phrase in listOf("usa raio solar", "usa solarbeam", "solar beam")) {
            val order = Orders.parseOrder(phrase)
            assertEquals(Intent.EXECUTE, order.intent, phrase)
            assertEquals(spec.id, order.moveId, phrase)
        }
        assertNotEquals(Intent.EXECUTE, Orders.parseOrder("não usa raio solar").intent)
    }

    @Test fun motionEndsAtRestAndRecoilFollowsContact() {
        val spec = MoveCatalog.SOLAR_BEAM
        val path = "/assets/companions/bedrock/animations/companions_solar.animation.json"
        val data = JsonParser.parseString(requireNotNull(javaClass.getResource(path)).readText()).asJsonObject
        val motion = data.getAsJsonObject("animations").getAsJsonObject("animation.companions_solar.solarbeam")
        assertEquals(spec.castDurationTicks, (motion["animation_length"].asDouble * 20).toInt())
        val travel = motion.getAsJsonObject("bones").getAsJsonObject("root_part").getAsJsonObject("position")
        fun z(tick: Int) = travel.getAsJsonArray((tick / 20.0).toString())[2].asDouble
        assertTrue(z(spec.chargeTicks) < 0)
        assertTrue(z(spec.contactOffsetFromCharge + 1) > 0)
        assertEquals(0.0, z(spec.castDurationTicks))
    }
}
