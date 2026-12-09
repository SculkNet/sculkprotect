package net.sculknet.sculkprotect.mixin.blocks;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.sculknet.sculkprotect.hook.Capture;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(BedBlock.class)
abstract class BedBlockMixin {
//? if <1.21 {
    @WrapOperation(method = "use", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;removeBlock(Lnet/minecraft/core/BlockPos;Z)Z"))
    private boolean sculkprotect$captureExplosionPart(Level level, BlockPos removedPos, boolean moving, Operation<Boolean> original,
            BlockState state, Level methodLevel, BlockPos pos, Player player,
            net.minecraft.world.InteractionHand hand, net.minecraft.world.phys.BlockHitResult hit) {
        return sculkprotect$capture(level, removedPos, moving, original, "interact", player);
    }
//?} else {
/*
    @WrapOperation(method = "useWithoutItem", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;removeBlock(Lnet/minecraft/core/BlockPos;Z)Z"))
    private boolean sculkprotect$captureExplosionPart(Level level, BlockPos removedPos, boolean moving, Operation<Boolean> original,
            BlockState state, Level methodLevel, BlockPos pos, Player player,
            net.minecraft.world.phys.BlockHitResult hit) {
        return sculkprotect$capture(level, removedPos, moving, original, "interact", player);
    }
*/
//?}

    @WrapOperation(method = "playerWillDestroy", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;setBlock(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;I)Z"))
    private boolean sculkprotect$captureBreakPart(Level level, BlockPos removedPos, BlockState replacement, int flags, Operation<Boolean> original,
            Level methodLevel, BlockPos pos, BlockState state, Player player) {
        if (!replacement.isAir()) return original.call(level, removedPos, replacement, flags);
        BlockState before = level.getBlockState(removedPos);
        var data = Capture.snapshot(level.getBlockEntity(removedPos));
        boolean removed = original.call(level, removedPos, replacement, flags);
        if (removed && level instanceof ServerLevel world && Capture.active()) {
            Capture.block("block-break", world, removedPos, before, replacement, data, "player", Capture.profile(player));
        }
        return removed;
    }

    private boolean sculkprotect$capture(Level level, BlockPos removedPos, boolean moving, Operation<Boolean> original,
            String source, Player player) {
        BlockState before = level.getBlockState(removedPos);
        var data = Capture.snapshot(level.getBlockEntity(removedPos));
        boolean removed = original.call(level, removedPos, moving);
        if (removed && level instanceof ServerLevel world && Capture.active()) {
            Capture.block("block-break", world, removedPos, before, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), data,
                    source, Capture.profile(player));
        }
        return removed;
    }
}
