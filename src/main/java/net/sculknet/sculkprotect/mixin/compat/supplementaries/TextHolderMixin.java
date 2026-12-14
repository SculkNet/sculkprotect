package net.sculknet.sculkprotect.mixin.compat.supplementaries;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import java.util.Objects;
import net.mehvahdjukaar.supplementaries.common.block.TextHolder;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
//? if <1.21 {
import net.minecraft.world.InteractionResult;
//?} else {
/*
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.item.ItemStack;
*/
//?}
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.sculknet.sculkprotect.hook.Capture;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(value = TextHolder.class, remap = false)
public abstract class TextHolderMixin {
    @WrapMethod(method = "playerInteract")
//? if <1.21 {
    private InteractionResult sculkprotect$playerInteract(Level level, BlockPos pos, Player player,
            InteractionHand hand, Operation<InteractionResult> original) {
//?} else {
/*
    private ItemInteractionResult sculkprotect$playerInteract(Level level, BlockPos pos, Player player,
            InteractionHand hand, ItemStack stack, Operation<ItemInteractionResult> original) {
*/
//?}
        boolean capture = level instanceof ServerLevel && Capture.active();
        CompoundTag oldData = capture ? Capture.snapshot(level.getBlockEntity(pos)) : null;
        BlockState oldState = capture ? level.getBlockState(pos) : null;
//? if <1.21 {
        InteractionResult result = original.call(level, pos, player, hand);
//?} else {
/*
        ItemInteractionResult result = original.call(level, pos, player, hand, stack);
*/
//?}
        if (capture && result.consumesAction() && level instanceof ServerLevel world && Capture.active()) {
            BlockState newState = world.getBlockState(pos);
            if (!Objects.equals(oldData, Capture.snapshot(world.getBlockEntity(pos))) || !oldState.equals(newState)) {
                Capture.block("block-change", world, pos, oldState, newState, oldData, "player", Capture.profile(player));
            }
        }
        return result;
    }
}
