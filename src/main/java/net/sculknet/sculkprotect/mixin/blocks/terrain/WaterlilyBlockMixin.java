package net.sculknet.sculkprotect.mixin.blocks.terrain;

import net.sculknet.sculkprotect.hook.BlockCapture;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.WaterlilyBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;

@Mixin(WaterlilyBlock.class)
abstract class WaterlilyBlockMixin {
    @WrapMethod(method = "entityInside")
    public void sculkprotect$captureBreak(BlockState state, Level level, BlockPos pos, Entity entity, Operation<Void> original) {
        Entity actor = entity.getPassengers().isEmpty() ? null : entity.getPassengers().get(0);
        BlockCapture.observe(level, pos, "vehicle", actor instanceof Player ? actor : null,
                () -> { original.call(state, level, pos, entity); return null; });
    }
}
