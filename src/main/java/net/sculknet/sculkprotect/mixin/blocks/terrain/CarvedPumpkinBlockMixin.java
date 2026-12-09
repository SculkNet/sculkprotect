package net.sculknet.sculkprotect.mixin.blocks.terrain;

import net.sculknet.sculkprotect.hook.HookContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.CarvedPumpkinBlock;
import net.minecraft.world.level.block.state.pattern.BlockPattern;
import org.spongepowered.asm.mixin.Mixin;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;

@Mixin(CarvedPumpkinBlock.class)
abstract class CarvedPumpkinBlockMixin {
    @WrapMethod(method = "clearPatternBlocks")
    private static void sculkprotect$capturePattern(Level level, BlockPattern.BlockPatternMatch pattern, Operation<Void> original) {
        new HookContext("statue", null).capture( () -> { original.call(level, pattern); return null; });
    }
}
