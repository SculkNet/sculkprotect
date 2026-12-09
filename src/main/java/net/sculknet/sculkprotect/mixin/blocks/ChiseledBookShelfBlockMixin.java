package net.sculknet.sculkprotect.mixin.blocks;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.ChiseledBookShelfBlock;
import net.minecraft.world.level.block.entity.ChiseledBookShelfBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.sculknet.sculkprotect.hook.Capture;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(ChiseledBookShelfBlock.class)
abstract class ChiseledBookShelfBlockMixin {
    @WrapMethod(method = "addBook")
    private static void sculkprotect$addBook(Level level, BlockPos pos, Player player, ChiseledBookShelfBlockEntity shelf,
            net.minecraft.world.item.ItemStack stack, int slot, Operation<Void> original) {
        original.call(level, pos, player, shelf, stack, slot);
        if (level instanceof ServerLevel world && Capture.active()) {
            net.minecraft.world.item.ItemStack inserted = shelf.getItem(slot);
            if (!inserted.isEmpty()) Capture.inventory("item-insert", world, pos, inserted, "player", player);
        }
    }

    @WrapMethod(method = "removeBook")
    private static void sculkprotect$removeBook(Level level, BlockPos pos, Player player, ChiseledBookShelfBlockEntity shelf,
            int slot, Operation<Void> original) {
        net.minecraft.world.item.ItemStack removed = shelf.getItem(slot).copy();
        original.call(level, pos, player, shelf, slot);
        if (level instanceof ServerLevel world && Capture.active() && !removed.isEmpty()) {
            Capture.inventory("item-remove", world, pos, removed, "player", player);
        }
    }

    @WrapMethod(method = "use")
    private InteractionResult sculkprotect$use(BlockState state, Level level, BlockPos pos, Player player,
            net.minecraft.world.InteractionHand hand, BlockHitResult hit, Operation<InteractionResult> original) {
        return original.call(state, level, pos, player, hand, hit);
    }
}
