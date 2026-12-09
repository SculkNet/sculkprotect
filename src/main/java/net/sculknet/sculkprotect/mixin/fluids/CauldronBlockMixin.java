package net.sculknet.sculkprotect.mixin.fluids;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.CauldronBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.sculknet.sculkprotect.hook.HookContext;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(CauldronBlock.class)
abstract class CauldronBlockMixin {
    @WrapMethod(method = "receiveStalactiteDrip")
    private void sculkprotect$captureDrip(BlockState state, Level level, BlockPos pos, Fluid fluid, Operation<Void> original) {
        new HookContext("drip", null).capture(() -> { original.call(state, level, pos, fluid); return null; });
    }

    @WrapMethod(method = "handlePrecipitation")
    private void sculkprotect$capturePrecipitation(BlockState state, Level level, BlockPos pos,
            Biome.Precipitation precipitation, Operation<Void> original) {
        new HookContext("snow", null).capture(() -> { original.call(state, level, pos, precipitation); return null; });
    }
}
