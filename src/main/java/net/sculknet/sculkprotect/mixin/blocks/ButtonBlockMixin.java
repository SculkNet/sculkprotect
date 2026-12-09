package net.sculknet.sculkprotect.mixin.blocks;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.ButtonBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.sculknet.sculkprotect.hook.HookContext;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(ButtonBlock.class)
abstract class ButtonBlockMixin {
//? if <1.21 {
    @WrapMethod(method = "use")
    private InteractionResult sculkprotect$captureUse(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit, Operation<InteractionResult> original) {
        return new HookContext("player", net.sculknet.sculkprotect.hook.Capture.profile(player))
                .capture(() -> original.call(state, level, pos, player, hand, hit));
    }
//?} else {
/*
    @WrapMethod(method = "useWithoutItem")
    private InteractionResult sculkprotect$captureUse(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit, Operation<InteractionResult> original) {
        return new HookContext("player", net.sculknet.sculkprotect.hook.Capture.profile(player))
                .capture(() -> original.call(state, level, pos, player, hit));
    }
*/
//?}
//? if <1.21 {
    @WrapMethod(method = "press")
    private void sculkprotect$capturePress(BlockState state, Level level, BlockPos pos,
            Operation<Void> original) {
        HookContext attribution = HookContext.current();
        if (attribution == null) original.call(state, level, pos);
        else attribution.capture(() -> original.call(state, level, pos));
    }
//?} else {
/*
    @WrapMethod(method = "press")
    private void sculkprotect$capturePress(BlockState state, Level level, BlockPos pos, Player player,
            Operation<Void> original) {
        HookContext attribution = HookContext.current();
        if (attribution == null) original.call(state, level, pos, player);
        else attribution.capture(() -> original.call(state, level, pos, player));
    }
*/
//?}

}
