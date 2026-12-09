package net.sculknet.sculkprotect.mixin.blocks;

import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.sculknet.sculkprotect.hook.Capture;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(BlockItem.class)
abstract class BlockItemMixin {
    @Inject(method = "place", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/item/BlockItem;placeBlock(Lnet/minecraft/world/item/context/BlockPlaceContext;Lnet/minecraft/world/level/block/state/BlockState;)Z"))
    private void sculkprotect$captureBefore(BlockPlaceContext context, CallbackInfoReturnable<InteractionResult> callback,
                                            @Local(ordinal = 1) BlockPlaceContext updated,
                                            @Share("pos") LocalRef<BlockPos> placedPos,
                                            @Share("before") LocalRef<BlockState> beforeState) {
        if (updated.getLevel() instanceof ServerLevel world && Capture.active()) {
            BlockPos pos = updated.getClickedPos().immutable();
            placedPos.set(pos);
            beforeState.set(world.getBlockState(pos));
        }
    }

    @Inject(method = "place", at = @At("RETURN"))
    private void sculkprotect$recordPlacement(BlockPlaceContext context, CallbackInfoReturnable<InteractionResult> callback,
                                              @Share("pos") LocalRef<BlockPos> placedPos,
                                              @Share("before") LocalRef<BlockState> beforeState) {
        if (callback.getReturnValue().consumesAction() && context.getLevel() instanceof ServerLevel world && Capture.active()) {
            BlockPos pos = placedPos.get() != null ? placedPos.get() : context.getClickedPos().immutable();
            BlockState before = beforeState.get() != null ? beforeState.get() : Blocks.AIR.defaultBlockState();
            BlockState after = world.getBlockState(pos);
            var player = Capture.profile(context.getPlayer());
            Capture.block("block-place", world, pos, before, after,
                    Capture.snapshot(world.getBlockEntity(pos)), player == null ? "redstone" : "player", player);
        }
    }
}
