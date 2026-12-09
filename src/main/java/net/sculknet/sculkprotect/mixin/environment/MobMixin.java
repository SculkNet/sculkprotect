package net.sculknet.sculkprotect.mixin.environment;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.sculknet.sculkprotect.hook.Capture;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Mob.class)
abstract class MobMixin {
    @Inject(method = "convertTo", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Mob;discard()V"))
    private void sculkprotect$captureConversion(EntityType<?> type, boolean transferInventory,
                                         CallbackInfoReturnable<? extends Entity> callback) {
        Mob self = (Mob) (Object) this;
        if (Capture.active() && self.level() instanceof ServerLevel world) {
            Capture.killed(world, self.blockPosition(), self, "conversion", null);
        }
    }
}
