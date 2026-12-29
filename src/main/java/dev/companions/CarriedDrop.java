package dev.companions;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import java.util.UUID;

/** Server-only lease on the original dropped stack. Never saved or copied. */
public interface CarriedDrop {
    boolean companionsAllows(UUID trainer);
    boolean companionsCarried();
    void companionsCarry(boolean carried);

    // Creative inventory.add consumes overflow, including when only part of a stack fits.
    static boolean fits(Player player, ItemStack stack) {
        var inventory = player.getInventory();
        int needed = stack.getCount();
        for (var slot : inventory.items) {
            if (slot.isEmpty()) {
                needed -= inventory.getMaxStackSize(stack);
            } else if (slot.isStackable() && ItemStack.isSameItemSameComponents(slot, stack)) {
                needed -= Math.max(0, inventory.getMaxStackSize(slot) - slot.getCount());
            }
            if (needed <= 0) return true;
        }
        return false;
    }
}
