package net.sculknet.sculkprotect.mixin.blocks;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.JukeboxBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.sculknet.sculkprotect.hook.BlockCapture;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(JukeboxBlock.class)
abstract class JukeboxBlockMixin {
//? if <1.21 {
    @WrapMethod(method = "use")
    private InteractionResult sculkprotect$recordEjection(BlockState state, Level level, BlockPos pos, Player player,
                                                   InteractionHand hand, BlockHitResult hit,
                                                   Operation<InteractionResult> original) {
        if (!state.getValue(JukeboxBlock.HAS_RECORD)) {
            return original.call(state, level, pos, player, hand, hit);
        }
        return BlockCapture.observe(level, pos, "interact", player,
                () -> original.call(state, level, pos, player, hand, hit));
    }
//?} else {
/*
    @WrapMethod(method = "useWithoutItem")
    private InteractionResult sculkprotect$recordEjection(BlockState state, Level level, BlockPos pos, Player player,
                                                   BlockHitResult hit,
                                                   Operation<InteractionResult> original) {
        if (!state.getValue(JukeboxBlock.HAS_RECORD)) {
            return original.call(state, level, pos, player, hit);
        }
        return BlockCapture.observe(level, pos, "interact", player,
                () -> original.call(state, level, pos, player, hit));
    }

    @WrapMethod(method = "useItemOn")
    private net.minecraft.world.ItemInteractionResult sculkprotect$useItem(net.minecraft.world.item.ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                                   InteractionHand hand, BlockHitResult hit,
                                                   Operation<net.minecraft.world.ItemInteractionResult> original) {
        if (!state.getValue(JukeboxBlock.HAS_RECORD)) {
            return original.call(stack, state, level, pos, player, hand, hit);
        }
        return BlockCapture.observe(level, pos, "interact", player,
                () -> original.call(stack, state, level, pos, player, hand, hit));
    }
*/
//?}
}
