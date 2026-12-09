package net.sculknet.sculkprotect.mixin.entities;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.boss.enderdragon.EndCrystal;
import net.minecraft.world.entity.projectile.Projectile;
import net.sculknet.sculkprotect.hook.Capture;
import net.sculknet.sculkprotect.hook.PlayerCausable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(EndCrystal.class)
public abstract class EndCrystalMixin implements PlayerCausable {
    @Unique private ServerPlayer sculkprotect$causingPlayer;

    @Inject(method = "hurt", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;explode(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/damagesource/DamageSource;Lnet/minecraft/world/level/ExplosionDamageCalculator;DDDFZLnet/minecraft/world/level/Level$ExplosionInteraction;)Lnet/minecraft/world/level/Explosion;"))
    private void sculkprotect$captureCause(DamageSource source, float amount, CallbackInfoReturnable<Boolean> callback) {
        EndCrystal self = (EndCrystal) (Object) this;
        if (!Capture.active() || !(self.level() instanceof ServerLevel)) return;
        Entity direct = source.getDirectEntity();
        if (direct instanceof ServerPlayer player) {
            sculkprotect$causingPlayer = player;
        } else if (direct instanceof Projectile projectile && projectile.getOwner() instanceof ServerPlayer player) {
            sculkprotect$causingPlayer = player;
        }
    }

    @Override
    public ServerPlayer sculkprotect$causingPlayer() {
        return sculkprotect$causingPlayer;
    }
}
