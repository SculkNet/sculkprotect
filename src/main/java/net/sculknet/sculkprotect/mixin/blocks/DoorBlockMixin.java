package net.sculknet.sculkprotect.mixin.blocks;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.sculknet.sculkprotect.hook.BlockCapture;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(DoorBlock.class)
abstract class DoorBlockMixin {
//? if <1.21 {
    @WrapMethod(method = "use")
    private InteractionResult sculkprotect$captureUse(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit, Operation<InteractionResult> original) {
        BlockPos lower = state.getValue(DoorBlock.HALF) == DoubleBlockHalf.LOWER ? pos : pos.below();
        return BlockCapture.observe(level, lower, "interact", player,
                () -> original.call(state, level, pos, player, hand, hit));
    }
//?} else {
/*
    @WrapMethod(method = "useWithoutItem")
    private InteractionResult sculkprotect$captureUse(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit, Operation<InteractionResult> original) {
        BlockPos lower = state.getValue(DoorBlock.HALF) == DoubleBlockHalf.LOWER ? pos : pos.below();
        return BlockCapture.observe(level, lower, "interact", player,
                () -> original.call(state, level, pos, player, hit));
    }
*/
//?}

    @WrapMethod(method = "neighborChanged")
    private void sculkprotect$captureRedstone(BlockState state, Level level, BlockPos pos,
            net.minecraft.world.level.block.Block block, BlockPos fromPos, boolean moving,
            Operation<Void> original) {
        if (state.getValue(DoorBlock.HALF) == DoubleBlockHalf.LOWER) {
            BlockCapture.observe(level, pos, "redstone", null,
                    () -> original.call(state, level, pos, block, fromPos, moving));
        } else {
            original.call(state, level, pos, block, fromPos, moving);
        }
    }
}
