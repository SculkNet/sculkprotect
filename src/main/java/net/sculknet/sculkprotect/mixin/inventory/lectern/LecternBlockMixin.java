package net.sculknet.sculkprotect.mixin.inventory.lectern;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.LecternBlock;
import net.minecraft.world.level.block.entity.LecternBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.sculknet.sculkprotect.hook.Capture;
import net.sculknet.sculkprotect.hook.LecternContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LecternBlock.class)
abstract class LecternBlockMixin {
    @Inject(method = "openScreen", at = @At("HEAD"))
    private static void sculkprotect$rememberOpenedLectern(Level level, BlockPos pos, Player player, CallbackInfo ci) {
        if (player instanceof ServerPlayer serverPlayer && level.getBlockEntity(pos) instanceof LecternBlockEntity lectern) {
            LecternContext.set(serverPlayer.getUUID(), lectern);
        }
    }

    @Inject(method = "placeBook", at = @At("RETURN"))
//? if <1.21 {
    private static void sculkprotect$recordBookPlacement(Entity actor, Level level, BlockPos pos, BlockState state,
//?} else {
/*
    private static void sculkprotect$recordBookPlacement(net.minecraft.world.entity.LivingEntity actor, Level level, BlockPos pos, BlockState state,
*/
//?}
            net.minecraft.world.item.ItemStack book, CallbackInfo ci) {
        if (!(level instanceof ServerLevel world) || !Capture.active()
                || !(level.getBlockEntity(pos) instanceof LecternBlockEntity)) return;
        Capture.inventory("item-insert", world, pos, book.copy(), "player",
                actor instanceof ServerPlayer player ? player : null);
    }
}
