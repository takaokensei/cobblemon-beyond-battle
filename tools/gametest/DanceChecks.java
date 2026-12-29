package dev.companions.check;

import java.util.List;
import com.cobblemon.mod.common.Cobblemon;
import com.cobblemon.mod.common.api.pokemon.PokemonProperties;
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity;
import dev.companions.DanceToMusic;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.*;

public class DanceChecks {
    private static PokemonEntity summon(class_4516 h, class_3222 trainer, int slot, String species, double dx, double dz) {
        var mon = PokemonProperties.Companion.parse(species + " level=30").create();
        mon.setFriendship(80, false);
        Cobblemon.INSTANCE.getStorage().getParty(trainer).set(slot, mon);
        return mon.sendOut(h.method_35943(), trainer.method_19538().method_1031(dx, 0.0, dz), null, e -> kotlin.Unit.INSTANCE);
    }

    @class_6302(method_35933 = "dance_batch", method_35936 = FabricGameTest.EMPTY_STRUCTURE, method_35932 = 170)
    public void partnersDanceOnBeatWhileJukeboxPlaysAndStopWhenSilent(class_4516 h) {
        FieldChecks.floor(h, 12, 12);
        var trainer = h.method_51891();
        trainer.method_7336(class_1934.field_9215);
        var origin = h.method_36052(new class_2338(2, 2, 2));
        trainer.method_5808(origin.method_10263() + 0.5, origin.method_10264(), origin.method_10260() + 0.5, 0f, 0f);

        // Place a playing jukebox within 12-block range and summon three distinct body shapes.
        h.method_35946(6, 2, 6, class_2246.field_10223);
        var boxPos = h.method_36052(new class_2338(6, 2, 6));
        var box = (class_2619) h.method_35943().method_8321(boxPos);
        box.method_54077(new class_1799(class_1802.field_8075));

        var pikachu = summon(h, trainer, 0, "pikachu", 3.0, 4.0);
        var eevee = summon(h, trainer, 1, "eevee", 5.0, 4.0);
        var dragonair = summon(h, trainer, 2, "dragonair", 1.0, 4.0);

        // A gesture that is already playing may finish first in the game. It is not the point here.
        for (int tick = 1; tick < 70; tick++) h.method_35951(tick, () -> {
            for (var actor : List.of(pikachu, eevee, dragonair)) if (!DanceToMusic.isDancing(actor)) FieldChecks.settle(actor);
        });

        // A partner is busy for up to 60 ticks after it leaves its ball.
        h.method_35951(70, () -> {
            h.method_46226(DanceToMusic.isDancing(pikachu), "Pikachu did not start dancing" + FieldChecks.why(trainer, pikachu));
            h.method_46226(DanceToMusic.isDancing(eevee), "Eevee did not start dancing" + FieldChecks.why(trainer, eevee));
            h.method_46226(DanceToMusic.isDancing(dragonair), "Dragonair did not start dancing" + FieldChecks.why(trainer, dragonair));
            h.method_46226("biped".equals(DanceToMusic.styleOf(pikachu)), "Expected biped, got " + DanceToMusic.styleOf(pikachu));
            h.method_46226("quadruped".equals(DanceToMusic.styleOf(eevee)), "Expected quadruped, got " + DanceToMusic.styleOf(eevee));
            h.method_46226("serpentine".equals(DanceToMusic.styleOf(dragonair)), "Expected serpentine, got " + DanceToMusic.styleOf(dragonair));
        });

        // Past the old 40-tick one-shot cooldown, all three must still be dancing while the disc plays.
        h.method_35951(125, () -> {
            h.method_46226(DanceToMusic.isDancing(pikachu), "Pikachu stopped dancing while disc still playing");
            h.method_46226(DanceToMusic.isDancing(eevee), "Eevee stopped dancing while disc still playing");
            h.method_46226(DanceToMusic.isDancing(dragonair), "Dragonair stopped dancing while disc still playing");
            // Eject / stop the jukebox.
            box.method_49213();
        });

        h.method_35951(140, () -> {
            h.method_46226(!DanceToMusic.isDancing(pikachu), "Pikachu kept dancing after jukebox stopped");
            h.method_46226(!DanceToMusic.isDancing(eevee), "Eevee kept dancing after jukebox stopped");
            h.method_46226(!DanceToMusic.isDancing(dragonair), "Dragonair kept dancing after jukebox stopped");
            pikachu.getPokemon().recall();
            eevee.getPokemon().recall();
            dragonair.getPokemon().recall();
            h.method_36036();
        });
    }
}
