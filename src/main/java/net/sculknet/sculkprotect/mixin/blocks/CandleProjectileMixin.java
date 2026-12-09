package net.sculknet.sculkprotect.mixin.blocks;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.AbstractCandleBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.server.level.ServerLevel;
import net.sculknet.sculkprotect.hook.Capture;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(BlockBehaviour.class)
abstract class CandleProjectileMixin {
    @WrapMethod(method = "onProjectileHit")
    private void sculkprotect$candleProjectileHit(Level level, BlockState state, BlockHitResult hit, Projectile projectile,
            Operation<Void> original) {
        BlockPos pos = hit.getBlockPos();
        if (!(state.getBlock() instanceof AbstractCandleBlock)) {
            original.call(level, state, hit, projectile);
            return;
        }
        original.call(level, state, hit, projectile);
        if (level instanceof ServerLevel world && Capture.active()) {
            BlockState after = world.getBlockState(pos);
            if (after != state) {
                Capture.block("block-change", world, pos, state, after, null, "fire", Capture.profile(projectile.getOwner()));
            }
        }
    }
}
