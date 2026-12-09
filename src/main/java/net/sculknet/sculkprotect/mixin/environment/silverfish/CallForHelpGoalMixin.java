package net.sculknet.sculkprotect.mixin.environment.silverfish;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.sculknet.sculkprotect.hook.Capture;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(targets = "net.minecraft.world.entity.monster.Silverfish$SilverfishWakeUpFriendsGoal")
abstract class CallForHelpGoalMixin {
    @WrapOperation(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;destroyBlock(Lnet/minecraft/core/BlockPos;ZLnet/minecraft/world/entity/Entity;)Z"))
    private boolean sculkprotect$captureInfestedBreak(Level level, BlockPos position, boolean drops, Entity source, Operation<Boolean> original) {
        if (level instanceof ServerLevel world && Capture.active()) {
            BlockPos pos = position.immutable();
            Capture.block("block-break", world, pos, world.getBlockState(pos), Blocks.AIR.defaultBlockState(), null,
                    net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(source.getType()).getPath(), null);
        }
        return original.call(level, position, drops, source);
    }
}
