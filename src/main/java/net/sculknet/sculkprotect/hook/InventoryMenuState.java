package net.sculknet.sculkprotect.hook;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

public interface InventoryMenuState {
    void sculkprotect$position(BlockPos position);
    BlockPos sculkprotect$position();
    void sculkprotect$player(ServerPlayer player);
    void sculkprotect$changed(ItemStack before, ItemStack after);
}
