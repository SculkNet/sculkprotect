package net.sculknet.sculkprotect.mixin.entities;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.sculknet.sculkprotect.hook.Capture;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LivingEntity.class)
public abstract class LivingEntityMixin {
    @Unique private Entity sculkprotect$vehicleBeforeDismount;

    @Inject(method = "die", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/damagesource/DamageSource;getEntity()Lnet/minecraft/world/entity/Entity;", ordinal = 0))
    private void sculkprotect$recordDeath(DamageSource source, CallbackInfo callback) {
        LivingEntity self = (LivingEntity) (Object) this;
        if (Capture.active() && self.level() instanceof ServerLevel world) {
            Capture.killed(world, self.blockPosition(), self, source);
        }
    }

    @Inject(method = "dismountVehicle", at = @At("HEAD"))
    private void sculkprotect$captureVehicle(Entity vehicle, CallbackInfo callback) {
        sculkprotect$vehicleBeforeDismount = vehicle;
    }

    @Inject(method = "dismountVehicle", at = @At("RETURN"))
    private void sculkprotect$recordDismount(Entity vehicle, CallbackInfo callback) {
        LivingEntity self = (LivingEntity) (Object) this;
        if (Capture.active() && self instanceof ServerPlayer player && sculkprotect$vehicleBeforeDismount != null) {
            Capture.ride("entity-dismount", vehicle == null ? sculkprotect$vehicleBeforeDismount : vehicle, player);
        }
        sculkprotect$vehicleBeforeDismount = null;
    }
}
