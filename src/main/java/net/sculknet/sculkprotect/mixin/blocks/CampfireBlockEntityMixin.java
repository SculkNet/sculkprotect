package net.sculknet.sculkprotect.mixin.blocks;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.CampfireBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.sculknet.sculkprotect.hook.Capture;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(CampfireBlockEntity.class)
abstract class CampfireBlockEntityMixin {
    @Inject(method = "cookTick", at = @At(value = "INVOKE", shift = At.Shift.AFTER,
            target = "Lnet/minecraft/world/Containers;dropItemStack(Lnet/minecraft/world/level/Level;DDDLnet/minecraft/world/item/ItemStack;)V"))
    private static void sculkprotect$recordCook(Level level, BlockPos pos, BlockState state,
                                        CampfireBlockEntity campfire, CallbackInfo callback) {
        if (level instanceof ServerLevel world && Capture.active()) {
            Capture.block("block-change", world, pos, state, state, Capture.snapshot(campfire), "remove", null);
        }
    }
}
