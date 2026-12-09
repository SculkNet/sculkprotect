package net.sculknet.sculkprotect.hook;

import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;

public interface InventorySlotState {
    void sculkprotect$menu(AbstractContainerMenu menu);
    ItemStack sculkprotect$lastStack();
    void sculkprotect$lastStack(ItemStack stack);
}
