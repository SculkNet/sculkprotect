package net.sculknet.sculkprotect.mixin.blocks.natural.coral;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.CoralWallFanBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.sculknet.sculkprotect.hook.BlockCapture;
import org.spongepowered.asm.mixin.Mixin;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;

@Mixin(CoralWallFanBlock.class)
abstract class CoralWallFanBlockMixin {
    @WrapMethod(method = "tick")
    private void sculkprotect$captureDecay(BlockState state, ServerLevel level, BlockPos pos, RandomSource random, Operation<Void> original) {
        BlockCapture.observe(level, pos, "decay", null, () -> { original.call(state, level, pos, random); return null; });
    }
}
