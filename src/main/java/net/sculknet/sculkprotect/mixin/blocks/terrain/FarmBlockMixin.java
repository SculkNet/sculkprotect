package net.sculknet.sculkprotect.mixin.blocks.terrain;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.FarmBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.sculknet.sculkprotect.hook.Capture;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(FarmBlock.class)
abstract class FarmBlockMixin {
    @Inject(method = "turnToDirt", at = @At("HEAD"))
    private static void sculkprotect$captureTurn(Entity entity, BlockState state, Level level, BlockPos pos, CallbackInfo ci) {
        if (level instanceof net.minecraft.server.level.ServerLevel world) {
            Capture.block("block-change", world, pos, state, Blocks.DIRT.defaultBlockState(), null, "trample", Capture.profile(entity));
        }
    }
}
