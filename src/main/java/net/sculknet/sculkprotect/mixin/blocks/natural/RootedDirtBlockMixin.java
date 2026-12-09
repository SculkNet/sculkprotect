package net.sculknet.sculkprotect.mixin.blocks.natural;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.RootedDirtBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.sculknet.sculkprotect.hook.HookContext;
import org.spongepowered.asm.mixin.Mixin;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;

@Mixin(RootedDirtBlock.class)
abstract class RootedDirtBlockMixin {
    @WrapMethod(method = "performBonemeal")
    private void sculkprotect$captureRoots(ServerLevel level, RandomSource random, BlockPos pos, BlockState state, Operation<Void> original) {
        new HookContext("grow", null).capture(() -> { original.call(level, random, pos, state); return null; });
    }
}
