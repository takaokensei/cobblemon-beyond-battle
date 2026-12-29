package dev.companions.glow;

import com.cobblemon.mod.common.entity.pokemon.PokemonEntity;
import dev.companions.spectacle.Stage;
import dev.companions.settings.Settings;
import dev.companions.spectacle.SolarBeam;
import java.util.function.ObjIntConsumer;
import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.LightLayer;

public final class PartnerGlow implements ClientModInitializer {
    // Each light engine owns its emitters. The integrated server never receives a map.
    public interface Emitters {
        void companions$updateLights(Long2IntOpenHashMap lights);
    }

    @Override public void onInitializeClient() {
        // Cobblemon already supplies a Pokémon luminance provider to this mod.
        if (FabricLoader.getInstance().isModLoaded("lambdynlights")) return;
        ClientTickEvents.END_WORLD_TICK.register(this::update);
    }

    private void update(ClientLevel level) {
        if ((level.getGameTime() & 1) != 0) return;
        var layer = level.getLightEngine().getLayerListener(LightLayer.BLOCK);
        if (!(layer instanceof Emitters emitters)) return;
        var player = Minecraft.getInstance().player;
        var lights = new Long2IntOpenHashMap(4);
        if (player != null && !Boolean.getBoolean("companions.disablePartnerGlow") && Settings.getNow().getGlow()) {
            for (var entity : level.entitiesForRendering()) {
                if (!(entity instanceof PokemonEntity partner) || !partner.isAlive() || partner.isInvisible()
                        || partner.getOwnerUUID() == null || partner.distanceToSqr(player) > 32 * 32) continue;
                var data = partner.getForm().getLightingData();
                if (data == null || data.getLightLevel() <= 0) continue;
                var mode = data.getLiquidGlowMode();
                if (partner.isUnderWater() ? !mode.getGlowsUnderwater() : !mode.getGlowsInLand()) continue;

                // Use the body's centre, so the light follows walking, swimming and flying partners.
                BlockPos pos = BlockPos.containing(partner.getX(), partner.getY(0.5), partner.getZ());
                long key = pos.asLong();
                lights.put(key, Math.max(lights.get(key), Math.min(15, data.getLightLevel())));
            }
            ObjIntConsumer<BlockPos> add = (pos, light) -> {
                if (pos.distSqr(player.blockPosition()) <= 32 * 32) lights.put(pos.asLong(), Math.max(lights.get(pos.asLong()), light));
            };
            Stage.lights(add);
            SolarBeam.lights(level, add);
            dev.companions.spectacle.HyperBeam.lights(level, add);
        }
        emitters.companions$updateLights(lights);
    }
}
