package net.sculknet.sculkprotect.mixin.compat.sophisticatedstorage;

//? if fabric && =1.20.1 {
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.fabricmc.fabric.api.transfer.v1.item.ItemStorage;
import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant;
import net.fabricmc.fabric.api.transfer.v1.storage.SlottedStorage;
import net.fabricmc.fabric.api.transfer.v1.storage.Storage;
import net.fabricmc.fabric.api.transfer.v1.storage.base.SingleSlotStorage;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.p3pp3rf1y.sophisticatedstorage.block.LimitedBarrelBlockEntity;
import net.sculknet.sculkprotect.hook.Capture;
import net.sculknet.sculkprotect.hook.InventoryHooks;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(value = LimitedBarrelBlockEntity.class, remap = false)
abstract class LimitedBarrelBlockEntityMixin {
    @WrapMethod(method = "depositItem")
    private boolean sculkprotect$recordDeposit(Player player, InteractionHand hand, ItemStack stackInHand, int slot,
                                               Operation<Boolean> original) {
        LimitedBarrelBlockEntity self = (LimitedBarrelBlockEntity) (Object) this;
        if (!(self.getLevel() instanceof ServerLevel world) || !Capture.active()) {
            return original.call(player, hand, stackInHand, slot);
        }
        Storage<ItemVariant> storage = ItemStorage.SIDED.find(world, self.getBlockPos(), null);
        if (!(storage instanceof SlottedStorage<ItemVariant> slotted) || slot < 0 || slot >= slotted.getSlotCount()) {
            return original.call(player, hand, stackInHand, slot);
        }
        SingleSlotStorage<ItemVariant> view = slotted.getSlot(slot);
        long beforeAmount = view.isResourceBlank() ? 0 : view.getAmount();
        boolean result = original.call(player, hand, stackInHand, slot);
        if (result) {
            SingleSlotStorage<ItemVariant> afterView = slotted.getSlot(slot);
            long inserted = (afterView.isResourceBlank() ? 0 : afterView.getAmount()) - beforeAmount;
            if (inserted > 0 && !afterView.isResourceBlank()) {
                InventoryHooks.emitStacks(world, self.getBlockPos(), afterView.getResource().toStack(1),
                        inserted, true, "player", player);
            }
        }
        return result;
    }

    @WrapMethod(method = "tryToTakeItem")
    private boolean sculkprotect$recordTake(Player player, int slot, Operation<Boolean> original) {
        LimitedBarrelBlockEntity self = (LimitedBarrelBlockEntity) (Object) this;
        if (!(self.getLevel() instanceof ServerLevel world) || !Capture.active()) {
            return original.call(player, slot);
        }
        Storage<ItemVariant> storage = ItemStorage.SIDED.find(world, self.getBlockPos(), null);
        if (!(storage instanceof SlottedStorage<ItemVariant> slotted) || slot < 0 || slot >= slotted.getSlotCount()) {
            return original.call(player, slot);
        }
        SingleSlotStorage<ItemVariant> view = slotted.getSlot(slot);
        ItemVariant beforeResource = view.getResource();
        long beforeAmount = view.isResourceBlank() ? 0 : view.getAmount();
        boolean result = original.call(player, slot);
        if (result && !beforeResource.isBlank() && beforeAmount > 0) {
            SingleSlotStorage<ItemVariant> afterView = slotted.getSlot(slot);
            long removed = beforeAmount - (afterView.isResourceBlank() ? 0 : afterView.getAmount());
            if (removed > 0) {
                InventoryHooks.emitStacks(world, self.getBlockPos(), beforeResource.toStack(1),
                        removed, false, "player", player);
            }
        }
        return result;
    }
}
//?}
