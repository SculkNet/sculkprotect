package net.sculknet.sculkprotect.mixin.compat.sophisticatedstorage;

//? if fabric && =1.20.1 {
import net.fabricmc.fabric.api.transfer.v1.item.ItemStorage;
import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant;
import net.fabricmc.fabric.api.transfer.v1.storage.Storage;
import net.fabricmc.fabric.api.transfer.v1.storage.StorageView;
import net.minecraft.server.level.ServerLevel;
import net.p3pp3rf1y.sophisticatedstorage.block.StorageBlockEntity;
import net.sculknet.sculkprotect.hook.Capture;
import net.sculknet.sculkprotect.hook.InventoryHooks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = StorageBlockEntity.class, remap = false)
abstract class StorageBlockEntityMixin {
    @Inject(method = "dropContents", at = @At("HEAD"))
    private void sculkprotect$recordStorageBroken(CallbackInfo callback) {
        StorageBlockEntity self = (StorageBlockEntity) (Object) this;
        if (!(self.getLevel() instanceof ServerLevel world) || !Capture.active()) {
            return;
        }
        Storage<ItemVariant> storage = ItemStorage.SIDED.find(world, self.getBlockPos(), null);
        if (storage == null) {
            return;
        }
        for (StorageView<ItemVariant> view : storage) {
            if (!view.isResourceBlank() && view.getAmount() > 0) {
                InventoryHooks.emitStacks(world, self.getBlockPos(), view.getResource().toStack(1),
                        view.getAmount(), false, "broke", null);
            }
        }
    }
}
//?}
