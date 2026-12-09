package net.sculknet.sculkprotect.mixin.blocks;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Blocks;
import net.sculknet.sculkprotect.hook.Capture;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(BlockItem.class)
abstract class BlockItemMixin {
    @Inject(method = "place", at = @At("RETURN"))
    private void sculkprotect$recordPlacement(BlockPlaceContext context, CallbackInfoReturnable<InteractionResult> callback) {
        if (callback.getReturnValue().consumesAction() && context.getLevel() instanceof ServerLevel world && Capture.active()) {
            var pos = context.getClickedPos();
            var player = Capture.profile(context.getPlayer());
            Capture.block("block-place", world, pos, Blocks.AIR.defaultBlockState(), world.getBlockState(pos),
                    Capture.snapshot(world.getBlockEntity(pos)), player == null ? "redstone" : "player", player);
        }
    }
}
