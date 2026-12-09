package net.sculknet.sculkprotect.mixin.environment.silverfish;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.monster.Silverfish;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import net.sculknet.sculkprotect.hook.Capture;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(targets = "net.minecraft.world.entity.monster.Silverfish$SilverfishMergeWithStoneGoal")
abstract class WanderAndInfestGoalMixin {
    @Unique private Silverfish sculkprotect$silverfish;

    @Inject(method = "<init>", at = @At("RETURN"))
    private void sculkprotect$captureSilverfish(Silverfish silverfish, CallbackInfo callback) {
        sculkprotect$silverfish = silverfish;
    }

    @WrapOperation(method = "start", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/LevelAccessor;setBlock(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;I)Z"))
    private boolean sculkprotect$captureInfest(LevelAccessor level, BlockPos position, BlockState state, int flags, Operation<Boolean> original) {
        if (level instanceof ServerLevel world && Capture.active()) {
            BlockPos pos = position.immutable();
            BlockState before = world.getBlockState(pos);
            Capture.block("block-change", world, pos, before, state, null,
                    BuiltInRegistries.ENTITY_TYPE.getKey(sculkprotect$silverfish.getType()).getPath(), null);
        }
        return original.call(level, position, state, flags);
    }
}
