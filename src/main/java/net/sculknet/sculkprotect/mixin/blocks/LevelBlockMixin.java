package net.sculknet.sculkprotect.mixin.blocks;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.sculknet.sculkprotect.hook.BlockCapture;
import net.sculknet.sculkprotect.hook.HookContext;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(Level.class)
abstract class LevelBlockMixin {
    @WrapMethod(method = "setBlock(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;II)Z")
    private boolean sculkprotect$captureSetBlock(BlockPos pos, BlockState state, int flags, int recursion, Operation<Boolean> original) {
        HookContext attribution = HookContext.current();
        if (attribution == null) {
            return original.call(pos, state, flags, recursion);
        }
        return BlockCapture.observe((Level) (Object) this, pos, attribution,
                () -> original.call(pos, state, flags, recursion));
    }
}
