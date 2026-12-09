package net.sculknet.sculkprotect.mixin.tools;

//? if <1.21 {
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.RecordItem;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.JukeboxBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.sculknet.sculkprotect.hook.Capture;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(RecordItem.class)
abstract class RecordItemMixin {
    @WrapMethod(method = "useOn")
    private InteractionResult sculkprotect$captureInsert(UseOnContext context, Operation<InteractionResult> original) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos().immutable();
        BlockState before = level.getBlockState(pos);
        InteractionResult result = original.call(context);
        if (result.consumesAction() && level instanceof ServerLevel world && Capture.active()
                && before.is(Blocks.JUKEBOX) && !before.getValue(JukeboxBlock.HAS_RECORD)) {
            Capture.block("block-change", world, pos, before, before, null, "interact",
                    Capture.profile(context.getPlayer()));
        }
        return result;
    }
}
//?} else {
/*
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.JukeboxPlayable;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.sculknet.sculkprotect.hook.Capture;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(JukeboxPlayable.class)
abstract class RecordItemMixin {
    @WrapMethod(method = "tryInsertIntoJukebox")
    private static ItemInteractionResult sculkprotect$captureInsert(Level level, BlockPos pos, ItemStack stack,
            Player player, Operation<ItemInteractionResult> original) {
        BlockState before = level.getBlockState(pos);
        ItemInteractionResult result = original.call(level, pos, stack, player);
        if (result.consumesAction() && level instanceof ServerLevel world && Capture.active()) {
            Capture.block("block-change", world, pos, before, before, null, "interact", Capture.profile(player));
        }
        return result;
    }
}
*/
//?}
