package net.sculknet.sculkprotect.mixin.blocks.natural;

import net.sculknet.sculkprotect.hook.BlockCapture;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.ScaffoldingBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;

@Mixin(ScaffoldingBlock.class)
abstract class ScaffoldingBlockMixin {
    @WrapMethod(method = "tick")
    private void sculkprotect$captureTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random, Operation<Void> original) {
        BlockCapture.observe(level, pos, "gravity", null, () -> { original.call(state, level, pos, random); return null; });
    }
}
