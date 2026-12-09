package net.sculknet.sculkprotect.mixin.blocks;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.CakeBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.sculknet.sculkprotect.hook.BlockCapture;
import net.sculknet.sculkprotect.hook.Capture;
import net.sculknet.sculkprotect.hook.HookContext;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(CakeBlock.class)
abstract class CakeBlockMixin {
//? if <1.21 {
    @WrapMethod(method = "use")
    private InteractionResult sculkprotect$use(BlockState state, Level level, BlockPos pos, Player player,
            net.minecraft.world.InteractionHand hand, BlockHitResult hit, Operation<InteractionResult> original) {
        return BlockCapture.observe(level, pos, new HookContext("interact", Capture.profile(player)),
                () -> original.call(state, level, pos, player, hand, hit));
    }
//?} else {
/*
    @WrapMethod(method = "useWithoutItem")
    private InteractionResult sculkprotect$use(BlockState state, Level level, BlockPos pos, Player player,
            BlockHitResult hit, Operation<InteractionResult> original) {
        return BlockCapture.observe(level, pos, new HookContext("interact", Capture.profile(player)),
                () -> original.call(state, level, pos, player, hit));
    }

    @WrapMethod(method = "useItemOn")
    private net.minecraft.world.ItemInteractionResult sculkprotect$useItem(net.minecraft.world.item.ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
            net.minecraft.world.InteractionHand hand, BlockHitResult hit, Operation<net.minecraft.world.ItemInteractionResult> original) {
        return BlockCapture.observe(level, pos, new HookContext("interact", Capture.profile(player)),
                () -> original.call(stack, state, level, pos, player, hand, hit));
    }
*/
//?}

    @WrapMethod(method = "eat")
    private static InteractionResult sculkprotect$eat(LevelAccessor level, BlockPos pos, BlockState state, Player player,
            Operation<InteractionResult> original) {
        return BlockCapture.observe((Level) level, pos, new HookContext("consume", Capture.profile(player)),
                () -> original.call(level, pos, state, player));
    }
}
