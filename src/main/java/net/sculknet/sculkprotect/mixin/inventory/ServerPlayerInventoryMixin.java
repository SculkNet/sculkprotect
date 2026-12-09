package net.sculknet.sculkprotect.mixin.inventory;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.sculknet.sculkprotect.hook.InventoryMenuState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ServerPlayer.class)
abstract class ServerPlayerInventoryMixin {
//? if fabric {
    @WrapOperation(method = "openMenu", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/MenuProvider;createMenu(ILnet/minecraft/world/entity/player/Inventory;Lnet/minecraft/world/entity/player/Player;)Lnet/minecraft/world/inventory/AbstractContainerMenu;"))
//?} else {
/*
    @WrapOperation(method = "openMenu(Lnet/minecraft/world/MenuProvider;Ljava/util/function/Consumer;)Ljava/util/OptionalInt;", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/MenuProvider;createMenu(ILnet/minecraft/world/entity/player/Inventory;Lnet/minecraft/world/entity/player/Player;)Lnet/minecraft/world/inventory/AbstractContainerMenu;"))
*/
//?}
    private AbstractContainerMenu sculkprotect$setMenuPosition(MenuProvider provider, int id, Inventory inventory, Player player,
                                                         Operation<AbstractContainerMenu> original) {
        AbstractContainerMenu menu = original.call(provider, id, inventory, player);
        if (menu instanceof InventoryMenuState state && provider instanceof BlockEntity entity) {
            state.sculkprotect$position(entity.getBlockPos());
        }
        return menu;
    }
}
