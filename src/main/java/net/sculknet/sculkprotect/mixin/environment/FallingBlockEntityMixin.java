package net.sculknet.sculkprotect.mixin.environment;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.sculknet.sculkprotect.hook.Capture;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(FallingBlockEntity.class)
abstract class FallingBlockEntityMixin {
    @WrapOperation(method = "fall", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;setBlock(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;I)Z"))
    private static boolean sculkprotect$captureFall(Level level, BlockPos position, BlockState state, int flags, Operation<Boolean> original) {
        if (level instanceof ServerLevel world && Capture.active()) {
            BlockPos pos = position.immutable();
            BlockEntity blockEntity = state.hasBlockEntity() ? world.getBlockEntity(pos) : null;
            Capture.block("block-break", world, pos, state, Blocks.AIR.defaultBlockState(), Capture.snapshot(blockEntity), "gravity", null);
        }
        return original.call(level, position, state, flags);
    }

    @WrapOperation(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;setBlock(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;I)Z"))
    private boolean sculkprotect$captureLanding(Level level, BlockPos position, BlockState state, int flags, Operation<Boolean> original) {
        if (level instanceof ServerLevel world && Capture.active()) {
            Capture.block("block-place", world, position, Blocks.AIR.defaultBlockState(), state, null, "gravity", null);
        }
        return original.call(level, position, state, flags);
    }
}
