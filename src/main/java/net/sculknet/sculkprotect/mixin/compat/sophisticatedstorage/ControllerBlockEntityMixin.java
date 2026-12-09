package net.sculknet.sculkprotect.mixin.compat.sophisticatedstorage;

//? if fabric && =1.20.1 {
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant;
import net.fabricmc.fabric.api.transfer.v1.transaction.TransactionContext;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.p3pp3rf1y.sophisticatedstorage.block.ControllerBlockEntity;
import net.sculknet.sculkprotect.hook.Capture;
import net.sculknet.sculkprotect.hook.InventoryHooks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = ControllerBlockEntity.class, remap = false)
abstract class ControllerBlockEntityMixin {
    @WrapOperation(method = "depositPlayerItems", at = @At(value = "INVOKE",
            target = "Lnet/p3pp3rf1y/sophisticatedstorage/block/ControllerBlockEntity;insert(Lnet/fabricmc/fabric/api/transfer/v1/item/ItemVariant;JLnet/fabricmc/fabric/api/transfer/v1/transaction/TransactionContext;Z)J"))
    private long sculkprotect$recordControllerDeposit(ControllerBlockEntity controller, ItemVariant resource,
                                                      long maxAmount, TransactionContext transaction, boolean simulate,
                                                      Operation<Long> original, @Local(argsOnly = true) Player player) {
        long inserted = original.call(controller, resource, maxAmount, transaction, simulate);
        BlockEntity entity = (BlockEntity) (Object) controller;
        if (!simulate && inserted > 0 && entity.getLevel() instanceof ServerLevel world && Capture.active()) {
            InventoryHooks.emitStacks(world, entity.getBlockPos(), resource.toStack(1), inserted, true, "player", player);
        }
        return inserted;
    }
}
//?}
