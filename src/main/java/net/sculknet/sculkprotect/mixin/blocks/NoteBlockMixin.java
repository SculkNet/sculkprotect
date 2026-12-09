package net.sculknet.sculkprotect.mixin.blocks;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.NoteBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.sculknet.sculkprotect.hook.BlockCapture;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(NoteBlock.class)
abstract class NoteBlockMixin {
//? if <1.21 {
    @WrapMethod(method = "use")
    private InteractionResult sculkprotect$recordUse(BlockState state, Level level, BlockPos pos, Player player,
            InteractionHand hand, BlockHitResult hit, Operation<InteractionResult> original) {
        return BlockCapture.observe(level, pos, "player", player,
                () -> original.call(state, level, pos, player, hand, hit));
    }
//?} else {
/*
    @WrapMethod(method = "useWithoutItem")
    private InteractionResult sculkprotect$recordUse(BlockState state, Level level, BlockPos pos, Player player,
            BlockHitResult hit, Operation<InteractionResult> original) {
        return BlockCapture.observe(level, pos, "player", player,
                () -> original.call(state, level, pos, player, hit));
    }
*/
//?}
}
