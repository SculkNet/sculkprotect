package net.sculknet.sculkprotect.mixin.environment;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.monster.Ravager;
import net.minecraft.world.level.Level;
import net.sculknet.sculkprotect.hook.Capture;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Ravager.class)
abstract class RavagerMixin {
    @WrapOperation(method = "aiStep", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;destroyBlock(Lnet/minecraft/core/BlockPos;ZLnet/minecraft/world/entity/Entity;)Z"))
    private boolean sculkprotect$captureBreak(Level level, BlockPos position, boolean drops, net.minecraft.world.entity.Entity breaker,
                                       Operation<Boolean> original) {
        if (level instanceof ServerLevel world && Capture.active()) {
            BlockPos pos = position.immutable();
            Capture.block("block-break", world, pos, world.getBlockState(pos), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(),
                    Capture.snapshot(world.getBlockEntity(pos)), "ravager", null);
        }
        return original.call(level, position, drops, breaker);
    }
}
