package net.sculknet.sculkprotect.mixin.inventory;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.sculknet.sculkprotect.hook.InventoryMenuState;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(targets = "net.minecraft.world.level.block.ChestBlock$2$1")
abstract class ChestBlockMixin {
//? if fabric {
    @Shadow @Final private ChestBlockEntity val$first;
//?} else {
/*
    @Shadow(aliases = "val$p_51604_") @Final private ChestBlockEntity val$first;
*/
//?}

    @Inject(method = "createMenu", at = @At("RETURN"))
    private void sculkprotect$setDoubleChestPosition(int id, Inventory inventory, Player player,
                                               CallbackInfoReturnable<AbstractContainerMenu> cir) {
        AbstractContainerMenu menu = cir.getReturnValue();
        if (menu instanceof InventoryMenuState state) {
            BlockPos position = val$first.getBlockPos();
            state.sculkprotect$position(position);
        }
    }
}
