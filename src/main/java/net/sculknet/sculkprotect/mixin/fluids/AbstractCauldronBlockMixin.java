package net.sculknet.sculkprotect.mixin.fluids;

//? if >=1.21 {
/*
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.AbstractCauldronBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.sculknet.sculkprotect.hook.Capture;
import net.sculknet.sculkprotect.hook.HookContext;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(AbstractCauldronBlock.class)
abstract class AbstractCauldronBlockMixin {
    @WrapMethod(method = "useItemOn")
    private net.minecraft.world.ItemInteractionResult sculkprotect$captureBottle(net.minecraft.world.item.ItemStack stack,
            BlockState state, Level level, BlockPos pos, net.minecraft.world.entity.player.Player player,
            net.minecraft.world.InteractionHand hand, net.minecraft.world.phys.BlockHitResult hit,
            Operation<net.minecraft.world.ItemInteractionResult> original) {
        if (stack.is(net.minecraft.world.item.Items.POTION) || stack.is(net.minecraft.world.item.Items.GLASS_BOTTLE)) {
            return new HookContext("fill", Capture.profile(player)).capture(() -> original.call(stack, state, level, pos, player, hand, hit));
        }
        return original.call(stack, state, level, pos, player, hand, hit);
    }
}
*/
//?}
