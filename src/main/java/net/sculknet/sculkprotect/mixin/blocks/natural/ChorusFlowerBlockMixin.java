package net.sculknet.sculkprotect.mixin.blocks.natural;

import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.ChorusFlowerBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.sculknet.sculkprotect.hook.HookContext;
import net.sculknet.sculkprotect.hook.Capture;
import org.spongepowered.asm.mixin.Mixin;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;

@Mixin(ChorusFlowerBlock.class)
abstract class ChorusFlowerBlockMixin {
    @WrapMethod(method = "onProjectileHit")
    private void sculkprotect$captureProjectile(Level level, BlockState state, BlockHitResult hit, Projectile projectile, Operation<Void> original) {
        new HookContext("projectile", Capture.profile(projectile.getOwner())).capture(() -> {
            original.call(level, state, hit, projectile);
            return null;
        });
    }
}
