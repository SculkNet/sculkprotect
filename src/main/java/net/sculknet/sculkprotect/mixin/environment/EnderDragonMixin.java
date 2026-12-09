package net.sculknet.sculkprotect.mixin.environment;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.level.Level;
import net.sculknet.sculkprotect.hook.Capture;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(EnderDragon.class)
abstract class EnderDragonMixin {
    @WrapOperation(method = "checkWalls", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;removeBlock(Lnet/minecraft/core/BlockPos;Z)Z"))
    private boolean sculkprotect$captureWallBreak(Level level, BlockPos position, boolean drops, Operation<Boolean> original) {
        if (level instanceof ServerLevel world && Capture.active()) {
            BlockPos pos = position.immutable();
            Capture.block("block-break", world, pos, world.getBlockState(pos), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(),
                    Capture.snapshot(world.getBlockEntity(pos)), "ender_dragon", null);
        }
        return original.call(level, position, drops);
    }
}
