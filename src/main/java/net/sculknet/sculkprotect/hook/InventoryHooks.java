package net.sculknet.sculkprotect.hook;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;

public final class InventoryHooks {
    private InventoryHooks() { }

    public static BlockPos position(Slot slot) {
        Container container = slot.container;
        if (container instanceof net.minecraft.world.CompoundContainer compound) {
            int firstSize = ((CompoundContainerState) compound).sculkprotect$container(0).getContainerSize();
            container = ((CompoundContainerState) compound).sculkprotect$container(slot.getContainerSlot() >= firstSize ? 1 : 0);
        }
        return position(container);
    }

    public static BlockPos position(Container container) {
        if (container instanceof InventoryPosition located) {
            return located.sculkprotect$position();
        }
        return container instanceof BlockEntity blockEntity ? blockEntity.getBlockPos() : null;
    }

    public static boolean isTracked(Slot slot) {
        return position(slot) != null || slot instanceof TrackedSlot;
    }

    public static void emitStacks(ServerLevel world, BlockPos pos, ItemStack prototype, long totalCount,
                                  boolean insert, String source, LivingEntity actor) {
        if (prototype.isEmpty() || totalCount <= 0) {
            return;
        }
        int max = Math.max(1, prototype.getMaxStackSize());
        long remaining = totalCount;
        BlockPos immutablePos = pos.immutable();
        while (remaining > 0) {
            int count = (int) Math.min(remaining, max);
            ItemStack stack = prototype.copyWithCount(count);
            if (insert) {
                Capture.inventory("item-insert", world, immutablePos, stack, source, actor);
            } else {
                Capture.inventory("item-remove", world, immutablePos, stack, source, actor);
            }
            remaining -= count;
        }
    }
}
