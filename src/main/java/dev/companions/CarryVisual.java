package dev.companions;

import com.cobblemon.mod.common.entity.pokemon.PokemonEntity;
import java.util.function.BooleanSupplier;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentTarget;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.item.ItemEntity;

/** Transient display data on the real drop. Fabric also sends it to newly tracking players. */
public record CarryVisual(int carrier, long pickedUp, double x, double y, double z) {
    private static AttachmentType<CarryVisual> type;
    private static final ThreadLocal<Integer> tickingPartner = new ThreadLocal<>();

    public static void register() {
        type = AttachmentRegistry.create(ResourceLocation.fromNamespaceAndPath("companions", "carry"),
            builder -> builder.syncWith(StreamCodec.composite(
                ByteBufCodecs.VAR_INT, CarryVisual::carrier,
                ByteBufCodecs.VAR_LONG, CarryVisual::pickedUp,
                ByteBufCodecs.DOUBLE, CarryVisual::x,
                ByteBufCodecs.DOUBLE, CarryVisual::y,
                ByteBufCodecs.DOUBLE, CarryVisual::z,
                CarryVisual::new), AttachmentSyncPredicate.all()));
    }

    // Only the order doing the pickup can identify its carrier. Never infer it from proximity.
    public static boolean tick(PartnerOrder order) {
        return withCarrier(order.getActor(), order::tick);
    }

    /** Marks [actor] as the carrier for any drop picked up during [step] (e.g. farm-team delivery). */
    public static boolean withCarrier(PokemonEntity actor, BooleanSupplier step) {
        tickingPartner.set(actor.getId());
        try {
            return step.getAsBoolean();
        } finally {
            tickingPartner.remove();
        }
    }

    public static void update(ItemEntity drop, boolean carried) {
        var target = (AttachmentTarget) drop;
        if (!carried) {
            target.removeAttached(type);
            return;
        }
        var id = tickingPartner.get();
        if (id != null) {
            target.setAttached(type, new CarryVisual(id, drop.level().getGameTime(),
                drop.getX(), drop.getY(), drop.getZ()));
        }
    }

    public static CarryVisual get(ItemEntity drop) {
        return ((AttachmentTarget) drop).getAttached(type);
    }
}
