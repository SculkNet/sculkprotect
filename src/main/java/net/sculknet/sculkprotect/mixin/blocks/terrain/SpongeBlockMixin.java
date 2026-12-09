package net.sculknet.sculkprotect.mixin.blocks.terrain;

import net.sculknet.sculkprotect.hook.HookContext;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.SpongeBlock;
import org.spongepowered.asm.mixin.Mixin;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;

@Mixin(SpongeBlock.class)
abstract class SpongeBlockMixin {
//? if <1.21 {
    @WrapMethod(method = "method_49829")
    private static boolean sculkprotect$captureWaterRemoval(BlockPos start, Level level, BlockPos current,
                                                      Operation<Boolean> original) {
        return new HookContext("sponge", null).capture( () -> original.call(start, level, current));
    }
//?} else {
/*
    @WrapMethod(method = "removeWaterBreadthFirstSearch")
    private boolean sculkprotect$captureWaterRemoval(Level level, BlockPos pos, Operation<Boolean> original) {
        return new HookContext("sponge", null).capture(() -> original.call(level, pos));
    }
*/
//?}
}
