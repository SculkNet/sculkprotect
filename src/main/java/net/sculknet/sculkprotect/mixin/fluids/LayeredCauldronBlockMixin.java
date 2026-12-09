package net.sculknet.sculkprotect.mixin.fluids;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.sculknet.sculkprotect.hook.Capture;
import net.sculknet.sculkprotect.hook.HookContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(LayeredCauldronBlock.class)
abstract class LayeredCauldronBlockMixin {
    @Unique private static ServerPlayer sculkprotect$drainPlayer;

    @WrapMethod(method = "receiveStalactiteDrip")
    private void sculkprotect$captureDrip(BlockState state, Level level, BlockPos pos, Fluid fluid, Operation<Void> original) {
        new HookContext("drip", null).capture(() -> { original.call(state, level, pos, fluid); return null; });
    }

    @WrapMethod(method = "handlePrecipitation")
    private void sculkprotect$capturePrecipitation(BlockState state, Level level, BlockPos pos,
            Biome.Precipitation precipitation, Operation<Void> original) {
        new HookContext("snow", null).capture(() -> { original.call(state, level, pos, precipitation); return null; });
    }

    @WrapMethod(method = "lowerFillLevel")
    private static void sculkprotect$captureDrain(BlockState state, Level level, BlockPos pos, Operation<Void> original) {
        ServerPlayer player = sculkprotect$drainPlayer;
        sculkprotect$drainPlayer = null;
        new HookContext("drain", Capture.profile(player)).capture(() -> { original.call(state, level, pos); return null; });
    }

    @WrapOperation(method = "entityInside", at = @At(value = "INVOKE", target =
            "Lnet/minecraft/world/level/block/LayeredCauldronBlock;handleEntityOnFireInside(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;)V"))
    private void sculkprotect$captureExtinguish(LayeredCauldronBlock cauldron, BlockState state, Level level,
            BlockPos pos, Operation<Void> original, @Local(argsOnly = true) Entity entity) {
        if (entity instanceof ServerPlayer player) sculkprotect$drainPlayer = player;
        original.call(cauldron, state, level, pos);
    }
}
