package net.sculknet.sculkprotect.mixin.environment;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.sculknet.sculkprotect.hook.Capture;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(LightningBolt.class)
abstract class LightningBoltMixin {
    @WrapOperation(method = "spawnFire", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;setBlockAndUpdate(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;)Z"))
    private boolean sculkprotect$captureFire(Level level, BlockPos position, BlockState state, Operation<Boolean> original) {
        boolean placed = original.call(level, position, state);
        if (level instanceof ServerLevel world && Capture.active()) {
            Capture.block("block-place", world, position, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), state, null, "lightning_bolt", null);
        }
        return placed;
    }
}
