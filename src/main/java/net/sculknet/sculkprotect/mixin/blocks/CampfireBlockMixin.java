package net.sculknet.sculkprotect.mixin.blocks;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.entity.projectile.Projectile;
import net.sculknet.sculkprotect.hook.BlockCapture;
import net.sculknet.sculkprotect.hook.Capture;
import net.sculknet.sculkprotect.hook.HookContext;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(CampfireBlock.class)
abstract class CampfireBlockMixin {
//? if <1.21 {
    @WrapMethod(method = "use")
    private InteractionResult sculkprotect$use(BlockState state, Level level, BlockPos pos, Player player,
            net.minecraft.world.InteractionHand hand, BlockHitResult hit, Operation<InteractionResult> original) {
        return BlockCapture.observe(level, pos, new HookContext("insert", Capture.profile(player)),
                () -> original.call(state, level, pos, player, hand, hit));
    }
//?} else {
/*
    @WrapMethod(method = "useItemOn")
    private net.minecraft.world.ItemInteractionResult sculkprotect$useItem(net.minecraft.world.item.ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
            net.minecraft.world.InteractionHand hand, BlockHitResult hit, Operation<net.minecraft.world.ItemInteractionResult> original) {
        return BlockCapture.observe(level, pos, new HookContext("insert", Capture.profile(player)),
                () -> original.call(stack, state, level, pos, player, hand, hit));
    }
*/
//?}

    @WrapMethod(method = "dowse")
    private static void sculkprotect$dowse(Entity entity, LevelAccessor accessor, BlockPos pos, BlockState state, Operation<Void> original) {
        var oldData = accessor instanceof Level level ? Capture.snapshot(level.getBlockEntity(pos)) : null;
        original.call(entity, accessor, pos, state);
        if (accessor instanceof ServerLevel world && Capture.active()) {
            BlockState changed = state.setValue(CampfireBlock.LIT, false);
            Capture.block("block-change", world, pos, state, changed, oldData, "extinguish", Capture.profile(entity));
        }
    }

    @WrapMethod(method = "onProjectileHit")
    private void sculkprotect$projectileHit(Level level, BlockState state, BlockHitResult hit, Projectile projectile,
            Operation<Void> original) {
        BlockPos pos = hit.getBlockPos();
        var oldData = Capture.snapshot(level.getBlockEntity(pos));
        original.call(level, state, hit, projectile);
        if (level instanceof ServerLevel world && Capture.active()) {
            BlockState after = world.getBlockState(pos);
            if (after != state) {
                Capture.block("block-change", world, pos, state, after, oldData, "fire", Capture.profile(projectile.getOwner()));
            }
        }
    }
}
