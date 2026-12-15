package net.sculknet.sculkprotect.mixin.compat.betterend;

//? if fabric {
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
//? if <1.21 {
import net.minecraft.world.InteractionResult;
//?} else {
/*
import net.minecraft.world.ItemInteractionResult;
*/
//?}
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.sculknet.sculkprotect.hook.Capture;
import org.betterx.betterend.blocks.basis.PedestalBlock;
import org.betterx.betterend.blocks.entities.PedestalBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PedestalBlock.class)
abstract class PedestalBlockMixin {
//? if <1.21 {
    @WrapMethod(method = "use")
    private InteractionResult sculkprotect$use(BlockState state, Level level, BlockPos pos, Player player,
                                                InteractionHand hand, BlockHitResult hit,
                                                Operation<InteractionResult> original) {
        if (!(level instanceof ServerLevel world) || !Capture.active()
                || !(world.getBlockEntity(pos) instanceof PedestalBlockEntity pedestal)) {
            return original.call(state, level, pos, player, hand, hit);
        }
        ItemStack before = pedestal.getItem(0).copy();
        InteractionResult result = original.call(state, level, pos, player, hand, hit);
        sculkprotect$recordChange(world, pos, player, before, pedestal.getItem(0).copy());
        return result;
    }
//?} else {
/*
    @WrapMethod(method = "useItemOn")
    private ItemInteractionResult sculkprotect$useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                                         Player player, InteractionHand hand, BlockHitResult hit,
                                                         Operation<ItemInteractionResult> original) {
        if (!(level instanceof ServerLevel world) || !Capture.active()
                || !(world.getBlockEntity(pos) instanceof PedestalBlockEntity pedestal)) {
            return original.call(stack, state, level, pos, player, hand, hit);
        }
        ItemStack before = pedestal.getItem(0).copy();
        ItemInteractionResult result = original.call(stack, state, level, pos, player, hand, hit);
        sculkprotect$recordChange(world, pos, player, before, pedestal.getItem(0).copy());
        return result;
    }
*/
//?}

    @Unique
    private static void sculkprotect$recordChange(ServerLevel world, BlockPos pos, Player player,
                                                  ItemStack before, ItemStack after) {
        if (ItemStack.matches(before, after)) {
            return;
        }
        if (!before.isEmpty()) {
            Capture.inventory("item-remove", world, pos, before, "player", player);
        }
        if (!after.isEmpty()) {
            Capture.inventory("item-insert", world, pos, after, "player", player);
        }
    }

    @Inject(method = "dropStoredStack", at = @At("HEAD"), remap = false)
    private void sculkprotect$recordDroppedStack(BlockEntity entity, ItemStack stack, BlockPos pos, CallbackInfo ci) {
        if (entity != null && entity.getLevel() instanceof ServerLevel world && !stack.isEmpty() && Capture.active()) {
            Capture.inventory("item-remove", world, entity.getBlockPos(), stack.copy(), "broke", null);
        }
    }
}
//?}
