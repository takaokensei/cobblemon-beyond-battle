package dev.companions.check;

import com.cobblemon.mod.common.Cobblemon;
import com.cobblemon.mod.common.api.pokemon.PokemonProperties;
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity;
import dev.companions.FamilyPhoto;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.*;

public class FamilyPhotoChecks {
    @class_6302(method_35936 = FabricGameTest.EMPTY_STRUCTURE, method_35932 = 160)
    public void partnersGatherPoseAndFinishCleanly(class_4516 h) {
        FieldChecks.floor(h, 14, 14);
        var owner = h.method_51891();
        owner.method_7336(class_1934.field_9215);
        var spot = h.method_36052(new class_2338(6, 2, 4));
        owner.method_5808(spot.method_10263() + 0.5, spot.method_10264(), spot.method_10260() + 0.5, 0f, 0f);
        var mon1 = PokemonProperties.Companion.parse("pikachu level=25 nature=jolly").create();
        var mon2 = PokemonProperties.Companion.parse("eevee level=25 nature=timid").create();
        Cobblemon.INSTANCE.getStorage().getParty(owner).set(0, mon1);
        Cobblemon.INSTANCE.getStorage().getParty(owner).set(1, mon2);
        PokemonEntity p1 = mon1.sendOut(h.method_35943(), owner.method_19538().method_1031(-1.0, 0, 3.0), null, e -> kotlin.Unit.INSTANCE);
        PokemonEntity p2 = mon2.sendOut(h.method_35943(), owner.method_19538().method_1031(1.0, 0, 3.0), null, e -> kotlin.Unit.INSTANCE);

        h.method_35951(25, () -> {
            h.method_46226(FamilyPhoto.INSTANCE.start(owner) == 1, "family photo did not start");
            h.method_46226(FamilyPhoto.INSTANCE.isActive(p1) && FamilyPhoto.INSTANCE.isActive(p2), "both partners must join photo");
        });
        h.method_35951(40, () -> {
            h.method_46226(FamilyPhoto.INSTANCE.isPosing(owner), "partners did not enter posing phase");
        });
        h.method_35951(110, () -> {
            h.method_46226(!FamilyPhoto.INSTANCE.hasSession(owner), "photo did not finish after three-second pose");
            h.method_46226(!FamilyPhoto.INSTANCE.isActive(p1) && !FamilyPhoto.INSTANCE.isActive(p2), "partners still locked after photo");
            h.method_36036();
        });
    }

    @class_6302(method_35936 = FabricGameTest.EMPTY_STRUCTURE, method_35932 = 90)
    public void cancelEndsFamilyPhotoImmediately(class_4516 h) {
        FieldChecks.floor(h, 12, 12);
        var owner = h.method_51891();
        owner.method_7336(class_1934.field_9215);
        var spot = h.method_36052(new class_2338(5, 2, 4));
        owner.method_5808(spot.method_10263() + 0.5, spot.method_10264(), spot.method_10260() + 0.5, 0f, 0f);
        var mon = PokemonProperties.Companion.parse("bulbasaur level=20").create();
        Cobblemon.INSTANCE.getStorage().getParty(owner).set(0, mon);
        PokemonEntity p = mon.sendOut(h.method_35943(), owner.method_19538().method_1031(0.0, 0, 3.0), null, e -> kotlin.Unit.INSTANCE);

        h.method_35951(25, () -> {
            h.method_46226(FamilyPhoto.INSTANCE.start(owner) == 1, "family photo did not start");
            FamilyPhoto.INSTANCE.stop(owner);
            h.method_46226(!FamilyPhoto.INSTANCE.hasSession(owner), "cancel did not clear photo session");
            h.method_46226(!FamilyPhoto.INSTANCE.isActive(p), "cancel did not release partner");
            h.method_36036();
        });
    }
}
