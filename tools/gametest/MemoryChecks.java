package dev.companions.check;

import com.cobblemon.mod.common.Cobblemon;
import com.cobblemon.mod.common.api.pokemon.PokemonProperties;
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity;
import dev.companions.MemoryKind;
import dev.companions.PartnerMemory;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.*;

public class MemoryChecks {

    private static class_3222 trainer(class_4516 h) {
        FieldChecks.floor(h, 9, 10);
        var p = h.method_51891();
        p.method_7336(class_1934.field_9215);
        var o = h.method_36052(new class_2338(4, 2, 1));
        p.method_5808(o.method_10263() + 0.5, o.method_10264(), o.method_10260() + 0.5, 0f, 0f);
        return p;
    }

    private static PokemonEntity spawn(class_4516 h, class_3222 p, String species) {
        var mon = PokemonProperties.Companion.parse(species + " level=35").create();
        Cobblemon.INSTANCE.getStorage().getParty(p).set(0, mon);
        return mon.sendOut(h.method_35943(), p.method_19538().method_1031(1.5, 0, 1.0), null, e -> kotlin.Unit.INSTANCE);
    }

    @class_6302(method_35936 = FabricGameTest.EMPTY_STRUCTURE, method_35932 = 80)
    public void partnerRemembersSpotAndClears(class_4516 h) {
        var p = trainer(h);
        var actor = spawn(h, p, "eevee");
        h.method_35951(15, () -> {
            h.method_46226(PartnerMemory.Companion.saveSpot(p) == 1, "saveSpot failed");
            var entries = PartnerMemory.Companion.entriesFor(h.method_35943(), actor.getPokemon().getUuid());
            h.method_46226(entries.stream().anyMatch(e -> e.getKind() == MemoryKind.FAVORITE_SPOT), "favorite spot not saved");
            h.method_46226(PartnerMemory.Companion.listMemories(p) == 1, "listMemories failed");
            h.method_46226(PartnerMemory.Companion.forgetMemories(p) == 1, "forgetMemories failed");
            var after = PartnerMemory.Companion.entriesFor(h.method_35943(), actor.getPokemon().getUuid());
            h.method_46226(after.isEmpty(), "memories were not cleared");
            h.method_36036();
        });
    }

    @class_6302(method_35936 = FabricGameTest.EMPTY_STRUCTURE, method_35932 = 80)
    public void partnerRemembersFirstMeeting(class_4516 h) {
        var p = trainer(h);
        var actor = spawn(h, p, "pikachu");
        h.method_35951(15, () -> {
            var entries = PartnerMemory.Companion.entriesFor(h.method_35943(), actor.getPokemon().getUuid());
            h.method_46226(entries.stream().anyMatch(e -> e.getKind() == MemoryKind.FIRST_MET), "first meeting not recorded");
            h.method_36036();
        });
    }
}
