package net.sculknet.sculkprotect.mixin.blocks.terrain;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.WetSpongeBlock;
import net.sculknet.sculkprotect.hook.Capture;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(WetSpongeBlock.class)
abstract class WetSpongeBlockMixin {
    @Inject(method = "onPlace", at = @At("RETURN"))
    private void sculkprotect$captureDry(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean moving, CallbackInfo ci) {
        if (level instanceof ServerLevel world) {
            BlockState current = world.getBlockState(pos);
            if (current != state) Capture.block("block-change", world, pos, state, current, null, "dry", null);
        }
    }
}
