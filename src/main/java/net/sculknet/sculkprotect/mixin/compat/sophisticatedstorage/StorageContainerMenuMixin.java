package net.sculknet.sculkprotect.mixin.compat.sophisticatedstorage;

//? if fabric && =1.20.1 {
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.p3pp3rf1y.sophisticatedcore.common.gui.StorageContainerMenuBase;
import net.p3pp3rf1y.sophisticatedstorage.block.StorageBlockEntity;
import net.p3pp3rf1y.sophisticatedstorage.common.gui.StorageContainerMenu;
import net.sculknet.sculkprotect.hook.InventoryMenuState;
import net.sculknet.sculkprotect.hook.InventorySlotState;
import net.sculknet.sculkprotect.hook.TrackedSlot;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = StorageContainerMenu.class, remap = false)
abstract class StorageContainerMenuMixin {
    @Shadow @Final private StorageBlockEntity storageBlockEntity;

    @Inject(method = "<init>(Lnet/minecraft/world/inventory/MenuType;ILnet/minecraft/world/entity/player/Player;Lnet/minecraft/core/BlockPos;)V",
            at = @At("RETURN"))
    private void sculkprotect$bindStoragePosition(MenuType<?> menuType, int containerId, Player player, BlockPos pos,
                                                  CallbackInfo callback) {
        if (!(this instanceof InventoryMenuState state)) {
            return;
        }
        state.sculkprotect$position(storageBlockEntity.getBlockPos());
        if (player instanceof ServerPlayer serverPlayer) {
            state.sculkprotect$player(serverPlayer);
        }
        AbstractContainerMenu menu = (AbstractContainerMenu) (Object) this;
        StorageContainerMenuBase<?> base = (StorageContainerMenuBase<?>) (Object) this;
        for (Slot slot : base.realInventorySlots) {
            if (slot instanceof TrackedSlot && slot instanceof InventorySlotState slotState) {
                slotState.sculkprotect$menu(menu);
                slotState.sculkprotect$lastStack(slot.getItem().copy());
            }
        }
    }

    @Inject(method = "removed", at = @At("HEAD"))
    private void sculkprotect$flushSlotChanges(Player player, CallbackInfo callback) {
        if (!(this instanceof InventoryMenuState state)) {
            return;
        }
        if (player instanceof ServerPlayer serverPlayer) {
            state.sculkprotect$player(serverPlayer);
        }
        StorageContainerMenuBase<?> base = (StorageContainerMenuBase<?>) (Object) this;
        for (Slot slot : base.realInventorySlots) {
            if (slot instanceof TrackedSlot && slot instanceof InventorySlotState slotState) {
                ItemStack current = slot.getItem().copy();
                ItemStack last = slotState.sculkprotect$lastStack();
                if (!ItemStack.matches(last, current)) {
                    state.sculkprotect$changed(last, current);
                    slotState.sculkprotect$lastStack(current);
                }
            }
        }
    }
}
//?}
