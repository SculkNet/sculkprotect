package net.sculknet.sculkprotect.hook;

import net.minecraft.core.BlockPos;
import net.minecraft.world.Container;
import net.minecraft.world.inventory.Slot;

public final class InventoryHooks {
    private InventoryHooks() { }

    public static BlockPos position(Slot slot) {
        Container container = slot.container;
        if (container instanceof net.minecraft.world.CompoundContainer compound) {
            int firstSize = ((CompoundContainerState) compound).sculkprotect$container(0).getContainerSize();
            container = ((CompoundContainerState) compound).sculkprotect$container(slot.getContainerSlot() >= firstSize ? 1 : 0);
        }
        return container instanceof InventoryPosition located ? located.sculkprotect$position() : null;
    }
}
