package net.sculknet.sculkprotect.mixin.entities;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.projectile.AbstractHurtingProjectile;
import net.sculknet.sculkprotect.hook.PlayerCausable;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(AbstractHurtingProjectile.class)
abstract class AbstractHurtingProjectileMixin implements PlayerCausable {
    @Override
    public ServerPlayer sculkprotect$causingPlayer() {
        return ((AbstractHurtingProjectile) (Object) this).getOwner() instanceof ServerPlayer player ? player : null;
    }
}
