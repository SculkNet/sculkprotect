package net.sculknet.sculkprotect.mixin.inventory;

import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.sculknet.sculkprotect.hook.InventoryHooks;
import net.sculknet.sculkprotect.hook.InventoryMenuState;
import net.sculknet.sculkprotect.hook.InventorySlotState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Slot.class)
abstract class SlotMixin implements InventorySlotState {
    @Unique private AbstractContainerMenu sculkprotect$menu;
    @Unique private ItemStack sculkprotect$last = ItemStack.EMPTY;

    @Override public void sculkprotect$menu(AbstractContainerMenu menu) { sculkprotect$menu = menu; }
    @Override public ItemStack sculkprotect$lastStack() { return sculkprotect$last; }
    @Override public void sculkprotect$lastStack(ItemStack stack) { sculkprotect$last = stack.copy(); }

    @Inject(method = "setChanged", at = @At("HEAD"))
    private void sculkprotect$recordChange(CallbackInfo ci) {
        Slot slot = (Slot) (Object) this;
        ItemStack current = slot.getItem().copy();
        if (InventoryHooks.position(slot) != null && sculkprotect$menu instanceof InventoryMenuState state) {
            state.sculkprotect$changed(sculkprotect$last, current);
        }
        sculkprotect$last = current;
    }
}
