package net.sculknet.sculkprotect.mixin.blocks.terrain;

import net.sculknet.sculkprotect.hook.BlockCapture;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.PointedDripstoneBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;

@Mixin(PointedDripstoneBlock.class)
abstract class PointedDripstoneBlockMixin {
    @WrapMethod(method = "tick")
    private void sculkprotect$captureTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random, Operation<Void> original) {
        BlockCapture.observe(level, pos, "gravity", null, () -> { original.call(state, level, pos, random); return null; });
    }
}
