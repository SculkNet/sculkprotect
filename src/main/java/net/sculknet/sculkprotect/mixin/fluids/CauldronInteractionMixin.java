package net.sculknet.sculkprotect.mixin.fluids;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.cauldron.CauldronInteraction;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.sculknet.sculkprotect.hook.Capture;
import net.sculknet.sculkprotect.hook.HookContext;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(CauldronInteraction.class)
interface CauldronInteractionMixin {
//? if <1.21 {
    @WrapMethod(method = "fillBucket")
    private static InteractionResult sculkprotect$captureDrain(BlockState state, Level level, BlockPos pos, Player player,
            InteractionHand hand, ItemStack input, ItemStack output, Predicate<BlockState> predicate,
            SoundEvent sound, Operation<InteractionResult> original) {
        return new HookContext("drain", Capture.profile(player)).capture(() -> original.call(state, level, pos,
                player, hand, input, output, predicate, sound));
    }

    @WrapMethod(method = "emptyBucket")
    private static InteractionResult sculkprotect$captureFill(Level level, BlockPos pos, Player player, InteractionHand hand,
            ItemStack stack, BlockState state, SoundEvent sound, Operation<InteractionResult> original) {
        return new HookContext("fill", Capture.profile(player)).capture(() -> original.call(level, pos, player, hand,
                stack, state, sound));
    }

    @WrapMethod(method = "method_32219")
    private static InteractionResult sculkprotect$captureBottleA(BlockState state, Level level, BlockPos pos, Player player,
            InteractionHand hand, ItemStack stack, Operation<InteractionResult> original) {
        return new HookContext("fill", Capture.profile(player)).capture(() -> original.call(state, level, pos, player, hand, stack));
    }

    @WrapMethod(method = "method_32222")
    private static InteractionResult sculkprotect$captureBottleB(BlockState state, Level level, BlockPos pos, Player player,
            InteractionHand hand, ItemStack stack, Operation<InteractionResult> original) {
        return new HookContext("fill", Capture.profile(player)).capture(() -> original.call(state, level, pos, player, hand, stack));
    }
//?} else {
/*
    @WrapMethod(method = "fillBucket")
    private static net.minecraft.world.ItemInteractionResult sculkprotect$captureDrain(BlockState state, Level level, BlockPos pos, Player player,
            InteractionHand hand, ItemStack input, ItemStack output, Predicate<BlockState> predicate,
            SoundEvent sound, Operation<net.minecraft.world.ItemInteractionResult> original) {
        return new HookContext("drain", Capture.profile(player)).capture(() -> original.call(state, level, pos,
                player, hand, input, output, predicate, sound));
    }

    @WrapMethod(method = "emptyBucket")
    private static net.minecraft.world.ItemInteractionResult sculkprotect$captureFill(Level level, BlockPos pos, Player player, InteractionHand hand,
            ItemStack stack, BlockState state, SoundEvent sound, Operation<net.minecraft.world.ItemInteractionResult> original) {
        return new HookContext("fill", Capture.profile(player)).capture(() -> original.call(level, pos, player, hand,
                stack, state, sound));
    }
*/
//?}
}
