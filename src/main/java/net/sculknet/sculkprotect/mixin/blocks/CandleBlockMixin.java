package net.sculknet.sculkprotect.mixin.blocks;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.AbstractCandleBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.server.level.ServerLevel;
import net.sculknet.sculkprotect.hook.Capture;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(AbstractCandleBlock.class)
abstract class CandleBlockMixin {
    @WrapMethod(method = "extinguish")
    private static void sculkprotect$extinguish(Player player, BlockState state, LevelAccessor accessor, BlockPos pos,
            Operation<Void> original) {
        original.call(player, state, accessor, pos);
        if (accessor instanceof ServerLevel world && Capture.active()) {
            BlockState changed = state.setValue(AbstractCandleBlock.LIT, !state.getValue(AbstractCandleBlock.LIT));
            Capture.block("block-change", world, pos, state, changed, null, "extinguish", Capture.profile(player));
        }
    }
}
