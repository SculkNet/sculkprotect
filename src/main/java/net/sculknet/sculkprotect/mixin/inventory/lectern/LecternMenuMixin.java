package net.sculknet.sculkprotect.mixin.inventory.lectern;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.LecternMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.LecternBlockEntity;
import net.sculknet.sculkprotect.api.ActionEvents;
import net.sculknet.sculkprotect.hook.Capture;
import net.sculknet.sculkprotect.hook.LecternContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LecternMenu.class)
abstract class LecternMenuMixin {
    @Unique private ItemStack sculkprotect$removedBook = ItemStack.EMPTY;
    @Unique private LecternBlockEntity sculkprotect$lectern;

    @Inject(method = "clickMenuButton", at = @At("HEAD"))
    private void sculkprotect$captureBook(Player player, int button, CallbackInfoReturnable<Boolean> cir) {
        if (button != 3 || !(player instanceof ServerPlayer serverPlayer)) return;
        sculkprotect$lectern = LecternContext.get(serverPlayer.getUUID());
        sculkprotect$removedBook = sculkprotect$lectern == null ? ItemStack.EMPTY : sculkprotect$lectern.getBook().copy();
    }

    @Inject(method = "clickMenuButton", at = @At("RETURN"))
    private void sculkprotect$recordBookTake(Player player, int button, CallbackInfoReturnable<Boolean> cir) {
        if (button == 3 && cir.getReturnValue() && !sculkprotect$removedBook.isEmpty() && sculkprotect$lectern != null
                && player instanceof ServerPlayer serverPlayer && serverPlayer.level() instanceof ServerLevel world && Capture.active()) {
            ActionEvents.ITEM_REMOVE.invoker().record(world, sculkprotect$lectern.getBlockPos(), sculkprotect$removedBook.copy(), "player", serverPlayer);
        }
        sculkprotect$removedBook = ItemStack.EMPTY;
        sculkprotect$lectern = null;
    }
}
